package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.MemberRef
import dev.kettle.testkit.RefKind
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
 * The `varargFixture` jar's own derivation/compile/execute baseline -- the pre-fix RED measurement
 * Phase 40's own downstream plans (40-02..40-07) branch against. Mirrors `DefaultBridgeFixtureTest`'s
 * exact derive/deriveRecording/record-before-assert shape.
 *
 * This test class touches zero production code. It only drives the real production
 * [DerivedJarAssembler.assemble] over the plain-kotlinc `varargFixture` jar and inspects real,
 * ASM-read bytecode and real JVM execution.
 */
class VarargFixtureTest {
    private val varargFixtureJar: Path = Path.of(
        System.getProperty("kettle.varargFixture.jar")
            ?: error("kettle.varargFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = varargFixtureJar,
        classpath = emptyList(),
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("vararg-fixture-derived.jar"),
    )

    /**
     * Wraps [derive] in `runCatching`, records via [VarargEvidence] before rethrowing -- the Scala
     * matrix leg, the fixture jar path, and either the full stack trace of the thrown `Throwable` or the
     * full derivation report. Recording always happens before any assertion or rethrow so a red run never
     * destroys its own evidence.
     */
    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar {
        val outcome = runCatching { derive(tmp) }
        val report = buildString {
            appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
            appendLine("fixture jar: $varargFixtureJar")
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
        VarargEvidence.record(baseName, report)
        return outcome.getOrThrow()
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `RED BASELINE - a Scala T-star call against the vararg fixture does not work today`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "40-01-red-baseline")

        // NEGATIVE CONTROL: an ordinary, array-free top-level function, compiled and run in its own
        // compilation unit and out-dir so a failing vararg probe can never drag it down.
        val plainSrc = """
            package kettle.consumer.vararg
            object PlainProbe { def plain(): Int = kettle.vararg.plain("abcd") }
        """.trimIndent()
        val plainOutDir = tmp.resolve("out-plain")
        val plainResult = ConsumerJarOracle.compileAgainst(
            mapOf("PlainProbe.scala" to plainSrc),
            plainOutDir,
            listOf(d.jar),
        )
        val plainRunOutcome = if (plainResult.success) {
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar, d.skipped),
                    plainOutDir,
                    "kettle.consumer.vararg.PlainProbe",
                    "plain",
                )
            }
        } else {
            null
        }

        // TRIGGER, attempt 1: a bare qualified T* call, in its own compilation unit and out-dir.
        val qualifiedSrc = """
            package kettle.consumer.vararg
            object EchoProbeQualified { def echo(): Int = kettle.vararg.echo("a", "b", "c") }
        """.trimIndent()
        val qualifiedOutDir = tmp.resolve("out-echo-qualified")
        val qualifiedResult = ConsumerJarOracle.compileAgainst(
            mapOf("EchoProbeQualified.scala" to qualifiedSrc),
            qualifiedOutDir,
            listOf(d.jar),
        )

        // TRIGGER, attempt 2: plan 39-02 already measured that a real Scala 3 dot-syntax call to a
        // top-level Kotlin function needs an explicit import in scope -- try the same fallback here,
        // in its own separate compilation unit and out-dir so neither attempt can mask the other.
        val importedSrc = """
            package kettle.consumer.vararg
            import kettle.vararg.echo
            object EchoProbeImported { def echo2(): Int = echo("a", "b", "c") }
        """.trimIndent()
        val importedOutDir = tmp.resolve("out-echo-imported")
        val importedResult = ConsumerJarOracle.compileAgainst(
            mapOf("EchoProbeImported.scala" to importedSrc),
            importedOutDir,
            listOf(d.jar),
        )

        val qualifiedRefs = if (qualifiedResult.success) {
            ClassFileFacts.referencesFrom(qualifiedOutDir, "kettle/vararg/")
        } else {
            emptySet()
        }
        val importedRefs = if (importedResult.success) {
            ClassFileFacts.referencesFrom(importedOutDir, "kettle/vararg/")
        } else {
            emptySet()
        }

        val rawArrayEchoRef = MemberRef(RefKind.METHOD, "kettle/vararg/EchoKt", "echo", "([Ljava/lang/String;)I")
        val triggerProducedRawArrayCallSite =
            rawArrayEchoRef in qualifiedRefs || rawArrayEchoRef in importedRefs

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        VarargEvidence.record(
            "40-01-red-baseline-consumer",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $varargFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  $it") }
                appendLine()
                appendLine("=== NEGATIVE CONTROL (kettle.vararg.plain) ===")
                appendLine(plainSrc)
                appendLine("compile.success = ${plainResult.success}")
                appendLine("compile output:")
                appendLine(plainResult.output)
                appendLine("run outcome: $plainRunOutcome")
                appendLine()
                appendLine("=== TRIGGER attempt 1 (bare qualified T* call) ===")
                appendLine(qualifiedSrc)
                appendLine("compile.success = ${qualifiedResult.success}")
                appendLine("compile output:")
                appendLine(qualifiedResult.output)
                appendLine("referencesFrom(qualifiedOutDir, \"kettle/vararg/\") = $qualifiedRefs")
                appendLine()
                appendLine("=== TRIGGER attempt 2 (import + bare T* call) ===")
                appendLine(importedSrc)
                appendLine("compile.success = ${importedResult.success}")
                appendLine("compile output:")
                appendLine(importedResult.output)
                appendLine("referencesFrom(importedOutDir, \"kettle/vararg/\") = $importedRefs")
                appendLine()
                appendLine("triggerProducedRawArrayCallSite (expected raw array MemberRef $rawArrayEchoRef " +
                    "present in either attempt's referencesFrom) = $triggerProducedRawArrayCallSite")
            },
        )

        // Only what is certain today and must stay true: the NEGATIVE CONTROL compiles and executes.
        assertTrue(plainResult.success, "expected kettle.vararg.plain to compile today\n\n${plainResult.output}")
        assertEquals(4, plainRunOutcome?.getOrThrow(), "plain(\"abcd\") -- negative control")

        // The RED assertion this plan's downstream GREEN proof (40-05) inverts: the trigger must NOT yet
        // both compile AND produce a raw-array echo(...) call site.
        assertTrue(
            !triggerProducedRawArrayCallSite,
            "expected the T* call against the vararg fixture to NOT yet produce a raw-array call site " +
                "today; qualifiedRefs=$qualifiedRefs importedRefs=$importedRefs",
        )
    }
}
