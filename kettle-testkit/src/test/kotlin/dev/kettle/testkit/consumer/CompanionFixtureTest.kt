package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 38 / COMPANION-01+02, plan 38-01 — the companionFixture jar's own bytecode-shape pin plus the
 * honest pre-fix (RED) derivation/compile/execute baseline. Plans 38-03 and 38-04 land the actual fixes;
 * this file establishes the substrate both cite and measures where things stand before either lands.
 *
 * This test class touches ZERO production code. It only drives the REAL production
 * [DerivedJarAssembler.assemble] over the plain-kotlinc `companionFixture` jar and inspects real,
 * ASM-read bytecode.
 */
class CompanionFixtureTest {
    private val companionFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.companionFixture.jar")
                ?: error("kettle.companionFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar =
        DerivedJarAssembler.assemble(
            plainJar = companionFixtureJar,
            classpath = emptyList(),
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("companion-fixture-derived.jar"),
        )

    /**
     * Wraps [derive] in `runCatching`, records — via [CompanionEvidence], BEFORE rethrowing — the Scala
     * matrix leg, the fixture jar path, and either the full stack trace of the thrown `Throwable` or the
     * full derivation report. Recording ALWAYS happens before any assertion or rethrow so a red run never
     * destroys its own evidence.
     */
    private fun deriveRecording(
        tmp: Path,
        baseName: String,
    ): DerivedJarAssembler.DerivedJar {
        val outcome = runCatching { derive(tmp) }
        val report =
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $companionFixtureJar")
                appendLine()
                outcome.fold(
                    onSuccess = { d ->
                        appendLine("RESULT: derivation SUCCEEDED")
                        appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                        d.frontEndDiagnostics.forEach { appendLine("  $it") }
                        appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                        appendLine(
                            "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                                "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                                "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                                "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
                        )
                        appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                        d.mapperUnsupported.forEach { appendLine("  $it") }
                        appendLine(
                            "derived .tasty entries: " +
                                DerivedTastyInspector.tastyEntries(d.jar).keys.sorted(),
                        )
                    },
                    onFailure = { e ->
                        appendLine("RESULT: derivation THREW ${e::class.qualifiedName}: ${e.message}")
                        appendLine()
                        appendLine(e.stackTraceToString())
                    },
                )
            }
        CompanionEvidence.record(baseName, report)
        return outcome.getOrThrow()
    }

    private fun classBytesFromFixtureJar(entry: String): ByteArray =
        ZipFile(companionFixtureJar.toFile()).use { zip ->
            val e = zip.getEntry(entry) ?: error("no $entry entry in $companionFixtureJar")
            zip.getInputStream(e).use { it.readBytes() }
        }

    private fun classNode(entry: String): ClassNode {
        val node = ClassNode()
        ClassReader(classBytesFromFixtureJar(entry))
            .accept(node, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        return node
    }

    @Test
    fun `the companionFixture jar really carries the JvmField-hoisted and JvmName-renamed shapes`() {
        val signal = classNode("kettle/companion/Signal.class")
        val signalCompanion = classNode("kettle/companion/Signal\$Companion.class")
        val envelopeCompanion = classNode("kettle/companion/Envelope\$Companion.class")

        val signalFields = signal.fields.map { "${it.name} : ${it.desc} (access=0x%04x)".format(it.access) }
        val signalCompanionMethods = signalCompanion.methods.map { "${it.name}${it.desc}" }
        val envelopeCompanionMethods = envelopeCompanion.methods.map { "${it.name}${it.desc}" }

        CompanionEvidence.record(
            "38-01-fixture-shape-guard",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $companionFixtureJar")
                appendLine("kettle/companion/Signal.class fields:")
                signalFields.forEach { appendLine("  $it") }
                appendLine("kettle/companion/Signal\$Companion.class methods:")
                signalCompanionMethods.forEach { appendLine("  $it") }
                appendLine("kettle/companion/Envelope\$Companion.class methods:")
                envelopeCompanionMethods.forEach { appendLine("  $it") }
            },
        )

        // 1. Signal.class must declare READY/DONE as real static fields typed Lkettle/companion/Signal;.
        listOf("READY", "DONE").forEach { name ->
            val field =
                signal.fields.singleOrNull { it.name == name }
                    ?: throw AssertionError("kettle/companion/Signal.class must declare field $name; fields=$signalFields")
            assertTrue(
                field.desc == "Lkettle/companion/Signal;",
                "expected $name : Lkettle/companion/Signal; but got ${field.desc}; fields=$signalFields",
            )
            assertTrue(
                (field.access and Opcodes.ACC_STATIC) != 0,
                "expected $name to be ACC_STATIC (access=0x%04x); fields=$signalFields".format(field.access),
            )
        }

        // 2. Signal$Companion.class must declare NO getter for either @JvmField-hoisted constant --
        //    the exact fact COMPANION-01's root cause turns on.
        listOf("getREADY", "getDONE").forEach { getter ->
            assertTrue(
                signalCompanion.methods.none { it.name == getter },
                "kettle/companion/Signal\$Companion.class must NOT declare $getter; " +
                    "methods=$signalCompanionMethods",
            )
        }

        // 3. Negative control: PLAIN (no @JvmField) DOES compile to a real getPLAIN() companion getter.
        assertTrue(
            signalCompanion.methods.any {
                it.name == "getPLAIN" && it.desc == "()Lkettle/companion/Signal;"
            },
            "kettle/companion/Signal\$Companion.class must declare getPLAIN()Lkettle/companion/Signal; " +
                "(negative control); methods=$signalCompanionMethods",
        )

        // 4. Envelope$Companion.class's only real compiled member is `create`, never `invoke` -- the exact
        //    fact COMPANION-02's root cause turns on.
        assertTrue(
            envelopeCompanion.methods.any {
                it.name == "create" && it.desc == "(Ljava/lang/String;I)Lkettle/companion/Envelope;"
            },
            "kettle/companion/Envelope\$Companion.class must declare " +
                "create(Ljava/lang/String;I)Lkettle/companion/Envelope;; methods=$envelopeCompanionMethods",
        )
        assertTrue(
            envelopeCompanion.methods.none { it.name == "invoke" },
            "kettle/companion/Envelope\$Companion.class must NOT declare any method named invoke; " +
                "methods=$envelopeCompanionMethods",
        )

        // 5. Negative control: plainFactory keeps its own unchanged name.
        assertTrue(
            envelopeCompanion.methods.any { it.name == "plainFactory" },
            "kettle/companion/Envelope\$Companion.class must declare plainFactory (negative control); " +
                "methods=$envelopeCompanionMethods",
        )
    }

