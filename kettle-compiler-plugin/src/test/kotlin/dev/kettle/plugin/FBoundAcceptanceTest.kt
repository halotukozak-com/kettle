package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Class-level F-bounds: a single self-referencing bound (`Sorter`, the CRTP `Builder`) and a
 * non-self-referential applied bound (`Labeled`) derive and execute from real Scala 3. A class-level
 * applied bound that is one of several bounds (`Ranked`) stays refused with a located diagnostic.
 * Method-level: see the single-bound test's own KDoc.
 */
class FBoundAcceptanceTest {
    private companion object {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            class Sorter<T : Comparable<T>>(val value: T) {
                fun pick(other: T): Int = value.compareTo(other)
            }

            class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
                fun beats(other: T): Boolean = value.compareTo(other) > 0
            }

            class Plain(val n: Int)

            interface Named
            interface Aged

            class PlainMultiBound<T>(val value: T) where T : Named, T : Aged

            object MaxOf {
                fun <T : Comparable<T>> maxOf(a: T, b: T): T = if (a >= b) a else b
            }

            open class Builder<T : Builder<T>>(val count: Int) {
                fun total(other: T): Int = count + other.count
            }

            class Counter(count: Int) : Builder<Counter>(count)

            class Labeled<T : Comparable<String>>(val value: T) {
                fun rank(other: String): Int = value.compareTo(other)
            }
            """

        /** Same idiom as `DefaultArgumentAcceptanceTest`: a real consumer needs `kotlin-stdlib` transitively. */
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "FBound.kt" to FIXTURE_SOURCE.trimIndent())

    @Test
    fun `a class-level applied bound that is one of several bounds is refused with a located diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.any { it.contains("Ranked") && it.contains("[at FBound.kt:") },
            "expected a located diagnostic naming Ranked + a source line; got:\n$warningsText",
        )
        println("[FBoundAcceptanceTest] Ranked diagnostic: " + out.kettleWarnings.first { it.contains("Ranked") })

        // The module still compiled -- KettleEmittedClasspath.from itself asserts attribution.total > 0 --
        // and the sibling, non-type-parameterized declaration still emitted real TASTY.
        assertTrue(
            out.files.contains("kettle/sample/Plain.tasty"),
            "the sibling Plain declaration must still emit TASTY despite Ranked's refusal; files were: ${out.files}",
        )
        assertFalse(
            out.kettleWarnings.any { it.contains("Plain.") || it.contains(".Plain:") },
            "the unrelated sibling Plain must not itself be refused; got:\n$warningsText",
        )
    }

    @Test
    fun `a class-level multi-bound of PLAIN (non-applied) traits is unaffected`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertFalse(
            out.kettleWarnings.any { it.contains("PlainMultiBound") },
            "a class-level bound consisting ONLY of plain (non-applied) traits must NOT be refused by the " +
                "applied-bound guard; got:\n$warningsText",
        )
        assertTrue(
            out.files.contains("kettle/sample/PlainMultiBound.tasty"),
            "PlainMultiBound must still emit real TASTY; files were: ${out.files}",
        )

        // The plain-trait class-level multi-bound regression pins (IntersectionBoundGroundTruthTest.kt /
        // IntersectionBoundShapeAcceptanceTest.kt) operate at a DIFFERENT layer -- hand-built Scala3 IR
        // straight into the emitter, bypassing this mapper-level guard entirely -- so this JVM-process test
        // cannot observe their working-tree state directly.
    }

    @Test
    fun `a CRTP class-level f-bound Builder compiles, derives and executes from real Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.none { it.contains("Builder") || it.contains("Counter") },
            "expected zero Kettle warnings naming Builder or Counter; got:\n$warningsText",
        )
        assertTrue(
            out.files.contains("kettle/sample/Builder.tasty"),
            "Builder must emit real TASTY; files were: ${out.files}",
        )
        assertTrue(
            out.files.contains("kettle/sample/Counter.tasty"),
            "Counter must emit real TASTY; files were: ${out.files}",
        )
        val skipped = out.attribution.runtimeBacking.skipped
        assertTrue(
            skipped.none { it.contains("Builder") || it.contains("Counter") },
            "expected no runtime-backing skip naming Builder or Counter; got: $skipped",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("builder-consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "RunBuilder.scala" to
                    """
                    package kettle.consumer
                    final class Leaf(n: Int) extends kettle.sample.Builder[Leaf](n)
                    object RunBuilder:
                      def run: Int = new kettle.sample.Builder[kettle.sample.Counter](2).total(new kettle.sample.Counter(3))
                      def inherited: Int = new kettle.sample.Counter(3).total(new kettle.sample.Counter(4))
                      def scalaSide: Int = new Leaf(1).total(new Leaf(10))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "expected the Builder consumer to compile against Kettle-derived Builder/Counter:\n" + compiled.output,
        )
        assertFalse(
            compiled.output.contains("Cyclic reference"),
            "expected no Cyclic reference while compiling the Builder consumer:\n" + compiled.output,
        )

        val classpath = listOf(compiled.outDir, out.classesDir, kotlinStdlibJar)
        val run = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.RunBuilder", "run")
        val inherited = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.RunBuilder", "inherited")
        val scalaSide = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.RunBuilder", "scalaSide")
        println(
            "[FBoundAcceptanceTest] RUNG3 ${ScalaOracle.scalaVersion} Builder run=$run inherited=$inherited scalaSide=$scalaSide",
        )

        assertEquals(5, run, "expected new Builder[Counter](2).total(new Counter(3)) == 5; got: $run")
        assertEquals(7, inherited, "expected new Counter(3).total(new Counter(4)) == 7; got: $inherited")
        assertEquals(11, scalaSide, "expected new Leaf(1).total(new Leaf(10)) == 11; got: $scalaSide")
    }

    @Test
    fun `a class-level f-bounded Sorter compiles, derives and executes from real Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.none { it.contains("Sorter") },
            "expected zero Kettle warnings naming Sorter; got:\n$warningsText",
        )
        assertTrue(
            out.files.contains("kettle/sample/Sorter.tasty"),
            "Sorter must emit real TASTY; files were: ${out.files}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("sorter-consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "RunSorter.scala" to
                    """
                    package kettle.consumer
                    final class Num(val n: Int) extends java.lang.Comparable[Num]:
                      def compareTo(o: Num): Int = n - o.n
                    object RunSorter:
                      def run: Int = new kettle.sample.Sorter[Num](new Num(9)).pick(new Num(4))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "expected the Sorter consumer to compile against Kettle-derived Sorter:\n" + compiled.output,
        )

        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.RunSorter",
            "run",
        )
        println("[FBoundAcceptanceTest] RUNG3 ${ScalaOracle.scalaVersion} Sorter run=$result")
        assertEquals(5, result, "expected new Sorter[Num](new Num(9)).pick(new Num(4)) == 5; got: $result")
    }

    @Test
    fun `a non-self-referential class-level applied bound compiles, derives and executes from real Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        assertTrue(
            out.kettleWarnings.none { it.contains("Labeled") },
            "expected zero Kettle warnings naming Labeled; got:\n$warningsText",
        )
        assertTrue(
            out.files.contains("kettle/sample/Labeled.tasty"),
            "Labeled must emit real TASTY; files were: ${out.files}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("labeled-consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "RunLabeled.scala" to
                    """
                    package kettle.consumer
                    object RunLabeled:
                      def run: Int = new kettle.sample.Labeled[String]("b").rank("a")
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "expected the Labeled consumer to compile against Kettle-derived Labeled:\n" + compiled.output,
        )

        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.RunLabeled",
            "run",
        )
        println("[FBoundAcceptanceTest] RUNG3 ${ScalaOracle.scalaVersion} Labeled run=$result")
        assertEquals(1, result, "expected new Labeled[String](\"b\").rank(\"a\") == 1; got: $result")
    }

    // ---- The method-level f-bound fork -------------------------------------------------------

    /**
     * A method type parameter with a single self-referencing bound (`fun <T : Comparable<T>>
     * maxOf(...)`) compiles and executes from real Scala 3: the forwarder's descriptor erases to the
     * bound's own raw erasure, matching kotlinc's real method. Calls use `java.lang.Integer`, since
     * `scala.Int` is never itself a subtype of `Comparable[Int]` -- only its boxed form is.
     */
    @Test
    fun `a single-bound f-bounded method type parameter compiles and executes from real Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")

        // (a) no MaxOf-naming diagnostic at all -- the declaration is no longer refused.
        assertEquals(
            0,
            out.kettleWarnings.count { it.contains("MaxOf") },
            "expected zero Kettle warnings naming MaxOf (the single-bound case is supported); got:\n$warningsText",
        )

        // (b) anti-vacuity: the declaration really emitted real TASTY.
        assertTrue(
            out.files.contains("kettle/sample/MaxOf.tasty"),
            "MaxOf must emit real TASTY; files were: ${out.files}",
        )

        // (c) no runtime-backing skip naming MaxOf.maxOf -- the module-facade forwarder's descriptor now
        // matches kotlinc's real, bound-erased method.
        val skipped = out.attribution.runtimeBacking.skipped
        assertTrue(
            skipped.none { it.contains("MaxOf.maxOf") },
            "expected no runtime-backing skip naming MaxOf.maxOf; got: $skipped",
        )

        // (d) a real Scala 3 consumer COMPILES against the emitted MaxOf.
        val consumerOut = Files.createDirectories(tmp.resolve("maxof-consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Run3.scala" to
                    """
                    package kettle.consumer
                    object Run3:
                      def run: Int = kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "expected kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7) to compile against the bound-erased forwarder:\n" +
                compiled.output,
        )

        // (e) the compiled consumer EXECUTES on a real JVM and returns the concrete value 7, not merely a
        // zero exit code / successful compile.
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.Run3",
            "run",
        )
        assertEquals(7, result, "expected kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7) to return 7; got: $result")
    }
}
