package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * FIDELITY-02 (`.planning/FEATURE-PARITY.md`): a Kotlin `operator`-flagged function whose name matches a
 * recognized Scala operator convention (`plus` -> `+`, `get`/`invoke` -> `apply`, `unaryMinus` -> `unary_-`,
 * ...) is callable from Scala with real operator/indexing syntax, alongside the always-unchanged plain-named
 * method. Real pipeline, executed (not just typechecked): real kotlinc 2.4.0 -> real Kettle plugin -> real
 * scalac -> real JVM. Follows [FunInterfaceAcceptanceTest]'s/[InternalVisibilityAcceptanceTest]'s exact
 * harness idiom.
 *
 * Exercises `plus`/`minus`/`times`/`unaryPlus`/`unaryMinus`/`not`/`get`/`invoke`/`set` (9 of FIDELITY-02's
 * 11 named operators) rung-3 executed, plus the negative control. `contains`/`compareTo`/`rangeTo` and the
 * compound-assignment operators (`plusAssign`, ...) are deliberately EXCLUDED from FIDELITY-02's scope
 * (`.planning/FEATURE-PARITY.md` row 22) — they map to different Scala mechanisms (`Ordered`, `Range`,
 * `var`-rebinding), not a simple symbolic rename.
 */
class OperatorOverloadAcceptanceTest {
    private companion object {
        // A String-parameter regression fixture doesn't appear here, but Vec's own fields are Int and its
        // methods carry no Intrinsics.checkNotNullParameter call either way -- kotlin-stdlib is still needed
        // on the execution classpath because kotlinc's own generated equals()/toString()/data-class
        // machinery for `Vec`/`Grid` reach into kotlin.jvm.internal.Intrinsics regardless (the same
        // ContextParameterAcceptanceTest/DefaultArgumentAcceptanceTest idiom).
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            // x/y are deliberately private (not Scala-callable Kotlin properties -- FIDELITY-11's own
            // PLAIN_ACCESSORS scope, orthogonal to this test) -- `show()` is the one Scala-callable surface,
            // keeping this fixture focused on operator overloading alone.
            class Vec(private val x: Int, private val y: Int) {
                fun show(): String = x.toString() + "," + y.toString()
                operator fun plus(other: Vec): Vec = Vec(x + other.x, y + other.y)
                operator fun minus(other: Vec): Vec = Vec(x - other.x, y - other.y)
                operator fun times(k: Int): Vec = Vec(x * k, y * k)
                operator fun unaryPlus(): Vec = Vec(x, y)
                operator fun unaryMinus(): Vec = Vec(-x, -y)
            }

            class Flag(private val on: Boolean) {
                operator fun not(): Boolean = !on
            }

            class Slots {
                private val backing = HashMap<Int, Int>()
                operator fun get(i: Int): Int = backing[i] ?: -1
                operator fun set(i: Int, v: Int) { backing[i] = v }
            }

            class Grid(private val base: Int) {
                operator fun get(i: Int): Int = base + i * 10
            }

            class Adder(private val base: Int) {
                operator fun invoke(x: Int): Int = base + x
            }

            // A plain, non-operator method coincidentally named `get` -- the negative/regression control:
            // no `apply` alias should be synthesized for it.
            class PlainGetter(private val base: Int) {
                fun get(i: Int): Int = base + i * 10
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Ops.kt" to FIXTURE_SOURCE.trimIndent())

    private fun compileConsumer(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        classesDir: Path,
    ): ScalaCompileResult {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
    }

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val compiled = compileConsumer(tmp, name, source, out.classesDir)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(tmp.resolve(name), out.classesDir, kotlinStdlibJar),
            "kettle.consumer.ops.$name",
            "run",
        )
    }

    @Test
    fun `operator fun plus is callable as a plus b`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "PlusOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Vec