    @Test
    fun `RED BASELINE - the companionFixture's companion surface has no real runtime backing yet`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-01-red-baseline")

        val src =
            """
            package kettle.consumer.companion
            object CompanionRedBaseline {
              def readyCode(): Int = kettle.companion.Signal.READY.code
              def plainCode(): Int = kettle.companion.Signal.PLAIN.code
              def envelopeViaApply(): String = kettle.companion.Envelope("a", 1).label
              def envelopeViaCreate(): String = kettle.companion.Envelope.create("b", 2).label
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-red-baseline")
        val result = ConsumerJarOracle.compileAgainst(mapOf("CompanionRedBaseline.scala" to src), outDir, listOf(d.jar))

        val executionOutcomes =
            if (result.success) {
                listOf("readyCode", "plainCode", "envelopeViaApply", "envelopeViaCreate").associateWith { method ->
                    runCatching {
                        ConsumerJarOracle.run(
                            DerivedJarResult(d.jar, d.skipped),
                            outDir,
                            "kettle.consumer.companion.CompanionRedBaseline",
                            method,
                        )
                    }
                }
            } else {
                emptyMap()
            }

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        CompanionEvidence.record(
            "38-01-red-baseline",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $companionFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  $it") }
                appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("derived .tasty entries: $tastyKeys")
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("compile result.success = ${result.success}")
                appendLine("compile result.errorCount = ${result.errorCount}")
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
                appendLine()
                appendLine("execution outcomes:")
                executionOutcomes.forEach { (method, outcome) ->
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        assertTrue(java.nio.file.Files.exists(d.jar), "expected derivation to produce a jar at ${d.jar}")
        assertTrue(
            "kettle/companion/Signal.tasty" in tastyKeys && "kettle/companion/Envelope.tasty" in tastyKeys,
            "anti-vacuity: expected both Signal and Envelope among derived .tasty entries; actual: $tastyKeys",
        )
        assertTrue(
            d.skipped.isNotEmpty() || result.success,
            "expected either a non-empty runtime-backing skip list or a successful compile; " +
                "skipped=${d.skipped} success=${result.success}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `COMPANION-01 - a Scala 3 consumer reads a JvmField-hoisted companion constant and executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-03-companion01-rung3")

        // 38-04's own scope (COMPANION-02, Envelope's `invoke`) is not fixed by this plan -- the fixture
        // jar's derivation may still carry an UNRELATED skip for it, so this test deliberately does NOT use
        // ConsumerJarOracle.assertRoundTrips (which hard-requires an empty skip list). The one fact THIS
        // plan owns is asserted directly below: no skip may mention getREADY/getDONE, the exact pre-fix
        // skip shape 38-01's own baseline recorded.
        val src =
            """
            package kettle.consumer.companion
            object Companion01Probe {
              def readyCode(): Int = kettle.companion.Signal.READY.code
              def doneCode(): Int = kettle.companion.Signal.DONE.code
              def plainCode(): Int = kettle.companion.Signal.PLAIN.code
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-companion01-rung3")
        val result = ConsumerJarOracle.compileAgainst(mapOf("Companion01Probe.scala" to src), outDir, listOf(d.jar))

