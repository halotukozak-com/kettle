package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * **CPARITY-05's OWN dedicated, both-legs formal validation of `scala.deriving.Mirror` derivation.**
 *
 * Phase 21's [DataEnumSealedProofTest] (its `Mirror ProductOf` / `Mirror SumOf` tests) already proved
 * `Mirror.ProductOf` and `Mirror.SumOf` resolve and execute *opportunistically* for a plain-published
 * Kotlin data class and sealed hierarchy -- but `21-04-SUMMARY.md` and `21-06-SUMMARY.md`'s own
 * key-decisions explicitly barred that opportunistic proof from ticking CPARITY-05, which belongs to
 * Phase 22. This class is the independent sibling those decisions called for:
 *
 * - a genuinely separate test class with its own [derived] helper -- a verbatim-*shaped* but fully
 *   independent copy that does NOT import, call into, or depend on [DataEnumSealedProofTest];
 * - its own rung-3 `scalac -Werror` compiles + real JVM executions;
 * - its own freshly *measured* `Mirror.SumOf[Shape]` ordinals (a `Mirror.Sum`'s child order is a
 *   measured fact -- never assumed equal to 21-04's recorded value without re-measuring here).
 *
 * **It is the existence of THIS class that lets the phase's closing plan (22-07) tick CPARITY-05 from
 * its own evidence.** [DataEnumSealedProofTest]'s own Mirror tests remain valid but deliberately
 * *uncited* evidence for that requirement (per `21-06-SUMMARY.md`'s own decision).
 *
 * Reuses Phase 21's `dataEnumSealedFixture` SHAPES (`kettle.dataenum.Money` data class;
 * `kettle.dataenum.Shape` / `Circle` / `Polygon` / `Square` / `Triangle` two-level sealed hierarchy) --
 * reusing the fixture shapes is explicitly fine per `22-CONTEXT.md` -- but derives and executes them
 * through this new test surface. Kettle hand-rolls no `Mirror` *instance* and no `fromProduct` /
 * `ordinal` *derivation logic* -- the actual `given Mirror` is scalac-synthesized at the consumer
 * site from the standard companion surface Kettle's mapper/emitter pickle (the `MirroredMonoType`
 * alias + `scala.deriving.Mirror.Product` / `Mirror.Sum` marker parent that every native Scala 3 case
 * class / enum carries). The final test pins that accurate invariant as a standing, falsifiable
 * filesystem check (see its own KDoc -- the plan's original "grep returns nothing" phrasing was
 * inaccurate). This Phase 4/9 mapping is untouched by 22-01/22-02.
 */
class MirrorFormalValidationTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    // Borrow a real class's own jar -- kotlin.Unit's class file lives inside the real kotlin-stdlib jar
    // already on this module's own runtime classpath (same trick 20-02/21-04's tests use).
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * Independent copy of [DataEnumSealedProofTest]'s `derived(tmp)` helper *shape* -- the SAME
     * production `kettle-consumer` assembler over the SAME fixture jar, but a standalone copy in this
     * file so this class never depends on Phase 21's test class.
     */
    private fun derived(tmp: Path): DerivedJarResult {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("mirror-formal-validation-derived.jar"),
            )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    @Test
    fun `the derived jar assembles with zero front-end diagnostics and zero runtime-backing skips`(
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
            "expected zero front-end diagnostics on the data/enum/sealed fixture, got: ${d.frontEndDiagnostics}",
        )
        assertTrue(d.skipped.isEmpty(), "expected zero runtime-backing skips, got: ${d.skipped}")
    }

    @Test
    fun `Mirror ProductOf fromProduct round-trips the first field -- Money amount`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Money
            object MirrorProductAmountConsumer {
              def run(): Int =
                summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].amount
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("MirrorProductAmountConsumer.scala" to src),
                    tmp.resolve("out-mirror-product-amount"),
                    derived,
                    "kettle.consumer.MirrorProductAmountConsumer",
                    "run",
                    11,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "MirrorFormalValidationTest Mirror.ProductOf[Money].amount FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            11,
            value,
            "expected Mirror.ProductOf[Money].fromProduct((11, \"USD\")).amount == 11 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    @Test
    fun `Mirror ProductOf fromProduct round-trips the second field too -- Money currency`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.Money
            object MirrorProductCurrencyConsumer {
              def run(): String =
                summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].currency
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("MirrorProductCurrencyConsumer.scala" to src),
                    tmp.resolve("out-mirror-product-currency"),
                    derived,
                    "kettle.consumer.MirrorProductCurrencyConsumer",
                    "run",
                    "USD",
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "MirrorFormalValidationTest Mirror.ProductOf[Money].currency FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            "USD",
            value,
            "expected BOTH fields round-trip -- .currency == \"USD\", not just the first field, on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    @Test
    fun `Mirror SumOf ordinal executes to a concrete Int -- Circle(1), measured not assumed`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.{Circle, Shape}
            object MirrorSumCircleConsumer {
              def run(): Int = summon[scala.deriving.Mirror.SumOf[Shape]].ordinal(Circle(1))
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-mirror-sum-circle")
        val compiled = ConsumerJarOracle.compile(mapOf("MirrorSumCircleConsumer.scala" to src), outDir, derived)
        assertTrue(
            compiled.success,
            "Mirror.SumOf[Shape] consumer must compile -Werror on Scala ${ScalaOracle.scalaVersion}:\n${compiled.output}",
        )
        val value = ConsumerJarOracle.run(derived, outDir, "kettle.consumer.MirrorSumCircleConsumer", "run")
        // Recorded verbatim for the SUMMARY, per leg -- the measured ordinal, not a copied literal.
        println(
            "[MirrorFormalValidationTest] measured Mirror.SumOf[Shape].ordinal(Circle(1)) on Scala ${ScalaOracle.scalaVersion}: $value",
        )
        assertTrue(value is Int, "expected a concrete Int ordinal, got: $value")
    }

    @Test
    fun `Mirror SumOf ordinal discriminates cases -- Square(2) differs from Circle(1)`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.dataenum.{Circle, Shape, Square}
            object MirrorSumDiscriminationConsumer {
              private val m = summon[scala.deriving.Mirror.SumOf[Shape]]
              def circleOrdinal(): Int = m.ordinal(Circle(1))
              def squareOrdinal(): Int = m.ordinal(Square(2))
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-mirror-sum-discrim")
        val compiled =
            ConsumerJarOracle.compile(mapOf("MirrorSumDiscriminationConsumer.scala" to src), outDir, derived)
        assertTrue(
            compiled.success,
            "Mirror.SumOf discrimination consumer must compile -Werror on Scala ${ScalaOracle.scalaVersion}:\n${compiled.output}",
        )
        val circle =
            ConsumerJarOracle.run(derived, outDir, "kettle.consumer.MirrorSumDiscriminationConsumer", "circleOrdinal")
        val square =
            ConsumerJarOracle.run(derived, outDir, "kettle.consumer.MirrorSumDiscriminationConsumer", "squareOrdinal")
        // Recorded verbatim for the SUMMARY, per leg.
        println(
            "[MirrorFormalValidationTest] measured Mirror.SumOf[Shape] ordinals on Scala ${ScalaOracle.scalaVersion}: " +
                "Circle(1)=$circle Square(2)=$square",
        )
        assertTrue(circle is Int && square is Int, "expected concrete Int ordinals, got Circle=$circle Square=$square")
        assertNotEquals(
            circle,
            square,
            "ordinal must genuinely discriminate cases, not degenerate to a constant, on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * **The standing falsifiability control for the "no hand-rolled Mirror" bar.**
     *
     * NOTE (measured, 22-03): the plan's original phrasing -- "`grep -rn "Mirror" <mapper/emitter/model
     * src/main>` returns nothing" -- is *inaccurate* and always was. Kettle's mapper/emitter DO
     * deliberately synthesize the **standard companion `Mirror` surface** every native Scala 3 case
     * class / enum carries: the `MirroredMonoType` type alias and the `scala.deriving.Mirror.Product` /
     * `scala.deriving.Mirror.Sum` marker parent (`CaseClassSynthesis.mirrorParent`/`mirrorTypeAlias`/
     * `mirrorMembers`, `EnumSynthesis`'s `Mirror.Sum` scaffolding, the `MIRROR*` `Scala3TypeRef`
     * constants, the erased `scala/deriving/Mirror$Product|Sum` internal names) -- every shape measured
     * against real scalac in Phase 4's ground-truth tests. That surface is *what makes*
     * `summon[Mirror.Of[...]]` resolve on the consumer side.
     *
     * What Kettle does NOT do -- and this test pins -- is hand-roll a `Mirror` *instance* or any
     * `fromProduct` / `ordinal` *derivation logic*: scalac still synthesizes the actual `given
     * Mirror` at the consumer site from the pickled companion surface, exactly as for a native case
     * class. So this test asserts the accurate invariant in two parts:
     *  (a) no production (`src/main`) source in any module declares a `scala.deriving.Mirror` instance;
     *  (b) the set of mapper/emitter/model `src/main` files that reference the `Mirror` API is
     *      unchanged from the measured baseline -- a NEW file joining it means someone touched Mirror
     *      handling and must consciously re-confirm it is still "just the standard surface" (and update
     *      this baseline + `22-03-SUMMARY.md`).
     */
    @Test
    fun `no hand-rolled Mirror instance exists and Mirror-surface synthesis stays confined to its known sites`() {
        val root = repoRoot()

        // (a) No Kettle production source hand-rolls a scala.deriving.Mirror instance / derivation.
        val handRollRegex =
            Regex(
                """given\s+\w+\s*:\s*[\w.]*Mirror\b""" +
                    """|:\s*[\w.]*Mirror\.(Product|Sum)\b\s*(=|\{|$)""" +
                    """|\bextends\s+[\w.]*Mirror\.(Product|Sum)\b""" +
                    """|\bnew\s+[\w.]*Mirror\b""",
            )
        val handRolled = mutableListOf<String>()
        root.toFile().listFiles { f -> f.isDirectory && f.name.startsWith("kettle-") }.orEmpty().forEach { module ->
            val mainDir = module.resolve("src/main")
            if (mainDir.isDirectory) {
                mainDir.walkTopDown()
                    .filter { it.isFile && (it.extension == "kt" || it.extension == "scala") }
                    .forEach { file ->
                        file.readLines().forEachIndexed { idx, line ->
                            val code = line.substringBefore("//").trim()
                            if (!code.startsWith("*") && handRollRegex.containsMatchIn(code)) {
                                handRolled += "${root.relativize(file.toPath())}:${idx + 1}: ${line.trim()}"
                            }
                        }
                    }
            }
        }
        assertTrue(
            handRolled.isEmpty(),
            "expected ZERO hand-rolled scala.deriving.Mirror instances in production sources -- the Mirror " +
                "given must be scalac-synthesized from the pickled companion surface. Found:\n" +
                handRolled.joinToString("\n"),
        )

        // (b) Mirror-surface synthesis stays confined to its known, measured-against-real-scalac sites.
        val mirrorToken = Regex("""Mirror(?!s)""") // the Scala API word, not the English "Mirrors"
        val surfaceFiles = sortedSetOf<String>()
        listOf("kettle-mapper/src/main", "kettle-tasty-emitter/src/main", "kettle-model/src/main").forEach { rel ->
            val dir = root.resolve(rel)
            check(Files.isDirectory(dir)) { "expected source directory to exist: $dir" }
            dir.toFile().walkTopDown().filter { it.isFile }.forEach { file ->
                if (file.readLines().any { mirrorToken.containsMatchIn(it) }) {
                    surfaceFiles += root.relativize(file.toPath()).toString().replace('\\', '/')
                }
            }
        }
        val baseline =
            sortedSetOf(
                "kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt",
                "kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt",
                "kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt",
                "kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt",
                "kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt",
                "kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt",
                "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt",
                "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt",
                "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt",
                "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt",
            )
        assertEquals(
            baseline,
            surfaceFiles,
            "the set of mapper/emitter/model src/main files referencing the Scala Mirror API changed -- " +
                "re-confirm Kettle still only emits the STANDARD companion surface (no hand-rolled derivation), " +
                "then update this baseline and 22-03-SUMMARY.md",
        )
    }

    private fun repoRoot(): Path {
        var dir: Path? = Path.of("").toAbsolutePath()
        while (dir != null) {
            if (Files.isRegularFile(dir.resolve("settings.gradle.kts"))) return dir
            dir = dir.parent
        }
        error("could not locate repo root (no settings.gradle.kts above ${Path.of("").toAbsolutePath()})")
    }
}
