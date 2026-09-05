package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **CPARITY-02 / CPARITY-03 / DJAR-01 / DJAR-02's rung-3 evidence, both legs.** Drives the REAL
 * `kettle-consumer` production assembler (`21-03`) -- never Phase 19's throwaway helper -- over the plain,
 * un-Kettle'd `dataEnumSealedFixture` jar (`21-01`), and proves with [ConsumerJarOracle.assertRoundTrips]
 * that a real Scala 3 consumer compiles `-Werror` and a real JVM EXECUTES concrete values for a
 * plain-published Kotlin data class (`apply`/`unapply`/`copy`), a plain enum (`values`/`fromOrdinal`/
 * `valueOf`), and (a following plan task) a genuinely multi-file two-level sealed hierarchy. Typecheck-only
 * success has repeatedly hidden real gaps in this project -- only real JVM execution counts, and only on
 * both matrix legs (3.3.8 and 3.8.4), run strictly sequentially.
 */
class DataEnumSealedProofTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick 20-02/20-04/20-05/20-06's own tests already use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * Drives the REAL `kettle-consumer` [DerivedJarAssembler] -- the production module promoted in 21-03,
     * never the `kettle-testkit`-local throwaway helper -- over [dataEnumSealedFixtureJar], adapting its own
     * `DerivedJar` result type to [ConsumerJarOracle]'s [DerivedJarResult].
     */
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
    fun `the derived jar assembles from the real front-end with zero front-end diagnostics and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("derived.jar"),
            )
        assertTrue(
            d.frontEndDiagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean data/enum/sealed fixture, got: ${d.frontEndDiagnostics}",
        )
        assertTrue(
            d.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${d.skipped}",
        )

        // Recorded verbatim for the SUMMARY (this run, this leg).
        println("[DataEnumSealedProofTest] TastyAttributionPass.Report for the whole data/enum/sealed fixture:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  created=${d.report.created.map { it.fileName }}")
        println("  alreadyAttributed=${d.report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
    }

    @Test
    fun `a plain data class round-trips apply unapply copy -- Money`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Money
            object MoneyConsumer {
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
                    mapOf("MoneyConsumer.scala" to src),
                    tmp.resolve("out-money"),
                    derived,
                    "kettle.consumer.MoneyConsumer",
                    "run",
                    8,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest Money apply/unapply/copy FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(8, value, "expected 5 + \"EUR\".length == 8 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `a plain data class round-trips equality and Product arity -- Money`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Money
            object MoneyEqualityConsumer {
              def run(): Int =
                if (Money(3, "EUR") == Money(3, "EUR")) Money(3, "EUR").productArity else -1
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("MoneyEqualityConsumer.scala" to src),
                    tmp.resolve("out-money-eq"),
                    derived,
                    "kettle.consumer.MoneyEqualityConsumer",
                    "run",
                    2,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest Money equality/productArity FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(2, value, "expected Money(...).productArity == 2 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `a plain enum round-trips values and fromOrdinal -- Suit`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Suit
            object SuitConsumer {
              def run(): Int = Suit.values.length + Suit.fromOrdinal(2).ordinal
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("SuitConsumer.scala" to src),
                    tmp.resolve("out-suit"),
                    derived,
                    "kettle.consumer.SuitConsumer",
                    "run",
                    5,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest Suit values/fromOrdinal FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(5, value, "expected Suit.values.length (3) + Suit.fromOrdinal(2).ordinal (2) == 5 on Scala ${ScalaOracle.scalaVersion}")
    }

    /**
     * The bodied-entry enum, `Palette` (`GREEN` overrides `label()`). Per `21-03-SUMMARY.md`'s measured
     * finding, the mapper's "04-02 Decision A" refusal for `GREEN`'s dropped per-entry method body is
     * recorded via `DerivedJar.mapperUnsupported` and does NOT abort mapping the rest of the enum -- the
     * case value itself, `values`/`valueOf`/`ordinal`, still assemble and back cleanly regardless. This test
     * asserts ONLY `values`/`valueOf`/`ordinal` (never `label()`, which is out of this phase's scope per
     * "04-02 Decision A"), so it is expected to hold without any contingency. Per the plan's own documented
     * contingency: if this construct is ever refused entirely or fails rung-3 on either leg, `Suit` (tested
     * above) independently proves CPARITY-02's `values`/`fromOrdinal` bar on its own -- this test would then
     * be recorded as a named, scoped partial rather than relaxing `-Werror` or touching the pickler/mapper.
     */
    @Test
    fun `a bodied-entry enum round-trips values and valueOf -- Palette`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Palette
            object PaletteConsumer {
              def run(): Int = Palette.values.length + Palette.valueOf("GREEN").ordinal
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("PaletteConsumer.scala" to src),
                    tmp.resolve("out-palette"),
                    derived,
                    "kettle.consumer.PaletteConsumer",
                    "run",
                    4,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest Palette values/valueOf FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(4, value, "expected Palette.values.length (3) + Palette.valueOf(\"GREEN\").ordinal (1) == 4 on Scala ${ScalaOracle.scalaVersion}")
    }
}