                object PlusOperator:
                  def run: String =
                    val v = new Vec(1, 2) + new Vec(10, 20)
                    v.show()
                """.trimIndent(),
            )
        assertEquals("11,22", result, "expected Vec(1,2) + Vec(10,20) = Vec(11,22); got: $result")
    }

    @Test
    fun `operator fun minus is callable as a minus b`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "MinusOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Vec

                object MinusOperator:
                  def run: String = (new Vec(10, 20) - new Vec(1, 2)).show()
                """.trimIndent(),
            )
        assertEquals("9,18", result, "expected Vec(10,20) - Vec(1,2) = Vec(9,18); got: $result")
    }

    @Test
    fun `operator fun times is callable as a times k`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "TimesOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Vec

                object TimesOperator:
                  def run: String = (new Vec(2, 3) * 4).show()
                """.trimIndent(),
            )
        assertEquals("8,12", result, "expected Vec(2,3) * 4 = Vec(8,12); got: $result")
    }

    @Test
    fun `operator fun unaryPlus is callable as plus a -- Scala's unary_plus convention`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "UnaryPlusOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Vec

                object UnaryPlusOperator:
                  def run: String = (+(new Vec(3, -4))).show()
                """.trimIndent(),
            )
        assertEquals("3,-4", result, "expected +Vec(3,-4) = Vec(3,-4); got: $result")
    }

    @Test
    fun `operator fun not is callable as bang a -- Scala's unary_bang convention`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "NotOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Flag

                object NotOperator:
                  def run: Boolean = !(new Flag(true))
                """.trimIndent(),
            )
        assertEquals(false, result, "expected !Flag(true) = false; got: $result")
    }

    @Test
    fun `operator fun set is callable as index assignment -- Scala's set-to-update convention`(
        @TempDir tmp: Path,
    ) {
        // set->update is a genuinely distinct alias path from get->apply -- index ASSIGNMENT, not read.
        val result =
            run(
                tmp,
                "SetOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Slots

                object SetOperator:
                  def run: Int =
                    val m = new Slots()
                    m(2) = 7
                    m(2)
                """.trimIndent(),
            )
        assertEquals(7, result, "expected m(2) = 7 then m(2) = 7 via set->update; got: $result")
    }

    @Test
    fun `operator fun get is callable as a of i -- Scala's apply indexing syntax`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "GetOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Grid

                object GetOperator:
                  def run: Int =
                    val g = new Grid(100)
                    g(3)
                """.trimIndent(),
            )
        assertEquals(130, result, "expected g(3) = 100 + 3*10 = 130; got: $result")
    }

    @Test
    fun `operator fun invoke is callable as a of x -- Scala's apply call syntax`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "InvokeOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Adder

                object InvokeOperator:
                  def run: Int =
                    val add10 = new Adder(10)
                    add10(5)
                """.trimIndent(),
            )
        assertEquals(15, result, "expected add10(5) = 10 + 5 = 15; got: $result")
    }

    @Test
    fun `operator fun unaryMinus is callable as minus a -- Scala's unary_- convention`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "UnaryMinusOperator",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Vec

                object UnaryMinusOperator:
                  def run: String =
                    val v0 = new Vec(3, -4)
                    val v = -v0
                    v.show()
                """.trimIndent(),
            )
        assertEquals("-3,4", result, "expected -Vec(3,-4) = Vec(-3,4); got: $result")
    }

    @Test
    fun `the same plain-named method still works unchanged -- regression, the alias is additive`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "PlainNamedStillWorks",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.Vec

                object PlainNamedStillWorks:
                  def run: String =
                    val v = new Vec(1, 2).plus(new Vec(10, 20))
                    v.show()
                """.trimIndent(),
            )
        assertEquals("11,22", result, "expected Vec(1,2).plus(Vec(10,20)) = Vec(11,22) unchanged; got: $result")
    }

    @Test
    fun `a plain non-operator method coincidentally named get gets NO apply alias -- negative control`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        // The indexing-syntax call must FAIL to compile: no `apply` alias exists for a non-operator `get`.
        val indexingCompiled =
            compileConsumer(
                tmp,
                "PlainGetterIndexing",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.PlainGetter

                object PlainGetterIndexing:
                  def run: Int =
                    val g = new PlainGetter(100)
                    g(3)
                """.trimIndent(),
                out.classesDir,
            )
        assertFalse(
            indexingCompiled.success,
            "g(3) must NOT compile for a non-operator get -- no apply alias should exist; compiler said:\n" +
                indexingCompiled.output,
        )

        // The plain-named call must still work.
        val plainCompiled =
            compileConsumer(
                tmp,
                "PlainGetterPlainCall",
                //language=Scala
                """
                package kettle.consumer.ops
                import kettle.sample.PlainGetter

                object PlainGetterPlainCall:
                  def run: Int =
                    val g = new PlainGetter(100)
                    g.get(3)
                """.trimIndent(),
                out.classesDir,
            )
        assertTrue(plainCompiled.success, "g.get(3) must still compile:\n" + plainCompiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(tmp.resolve("PlainGetterPlainCall"), out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ops.PlainGetterPlainCall",
                "run",
            )
        assertEquals(130, result, "expected g.get(3) = 100 + 3*10 = 130; got: $result")
    }
}
