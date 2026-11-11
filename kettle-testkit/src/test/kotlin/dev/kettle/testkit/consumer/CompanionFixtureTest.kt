@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The companionFixture jar's own bytecode-shape pin plus a derivation/compile/execute baseline.
 *
 * This test class touches zero production code. It only drives the real production
 * [DerivedJarAssembler.assemble] over the plain-kotlinc `companionFixture` jar and inspects real,
 * ASM-read bytecode.
 */
class CompanionFixtureTest {
    private val companionFixtureJar: Path = Path.of(
        System.getProperty("kettle.companionFixture.jar")
            ?: error("kettle.companionFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = companionFixtureJar,
        classpath = [],
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("companion-fixture-derived.jar"),
    )

    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar = deriveWithEvidence(
        baseName = baseName,
        record = CompanionEvidence::record,
        header = {
            appendLine("fixture jar: $companionFixtureJar")
            appendLine()
        },
    ) { derive(tmp) }

    private fun classNode(entry: String): ClassNode {
        val node = ClassNode()
        ClassReader(ZipFile(companionFixtureJar.toFile()).getBytes(entry)!!)
            .accept(node, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        return node
    }

    @Test
    fun `the companionFixture jar really carries the JvmField-hoisted and JvmName-renamed shapes`() {
        val signal = classNode("kettle/companion/Signal.class")
        val signalCompanion = classNode($$"kettle/companion/Signal$Companion.class")
        val envelopeCompanion = classNode($$"kettle/companion/Envelope$Companion.class")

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
                appendLine($$"kettle/companion/Signal$Companion.class methods:")
                signalCompanionMethods.forEach { appendLine("  $it") }
                appendLine($$"kettle/companion/Envelope$Companion.class methods:")
                envelopeCompanionMethods.forEach { appendLine("  $it") }
            },
        )

        // 1. Signal.class must declare READY/DONE as real static fields typed Lkettle/companion/Signal;.
        for (name in ["READY", "DONE"]) {
            val field = signal.fields.singleOrNull { it.name == name }
                ?: throw AssertionError(
                    "kettle/companion/Signal.class must declare field $name; fields=$signalFields",
                )
            field.desc shouldBe "Lkettle/companion/Signal;"
            (field.access and Opcodes.ACC_STATIC) shouldNotBe 0
        }

        // 2. Signal$Companion.class must declare no getter for either @JvmField-hoisted constant.
        for (getter in ["getREADY", "getDONE"]) {
            withClue($$"kettle/companion/Signal$Companion.class must NOT declare $$getter") {
                signalCompanion.methods.filter { it.name == getter }.shouldBeEmpty()
            }
        }

        // 3. Negative control: PLAIN (no @JvmField) DOES compile to a real getPLAIN() companion getter.
        withClue(
            $$"kettle/companion/Signal$Companion.class must declare getPLAIN()Lkettle/companion/Signal; " +
                "(negative control); methods=$signalCompanionMethods",
        ) {
            signalCompanion.methods.shouldExist { it.name == "getPLAIN" && it.desc == "()Lkettle/companion/Signal;" }
        }

        // 4. Envelope$Companion.class's only real compiled member is `create`, never `invoke`.
        withClue(
            $$"kettle/companion/Envelope$Companion.class must declare " +
                "create(Ljava/lang/String;I)Lkettle/companion/Envelope;; methods=$envelopeCompanionMethods",
        ) {
            envelopeCompanion.methods.shouldExist {
                it.name == "create" && it.desc == "(Ljava/lang/String;I)Lkettle/companion/Envelope;"
            }
        }
        withClue($$"kettle/companion/Envelope$Companion.class must NOT declare any method named invoke") {
            envelopeCompanion.methods.filter { it.name == "invoke" }.shouldBeEmpty()
        }

        // 5. Negative control: plainFactory keeps its own unchanged name.
        withClue(
            $$"kettle/companion/Envelope$Companion.class must declare plainFactory (negative control); " +
                "methods=$envelopeCompanionMethods",
        ) {
            envelopeCompanion.methods.shouldExist { it.name == "plainFactory" }
        }
    }

