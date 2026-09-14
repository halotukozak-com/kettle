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
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Phase 39 / DEFAULTBRIDGE-01 -- the `defaultBridgeFixture` jar's own honest pre-fix (RED) derivation/
 * compile/execute baseline (plan 39-02 Task 1), plus (once landed) the rung-3 hard-asserted proof against
 * the relaxed mapper gate (Task 3). Mirrors `CompanionFixtureTest`'s own derive/deriveRecording/
 * record-before-assert shape verbatim.
 *
 * This test class touches ZERO production code. It only drives the REAL production
 * [DerivedJarAssembler.assemble] over the plain-kotlinc `defaultBridgeFixture` jar and inspects real,
 * ASM/tasty-read bytecode/derivation output.
 */
class DefaultBridgeFixtureTest {
    private val defaultBridgeFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.defaultBridgeFixture.jar")
                ?: error("kettle.defaultBridgeFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = defaultBridgeFixtureJar,
        classpath = emptyList(),
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("default-bridge-fixture-derived.jar"),
    )

    /**
     * Wraps [derive] in `runCatching`, records -- via [DefaultBridgeEvidence], BEFORE rethrowing -- the
     * Scala matrix leg, the fixture jar path, and either the full stack trace of the thrown `Throwable` or
     * the full derivation report. Recording ALWAYS happens before any assertion or rethrow so a red run
     * never destroys its own evidence.
     */
    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar {
        val outcome = runCatching { derive(tmp) }
        val report =
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $defaultBridgeFixtureJar")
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
        DefaultBridgeEvidence.record(baseName, report)
        return outcome.getOrThrow()
    }

