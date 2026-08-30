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
                operator fun unaryMinus(): Vec = Vec(-x, -y)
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
