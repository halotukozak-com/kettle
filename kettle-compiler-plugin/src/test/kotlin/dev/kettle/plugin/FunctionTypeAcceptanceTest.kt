package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * FIDELITY-07 (`.planning/REQUIREMENTS.md`): a Kotlin function taking (or returning) a Kotlin function type
 * (`(A) -> B`) is callable from Scala 3 with an ordinary Scala lambda literal.
 *
 * Root cause (measured 2026-08-28, javap against real `kotlin-stdlib:2.4.0`): at the point Kettle's compiler
 * plugin inspects a member's signature (Kotlin IR, before Kotlin's own backend runs), a function-typed
 * reference is named `kotlin.FunctionN` -- a SOURCE-level marker with no real `.class` file anywhere.
 * Kotlin's backend only produces a real class for it later, under a DIFFERENT name:
 * `kotlin.jvm.functions.FunctionN`. `kotlin.jvm.functions.FunctionN<P1, ..., R>` (javap-verified) extends the
 * empty marker `kotlin.Function<R>` and declares EXACTLY one abstract method, `invoke(P1, ...): R` -- a
 * genuine Single Abstract Method (SAM) type. Scala 3's own SAM conversion (no Kettle-side bridging code at
 * all) already turns a Scala lambda LITERAL passed where any one-abstract-method type is expected into a
 * real instance of that exact interface -- proven directly against `kotlin-stdlib`'s real
 * `kotlin.jvm.functions.Function1` before this fix ever touched Kettle's own code.
 *
 * The fix in `Scala3TypeMapping.kt`: stop refusing `kotlin.FunctionN`, and map it to the REAL
 * `kotlin.jvm.functions.FunctionN` class instead of leaving the fictional `kotlin.FunctionN` name in TASTY.
 * Type arguments are mapped through the ordinary recursive path (e.g. Kotlin `Int` -> Scala `Int`) with no
 * special-cased boxing -- javap-verified that Kotlin already always boxes primitives inside a `FunctionN`
 * type argument (`Function1<? super Integer, Integer>` for a plain `(Int) -> Int)`), and Scala's own generic
 * erasure boxes `Int` identically in a type-argument position, so the erased JVM shapes already line up with
 * no extra work.
 *
 * **What this does NOT attempt**: passing an EXISTING `scala.Function1` VALUE (as opposed to a fresh lambda
 * LITERAL) directly -- SAM conversion only applies to literals, so an existing `val f: Int => Int` needs a
 * one-line eta-wrap (`x => f(x)`) to pass here. Also out of scope: Kotlin `suspend` function types
 * (`kotlin.coroutines.SuspendFunctionN`, a genuinely different real class, unrelated to this fix and still
 * excluded from v1 per `PROJECT.md`).
 */
class FunctionTypeAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            fun applyTwice(x: Int, f: (Int) -> Int): Int = f(f(x))

            fun mapAll(xs: List<Int>, f: (Int) -> Int): List<Int> = xs.map(f)

            class Transformer {
                fun transform(x: Int, f: (Int) -> Int): Int = f(x)
            }

            fun makeAdder(n: Int): (Int) -> Int = { x -> x + n }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Functions.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled = // kotlinStdlibJar on the COMPILE classpath, not only the execution classpath below: the whole
            // point of FIDELITY-07's fix is that Kettle's TASTY now genuinely references the REAL
            // kotlin.jvm.functions.FunctionN class, so scalac needs it to resolve that reference at
            // compile time too -- omitting it here reproduces a real "I could not resolve reference
            // kotlin.jvm.functions.Function1" E007, a test-harness gap, not a Scala3TypeMapping bug.
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.functiontype.$name",
            "run",
        )
    }

    @Test
    fun `a top-level function taking a Kotlin function type is called with a real Scala lambda literal`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ApplyTwiceConsumer",
            //language=Scala
            """
            package kettle.consumer.functiontype
            import kettle.sample.applyTwice

            object ApplyTwiceConsumer:
              def run: Int = applyTwice(3, (x: Int) => x + 1)
            """.trimIndent(),
        )
        assertEquals(5, result, "expected applyTwice(3, x => x + 1) = (3+1)+1 = 5; got: $result")
    }

    @Test
    fun `a top-level function returning a List after mapping with a Kotlin function type works`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MapAllConsumer",
            //language=Scala
            """
            package kettle.consumer.functiontype
            import kettle.sample.mapAll
            import scala.jdk.CollectionConverters.*

            object MapAllConsumer:
              def run: String =
                val doubled = mapAll(java.util.List.of(1, 2, 3), (x: Int) => x * 2)
                doubled.asScala.mkString(",")
            """.trimIndent(),
        )
        assertEquals("2,4,6", result, "expected mapAll([1,2,3], x => x*2) = [2,4,6]; got: $result")
    }

    @Test
    fun `an instance method taking a Kotlin function type is called with a real Scala lambda literal`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "TransformerConsumer",
            //language=Scala
            """
            package kettle.consumer.functiontype
            import kettle.sample.Transformer

            object TransformerConsumer:
              def run: Int = new Transformer().transform(10, (x: Int) => x * 3)
            """.trimIndent(),
        )
        assertEquals(30, result, "expected new Transformer().transform(10, x => x*3) = 30; got: $result")
    }

    @Test
    fun `a function returning a Kotlin function type is called from Scala via invoke`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MakeAdderConsumer",
            //language=Scala
            """
            package kettle.consumer.functiontype
            import kettle.sample.makeAdder

            object MakeAdderConsumer:
              def run: Int =
                val adder = makeAdder(10)
                adder.invoke(5)
            """.trimIndent(),
        )
        assertEquals(15, result, "expected makeAdder(10).invoke(5) = 15; got: $result")
    }
}