    @Test
    fun `RED BASELINE - the defaultBridgeFixture's extension-function default overload does not exist yet`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "39-02-red-baseline")

        // The negative control: an ordinary, non-extension function with a trailing default, already
        // callable today via the unchanged DEFARG-01/02/03 mechanism -- compiled and run on its own so a
        // RED reduced-arity extension call (below) can never drag it down inside the SAME compilation unit.
        val plainSrc =
            """
            package kettle.consumer.defaultbridge
            object PlainProbe {
              def plain(): String = kettle.defaultbridge.describePlain("a")
            }
            """.trimIndent()
        val plainOutDir = tmp.resolve("out-plain")
        val plainResult = ConsumerJarOracle.compileAgainst(
            mapOf("PlainProbe.scala" to plainSrc),
            plainOutDir,
            listOf(d.jar),
        )
        val plainOutcome =
            if (plainResult.success) {
                runCatching {
                    ConsumerJarOracle.run(
                        DerivedJarResult(d.jar, d.skipped),
                        plainOutDir,
                        "kettle.consumer.defaultbridge.PlainProbe",
                        "plain",
                    )
                }
            } else {
                null
            }

        // The RED trigger: an extension function's reduced-arity default call. TODAY (pre-fix) this fails
        // either to compile or to execute -- compiled in its OWN, separate compilation unit so its honest
        // pre-fix failure never masks the negative control above.
        val reducedSrc =
            """
            package kettle.consumer.defaultbridge
            object ReducedProbe {
              def reduced(): String = kettle.defaultbridge.Zone("z").describe("p")
            }
            """.trimIndent()
        val reducedOutDir = tmp.resolve("out-reduced")
        val reducedResult = ConsumerJarOracle.compileAgainst(
            mapOf("ReducedProbe.scala" to reducedSrc),
            reducedOutDir,
            listOf(d.jar),
        )
        val reducedOutcome =
            if (reducedResult.success) {
                runCatching {
                    ConsumerJarOracle.run(
                        DerivedJarResult(d.jar, d.skipped),
                        reducedOutDir,
                        "kettle.consumer.defaultbridge.ReducedProbe",
                        "reduced",
                    )
                }
            } else {
                null
            }

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        DefaultBridgeEvidence.record(
            "39-02-red-baseline",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $defaultBridgeFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  $it") }
                appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("derived .tasty entries: $tastyKeys")
                appendLine()
                appendLine("negative control (describePlain) source:")
                appendLine(plainSrc)
                appendLine("negative control compile.success = ${plainResult.success}")
                appendLine("negative control compile output:")
                appendLine(plainResult.output)
                appendLine("negative control run outcome: $plainOutcome")
                appendLine()
                appendLine("reduced-arity extension call source:")
                appendLine(reducedSrc)
                appendLine("reduced-arity compile.success = ${reducedResult.success}")
                appendLine("reduced-arity compile output:")
                appendLine(reducedResult.output)
                appendLine("reduced-arity run outcome: $reducedOutcome")
            },
        )

        assertTrue(Files.exists(d.jar), "expected derivation to produce a jar at ${d.jar}")
        assertTrue(
            tastyKeys.any { it.contains("Zones") },
            // The top-level functions in Zones.kt derive onto a per-facade "Zones$package.tasty" entry
            // (mirrors ExtensionMappingTest's own `$package` facade shape), not a plain "Zones.tasty".
            "anti-vacuity: expected a Zones-facade .tasty entry among derived entries; actual: $tastyKeys",
        )

        // Negative control: must succeed regardless of this phase's own fix -- describePlain is an
        // ordinary non-extension function, already callable today via the unchanged DEFARG-01/02/03
        // mechanism.
        assertTrue(plainResult.success, "expected describePlain to compile today\n\n${plainResult.output}")
        assertEquals("a!", plainOutcome?.getOrThrow(), "describePlain -- negative control")

        // The RED assertion, recorded honestly and permissively: IF the reduced-arity extension call
        // happens to compile and run (the fixed, post-39-02 state), it must return the correct value; if it
        // does not compile/execute (today's pre-fix state, the genuine RED this task captures), that is
        // expected and this assertion is vacuously satisfied. This lets the SAME test method stay green both
        // before and after Task 2's fix lands, mirroring CompanionFixtureTest's own permissive RED-baseline
        // shape -- the real, hard RED pin for this plan lives in DefaultArgumentMappingTest's mapper-level
        // unit test instead.
        if (reducedResult.success) {
            assertEquals(
                "p:z",
                reducedOutcome?.getOrThrow(),
                "Zone(\"z\").describe(\"p\") once the reduced-arity overload exists",
            )
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `DEFAULTBRIDGE-01 - an extension function's reduced-arity default overload compiles and executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "39-02-defaultbridge-rung3")

        // MEASURED (real Scala 3 semantics, not a Kettle gap -- ExtensionContextParamProofTest's own KDoc
        // already documents this exact fact for `kettle.extctx.doubled`): a real top-level Kotlin extension
        // function maps to a genuine Scala 3 top-level `extension` member, not a member of the receiver's
        // own type -- dot-syntax (`Zone("z").describe("p")`) needs the extension method itself in scope via
        // an explicit `import kettle.defaultbridge.describe`, exactly as dotc's own "could be made available
        // as an extension method" diagnostic suggests when the import is missing.
        val src =
            """
            package kettle.consumer.defaultbridge
            import kettle.defaultbridge.describe
            object DefaultBridgeProbe {
              def reduced(): String = kettle.defaultbridge.Zone("z").describe("p")
              def plain(): String = kettle.defaultbridge.describePlain("a")
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-rung3")
        val result = ConsumerJarOracle.compileAgainst(mapOf("DefaultBridgeProbe.scala" to src), outDir, listOf(d.jar))

        val executionOutcomes =
            if (result.success) {
                listOf("reduced", "plain").associateWith { method ->
                    runCatching {
                        ConsumerJarOracle.run(
                            DerivedJarResult(d.jar, d.skipped),
                            outDir,
                            "kettle.consumer.defaultbridge.DefaultBridgeProbe",
                            method,
                        )
                    }
                }
            } else {
                emptyMap()
            }

        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar)
        val tastyKeys = tastyEntries.keys.sorted()
        // Every skip mentioning `describe`/`Zone` is targeted -- this is the exact fact DEFAULTBRIDGE-01's
        // own rung-3 bar turns on (mirrors CompanionFixtureTest's own targeted-skip-assertion fallback,
        // since deriveRecording is deliberately not gated on d.skipped.isEmpty() -- the fixture jar may
        // legitimately carry other, unrelated skips).
        val targetedSkips = d.skipped.filter { it.contains("describe") || it.contains("Zone") }

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        DefaultBridgeEvidence.record(
            "39-02-defaultbridge-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $defaultBridgeFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("targeted skips (describe/Zone): $targetedSkips")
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

        assertTrue(
            targetedSkips.isEmpty(),
            "expected no runtime-backing skip mentioning describe/Zone; full skipped list: ${d.skipped}",
        )
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        assertEquals("p:z", executionOutcomes.getValue("reduced").getOrThrow(), "Zone(\"z\").describe(\"p\")")
        assertEquals(
            "a!",
            executionOutcomes.getValue("plain").getOrThrow(),
            "describePlain(\"a\") -- the NEGATIVE CONTROL, proving zero regression to the ordinary " +
                "non-extension DEFARG mechanism, executed alongside the fix",
        )

        // Anti-vacuity.
        assertTrue(src.contains(".describe("), "expected the compiled source to reference .describe(")
        assertTrue(
            tastyKeys.any { it.contains("Zones") },
            "expected a Zones-facade .tasty entry among derived entries; actual: $tastyKeys",
        )
    }
}