        val executionOutcomes =
            if (result.success) {
                listOf("readyCode", "doneCode", "plainCode").associateWith { method ->
                    runCatching {
                        ConsumerJarOracle.run(
                            DerivedJarResult(d.jar, d.skipped),
                            outDir,
                            "kettle.consumer.companion.Companion01Probe",
                            method,
                        )
                    }
                }
            } else {
                emptyMap()
            }

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        CompanionEvidence.record(
            "38-03-companion01-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $companionFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("derived .tasty entries: $tastyKeys")
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("compile result.success = ${result.success}")
                appendLine("compile result.errorCount = ${result.errorCount}")
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
                appendLine()
                appendLine("execution outcomes:")
                executionOutcomes.forEach { (method, outcome) ->
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        val getterSkips = d.skipped.filter { it.contains("getREADY") || it.contains("getDONE") }
        assertTrue(getterSkips.isEmpty(), "expected no getREADY/getDONE skip; full skipped list: ${d.skipped}")

        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        assertEquals(1, executionOutcomes.getValue("readyCode").getOrThrow(), "Signal.READY.code")
        assertEquals(2, executionOutcomes.getValue("doneCode").getOrThrow(), "Signal.DONE.code")
        assertEquals(3, executionOutcomes.getValue("plainCode").getOrThrow(), "Signal.PLAIN.code -- negative control")

        // Anti-vacuity.
        assertTrue(src.contains("Signal.READY"), "expected the compiled source to reference Signal.READY")
        assertTrue(
            tastyKeys.any { it.contains("Signal") },
            "expected a Signal .tasty entry among derived entries; actual: $tastyKeys",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `COMPANION-02 - invoke-sugar and the real JvmName factory both compile and execute on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-04-companion02-rung3")

        val src =
            """
            package kettle.consumer.companion
            object Companion02Probe {
              def viaInvokeSugar(): String = kettle.companion.Envelope("a", 1).label
              def viaRealJvmName(): String = kettle.companion.Envelope.create("b", 2).label
              def viaPlainFactory(): String = kettle.companion.Envelope.plainFactory("c").label
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-companion02-rung3")
        val result = ConsumerJarOracle.compileAgainst(mapOf("Companion02Probe.scala" to src), outDir, listOf(d.jar))

        val executionOutcomes =
            if (result.success) {
                listOf("viaInvokeSugar", "viaRealJvmName", "viaPlainFactory").associateWith { method ->
                    runCatching {
                        ConsumerJarOracle.run(
                            DerivedJarResult(d.jar, d.skipped),
                            outDir,
                            "kettle.consumer.companion.Companion02Probe",
                            method,
                        )
                    }
                }
            } else {
                emptyMap()
            }

        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar)
        val tastyKeys = tastyEntries.keys.sorted()
        val envelopeTastyBytes = tastyEntries["kettle/companion/Envelope.tasty"]
        val containsNameCreate =
            envelopeTastyBytes != null && String(envelopeTastyBytes, Charsets.ISO_8859_1).contains("create")

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        CompanionEvidence.record(
            "38-04-companion02-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $companionFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("derived .tasty entries: $tastyKeys")
                appendLine("Envelope.tasty containsNameCreate: $containsNameCreate")
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("compile result.success = ${result.success}")
                appendLine("compile result.errorCount = ${result.errorCount}")
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
                appendLine()
                appendLine("execution outcomes:")
                executionOutcomes.forEach { (method, outcome) ->
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        val invokeSkips = d.skipped.filter { it.contains($$"Envelope$Companion.invoke") }
        assertTrue(
            invokeSkips.isEmpty(),
            "expected no Envelope\$Companion.invoke skip (the exact pre-fix skip shape); full skipped list: ${d.skipped}",
        )

        assertTrue(
            containsNameCreate,
            "expected the derived Envelope.tasty raw bytes to contain the ASCII name 'create' " +
                "(38-RESEARCH.md measured containsNameCreate=false pre-fix); tasty entries: $tastyKeys",
        )

        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        assertEquals("a", executionOutcomes.getValue("viaInvokeSugar").getOrThrow())
        assertEquals("b", executionOutcomes.getValue("viaRealJvmName").getOrThrow())
        assertEquals(
            "c",
            executionOutcomes.getValue("viaPlainFactory").getOrThrow(),
            "viaPlainFactory is the NEGATIVE CONTROL -- a companion function with no @JvmName divergence " +
                "must keep resolving under its own unchanged name",
        )

        // Anti-vacuity.
        assertTrue(src.contains("Envelope(\"a\", 1)"), "expected the compiled source to reference Envelope(\"a\", 1)")
        assertTrue(src.contains("Envelope.create"), "expected the compiled source to reference Envelope.create")
    }
}
