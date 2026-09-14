package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
 * `valueOf`), and a genuinely multi-file two-level sealed hierarchy (exhaustive `match` at every level, no
 * fallback branch). Typecheck-only success has repeatedly hidden real gaps in this project -- only real JVM
 * execution counts, and only on both matrix legs (3.3.8 and 3.8.4), run strictly sequentially.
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
        assertEquals(
            5,
            value,
            "expected Suit.values.length (3) + Suit.fromOrdinal(2).ordinal (2) == 5 on Scala ${ScalaOracle.scalaVersion}",
        )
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
        assertEquals(
            4,
            value,
            "expected Palette.values.length (3) + Palette.valueOf(\"GREEN\").ordinal (1) == 4 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * CPARITY-03, level 1: `Shape`'s own two-way split (`Circle` vs. the sealed `Polygon`), with NO fallback
     * branch. `poly` is deliberately a stub here (level 2's own exhaustiveness is proven independently by the
     * next test) -- this test isolates level 1's own exhaustiveness and executes a concrete value.
     */
    @Test
    fun `level 1 sealed match is exhaustive with no fallback branch -- Shape`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.{Circle, Polygon, Shape, Square}
            object Level1ShapeConsumer {
              def poly(p: Polygon): Int = 0
              def area(s: Shape): Int = s match {
                case Circle(r) => r
                case p: Polygon => poly(p)
              }
              def run(): Int = area(Circle(5)) + area(Square(9))
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("Level1ShapeConsumer.scala" to src),
                    tmp.resolve("out-level1"),
                    derived,
                    "kettle.consumer.Level1ShapeConsumer",
                    "run",
                    5,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest level-1 exhaustiveness FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            5,
            value,
            "expected area(Circle(5)) + area(Square(9)) (stubbed poly) == 5 + 0 == 5 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * CPARITY-03, level 2: `Polygon`'s own two-way split (`Square` vs. `Triangle`), with NO fallback branch,
     * combined with the real (non-stub) level-1 `area` from a SEPARATE object so both levels are genuinely
     * exhaustively checked simultaneously in the same consumer source.
     */
    @Test
    fun `level 2 sealed match is exhaustive with no fallback branch -- Polygon, combined with level 1`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.{Circle, Polygon, Shape, Square, Triangle}
            object ShapeConsumer {
              def poly(p: Polygon): Int = p match {
                case Square(s) => s * 10
                case Triangle(b, h) => b * h
              }
              def area(s: Shape): Int = s match {
                case Circle(r) => r
                case p: Polygon => poly(p)
              }
              def run(): Int = area(Circle(1)) + area(Square(2)) + area(Triangle(3, 4))
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("ShapeConsumer.scala" to src),
                    tmp.resolve("out-level2"),
                    derived,
                    "kettle.consumer.ShapeConsumer",
                    "run",
                    33,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest level-2 exhaustiveness FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            33,
            value,
            "expected area(Circle(1)) + area(Square(2)) + area(Triangle(3, 4)) == 1 + 20 + 12 == 33 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * **The load-bearing falsifiability control of this plan.** Without this test, the two tests above would
     * pass just as happily against a hierarchy that had silently failed to seal (`emitSealed = decl.isSealed
     * && sealedReason == null`, `KotlinToScala3Mapper.kt` -- a match listing every case still compiles fine
     * on an UNSEALED parent). This is the ONE legitimate non-execution assertion in this class: a consumer
     * that OMITS the `Triangle` branch must FAIL to compile under `-Werror`, and the compiler output must
     * mention match exhaustivity -- proving the hierarchy genuinely sealed, not merely a coincidentally
     * complete-looking match.
     */
    @Test
    fun `omitting the Triangle branch fails -Werror compilation with an exhaustivity diagnostic`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.{Polygon, Square}
            object IncompletePolyConsumer {
              def poly(p: Polygon): Int = p match {
                case Square(s) => s * 10
              }
              def run(): Int = poly(Square(1))
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compile(
            mapOf("IncompletePolyConsumer.scala" to src),
            tmp.resolve("out-incomplete"),
            derived,
        )
        assertFalse(
            result.success,
            "expected the incomplete match (missing the Triangle branch) to FAIL -Werror compilation on Scala ${ScalaOracle.scalaVersion}",
        )
        val mentionsExhaustivity = result.output.contains("exhaustive", ignoreCase = true)
        assertTrue(
            mentionsExhaustivity,
            "expected the compiler output to mention match exhaustivity on Scala ${ScalaOracle.scalaVersion}, got:\n${result.output}",
        )
        // Recorded verbatim for the SUMMARY, per leg (dotty's exact wording differs between legs).
        println("[DataEnumSealedProofTest] measured exhaustivity diagnostic on Scala ${ScalaOracle.scalaVersion}:")
        println(result.output)
    }

    /**
     * `Mirror` derivation, proven opportunistically -- it comes free from the unchanged mapper (`21-RESEARCH.md`
     * "Don't Hand-Roll") and ROADMAP.md's success criterion 2 names it. A `derives` clause cannot be attached
     * to an imported Kotlin-sourced type at the use site, so `summon` + `fromProduct`/`.ordinal` IS the
     * consumer-side equivalent of 21-CONTEXT.md's "`derives Mirror.Product` / `Mirror.Sum`" requirement.
     * **This does NOT tick CPARITY-05** (Phase 22's requirement) -- said explicitly here so the bookkeeping
     * cannot drift.
     */
    @Test
    fun `Mirror ProductOf resolves for Money with zero Kettle-authored Mirror code`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Money
            object MirrorProductConsumer {
              def run(): Int =
                summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((7, "GBP")).asInstanceOf[Money].amount
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("MirrorProductConsumer.scala" to src),
                    tmp.resolve("out-mirror-product"),
                    derived,
                    "kettle.consumer.MirrorProductConsumer",
                    "run",
                    7,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "DataEnumSealedProofTest Mirror.ProductOf[Money] FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            7,
            value,
            "expected Mirror.ProductOf[Money].fromProduct((7, \"GBP\")).amount == 7 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * `Mirror.SumOf[Shape].ordinal(Circle(1))` -- a Mirror.Sum's child order is a MEASURED fact (the order
     * `SealedHierarchySynthesis.childAnnotations` emits `@Child` annotations in, mirroring
     * `KClassDecl.sealedSubclasses`' own declaration order), not a guaranteed constant -- recorded verbatim
     * in the SUMMARY, per leg.
     */
    @Test
    fun `Mirror SumOf resolves for the sealed Shape root with zero Kettle-authored Mirror code`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.{Circle, Shape}
            object MirrorSumConsumer {
              def run(): Int = summon[scala.deriving.Mirror.SumOf[Shape]].ordinal(Circle(1))
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-mirror-sum")
        val compiled = ConsumerJarOracle.compile(mapOf("MirrorSumConsumer.scala" to src), outDir, derived)
        assertTrue(compiled.success, "Mirror.SumOf[Shape] consumer must compile -Werror:\n${compiled.output}")
        val value = ConsumerJarOracle.run(derived, outDir, "kettle.consumer.MirrorSumConsumer", "run")
        // Recorded verbatim for the SUMMARY, per leg -- the measured ordinal, not a guessed constant.
        println(
            "[DataEnumSealedProofTest] measured Mirror.SumOf[Shape].ordinal(Circle(1)) on Scala ${ScalaOracle.scalaVersion}: $value",
        )
        assertTrue(value is Int, "expected a concrete Int ordinal, got: $value")
    }
}