    @Test
    fun `RED BASELINE - the companionFixture's companion surface has no real runtime backing yet`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-01-red-baseline")

        val src = """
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

        val executionOutcomes = if (result.success) {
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
                for ([method, outcome] in executionOutcomes) {
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        withClue("expected derivation to produce a jar at ${d.jar}") {
            d.jar.shouldExist()
        }
        withClue(
            "anti-vacuity: expected both Signal and Envelope among derived .tasty entries; actual: $tastyKeys",
        ) {
            tastyKeys shouldContain "kettle/companion/Signal.tasty"
            tastyKeys shouldContain "kettle/companion/Envelope.tasty"
        }
        withClue(
            "expected either a non-empty runtime-backing skip list or a successful compile; " +
                "skipped=${d.skipped} success=${result.success}",
        ) {
            (d.skipped.isNotEmpty() || result.success).shouldBeTrue()
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala 3 consumer reads a JvmField-hoisted companion constant and executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-03-companion01-rung3")

        // Envelope's `invoke` is a separate concern not covered here -- the fixture jar's derivation may
        // still carry an unrelated skip for it, so this test deliberately does not use
        // ConsumerJarOracle.assertRoundTrips (which hard-requires an empty skip list). The one fact
        // asserted directly below: no skip may mention getREADY/getDONE.
        val src = """
            package kettle.consumer.companion
            object Companion01Probe {
              def readyCode(): Int = kettle.companion.Signal.READY.code
              def doneCode(): Int = kettle.companion.Signal.DONE.code
              def plainCode(): Int = kettle.companion.Signal.PLAIN.code
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-companion01-rung3")
        val result = ConsumerJarOracle.compileAgainst(mapOf("Companion01Probe.scala" to src), outDir, listOf(d.jar))

