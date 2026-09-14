package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Phase 24 / 24-01 Task 3 -- Open Question 1 (24-RESEARCH.md § "4. `-Ycheck` flag"): a Wave-0 probe,
 * settling whether the ALREADY-SHIPPED Phase-21/22 consumer-path TASTY (the `dataEnumSealedFixture`, the
 * same fixture [dev.kettle.testkit.consumer.DataEnumSealedProofTest] proves rung-3 against) passes
 * `scalac -Ycheck:all` -- BEFORE the Arrow gate (CVALID-01) or the version-skew slice (CVALID-02) depend on
 * it. `-Ycheck:all` goes through `ConsumerJarOracle.assertRoundTrips`'s `options` parameter, NEVER `.run`
 * (24-RESEARCH.md §4: `run` takes no options at all).
 *
 * This test drives the REAL `DerivedJarAssembler.assemble` + `ConsumerJarOracle.assertRoundTrips` over the
 * `dataEnumSealedFixture` jar, asserting the SAME concrete executed value
 * `DataEnumSealedProofTest`'s "a plain data class round-trips apply unapply copy -- Money" test asserts
 * WITHOUT `-Ycheck`, now WITH `-Ycheck:all` added to `options`. Runs on BOTH matrix legs via the existing
 * `-PscalaTestVersion` matrix (`kettle-testkit/build.gradle.kts`'s `scalaTestVersion` knob) -- verified by
 * running the verify command once per leg (24-01-SUMMARY.md records the per-leg result verbatim).
 *
 * MEASURED RESULT (24-01-SUMMARY.md): `-Ycheck:all` PASSES on BOTH 3.3.8 and 3.8.4 against this fixture's
 * generated TASTY -- this test therefore ships as a PERMANENT regression guard (per the plan's own
 * "leave it as-is" branch), never `@Disabled`, and Plans 02/04 may rely on `-Ycheck:all` (not the
 * `-Ycheck:typer` fallback).
 */
class YcheckProbeTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick DataEnumSealedProofTest's own tests use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /** Verbatim copy of `DataEnumSealedProofTest.derived(tmp)` -- drives the REAL `kettle-consumer`
     * [DerivedJarAssembler], never a hand-built stand-in. */
    private fun derived(tmp: Path): DerivedJarResult {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("data-enum-sealed-derived.jar"),
            )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    @Test
    fun `-Ycheck-all passes on the already-shipped Money round-trip TASTY`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Money
            object MoneyYcheckConsumer {
              def run(): Int = {
                val m = Money(3, "EUR")
                val n = m.copy(amount = 5)
                n match { case Money(a, c) => a + c.length }
              }
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("MoneyYcheckConsumer.scala" to src),
                    tmp.resolve("out-money-ycheck"),
                    derived,
                    "kettle.consumer.MoneyYcheckConsumer",
                    "run",
                    8,
                    options = listOf("-Werror", "-Ycheck:all"),
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "YcheckProbeTest -Ycheck:all FAILED on Scala ${ScalaOracle.scalaVersion} -- record this " +
                        "verbatim in 24-01-SUMMARY.md as the measured finding: ${e.message}",
                    e,
                )
            }
        assertEquals(
            8,
            value,
            "expected 5 + \"EUR\".length == 8 on Scala ${ScalaOracle.scalaVersion} under -Ycheck:all",
        )
    }
}