        val executionOutcomes = if (result.success) {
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
                for ([method, outcome] in executionOutcomes) {
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        val getterSkips = d.skipped.filter { "getREADY" in it || "getDONE" in it }
        getterSkips.shouldBeEmpty()

        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals(1, executionOutcomes.getValue("readyCode").getOrThrow(), "Signal.READY.code")
        assertEquals(2, executionOutcomes.getValue("doneCode").getOrThrow(), "Signal.DONE.code")
        assertEquals(3, executionOutcomes.getValue("plainCode").getOrThrow(), "Signal.PLAIN.code -- negative control")

        // Anti-vacuity.
        withClue("expected the compiled source to reference Signal.READY") {
            src shouldContain "Signal.READY"
        }
        withClue("expected a Signal .tasty entry among derived entries; actual: $tastyKeys") {
            tastyKeys.shouldExist { "Signal" in it }
        }
    }

    @Test
    fun `the companionFixture jar carries the Witness companion field and the overloaded take pair`() {
        val witness = classNode("kettle/companion/Witness.class")
        val witnessUser = classNode("kettle/companion/WitnessUser.class")

        val witnessFields = witness.fields.map { "${it.name} : ${it.desc} (access=0x%04x)".format(it.access) }
        val takeMethods = witnessUser.methods.filter { it.name == "take" }.map { "${it.name}${it.desc}" }

        val companionField = witness.fields.singleOrNull { it.name == "Companion" }
            ?: throw AssertionError(
                "kettle/companion/Witness.class must declare field Companion; fields=$witnessFields",
            )
        companionField.desc shouldBe $$"Lkettle/companion/Witness$Companion;"
        withClue("expected Companion to be ACC_STATIC (access=0x%04x)".format(companionField.access)) {
            (companionField.access and Opcodes.ACC_STATIC) shouldNotBe 0
        }

        takeMethods shouldContain $$"take(Lkettle/companion/Witness$Companion;)Ljava/lang/String;"
        takeMethods shouldContain "take(Ljava/lang/String;)Ljava/lang/String;"
    }

    /**
     * A synthetic reproduction of the same Companion-reference failure http4k's own json(WsMessage.Companion)
     * hits, independent of http4k: passing a Kotlin companion by its own Companion name to an overloaded
     * consumer method.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala 3 consumer passes a Kotlin companion by its Companion name and executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val src = """
            package kettle.consumer.companion

            object WitnessProbe {
              def go(): String = {
                val u = new kettle.companion.WitnessUser()
                u.take(kettle.companion.Witness.Companion) + "|" + u.take("s") + "|" + kettle.companion.Witness.tag()
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-witness")
        val result = ConsumerJarOracle.compileAgainst(mapOf("WitnessProbe.scala" to src), outDir, [d.jar])

        val outcome = ifOrNull(result.success) {
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar, d.skipped),
                    outDir,
                    "kettle.consumer.companion.WitnessProbe",
                    "go",
                )
            }
        }

        CompanionEvidence.record(
            "witness-companion-handle",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("skipped Witness-relevant: ${d.skipped.filter { "Witness" in it }}")
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("compile result.success = ${result.success}")
                appendLine("compile result.errorCount = ${result.errorCount}")
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
                appendLine()
                appendLine("execution outcome:")
                if (outcome == null) {
                    appendLine("  (not executed -- compile failed)")
                } else {
                    outcome.fold(
                        onSuccess = { value -> appendLine("  SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        withClue("expected the Witness.Companion consumer to compile -Werror\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "took:true|took-string:s|witness-tag",
            outcome?.getOrNull(),
            "WitnessProbe outcome: $outcome",
        )
        withClue("anti-vacuity: must reference Witness.Companion") {
            src shouldContain "Witness.Companion"
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `invoke-sugar and the real JvmName factory both compile and execute on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "38-04-companion02-rung3")

        val src = """
            package kettle.consumer.companion
            object Companion02Probe {
              def viaInvokeSugar(): String = kettle.companion.Envelope("a", 1).label
              def viaRealJvmName(): String = kettle.companion.Envelope.create("b", 2).label
              def viaPlainFactory(): String = kettle.companion.Envelope.plainFactory("c").label
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-companion02-rung3")
        val result = ConsumerJarOracle.compileAgainst(mapOf("Companion02Probe.scala" to src), outDir, [d.jar])

        val executionOutcomes = if (result.success) {
            ["viaInvokeSugar", "viaRealJvmName", "viaPlainFactory"].associateWith { method ->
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
            envelopeTastyBytes != null && "create" in envelopeTastyBytes.toString(Charsets.ISO_8859_1)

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
                for ([method, outcome] in executionOutcomes) {
                    outcome.fold(
                        onSuccess = { value -> appendLine("  $method -> SUCCEEDED: $value") },
                        onFailure = { e -> appendLine("  $method -> THREW ${e::class.qualifiedName}: ${e.message}") },
                    )
                }
            },
        )

        val invokeSkips = d.skipped.filter { $$"Envelope$Companion.invoke" in it }
        invokeSkips.shouldBeEmpty()

        withClue(
            "expected the derived Envelope.tasty raw bytes to contain the ASCII name 'create' " +
                "(measured containsNameCreate=false pre-fix); tasty entries: $tastyKeys",
        ) {
            containsNameCreate.shouldBeTrue()
        }

        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals("a", executionOutcomes.getValue("viaInvokeSugar").getOrThrow())
        assertEquals("b", executionOutcomes.getValue("viaRealJvmName").getOrThrow())
        assertEquals(
            "c",
            executionOutcomes.getValue("viaPlainFactory").getOrThrow(),
            "viaPlainFactory is the NEGATIVE CONTROL -- a companion function with no @JvmName divergence " +
                "must keep resolving under its own unchanged name",
        )

        // Anti-vacuity.
        withClue("expected the compiled source to reference Envelope(\"a\", 1)") {
            src shouldContain "Envelope(\"a\", 1)"
        }
        withClue("expected the compiled source to reference Envelope.create") {
            src shouldContain "Envelope.create"
        }
    }
}
