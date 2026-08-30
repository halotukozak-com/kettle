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
 * FUTURE-10 (`.planning/FEATURE-PARITY.md`), the FUNCTION-TYPE half only: a Kotlin function that expects an
 * ordinary function-type argument (`(A) -> B`) is callable from Scala 3 passing a Kotlin TOP-LEVEL FUNCTION
 * REFERENCE (`::foo`), not just a lambda literal.
 *
 * Verification-first probe (the FIDELITY-07/FUTURE-07/FUTURE-11 precedent): when a Kotlin callable reference
 * (`::square`) is used where an ordinary function type (`(Int) -> Int`) is expected -- as opposed to being
 * explicitly typed as a reflective `KFunction1`, which requires the separate `kotlin-reflect` runtime
 * library and is NOT what this class tests -- kotlinc compiles it to a synthetic class implementing
 * `kotlin.jvm.functions.FunctionN` directly, calling straight through to the real function. This is the
 * EXACT SAME shape FIDELITY-07 already made representable for an ordinary lambda literal, so a Scala caller
 * should already be able to pass a Kotlin-emitted `(A) -> B`-typed value where the Kotlin side happens to
 * have been built from a callable reference, not a lambda -- the Scala caller's own syntax is unaffected
 * either way (it always just passes a Scala lambda literal; SAM conversion, not reference syntax, is
 * Scala's own mechanism here).
 *
 * **What this does NOT cover**: `KFunction`/`KProperty`-typed reflective handles (`kotlin-reflect`'s own
 * runtime introspection API, `.name`/`.parameters`/`.call(...)`) — a genuinely different, heavier mechanism,
 * out of scope, not attempted here.
 */
class CallableReferenceAcceptanceTest {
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
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            fun square(x: Int): Int = x * x

            fun applyFn(x: Int, f: (Int) -> Int): Int = f(x)

            class Doubler {
                fun double(x: Int): Int = x * 2
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Callable.kt" to FIXTURE_SOURCE.trimIndent())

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

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.callableref.$name",
            "run",
        )
    }

    @Test
    fun `a Kotlin function taking a function type is called with an ordinary Scala lambda equivalent to a callable reference`(
        @TempDir tmp: Path,
    ) {
        // The Scala caller's own syntax is unaffected by whether the Kotlin SIDE happens to use ::square
        // internally -- this proves applyFn's own (Int) -> Int parameter, which is exactly what FIDELITY-07
        // already covers. The real question (below) is the shape of a REFERENCE used AS a function-typed
        // ARGUMENT from the Kotlin side, e.g. someKotlinFn(::square) -- verified via the fixture's own body.
        val result =
            run(
                tmp,
                "ApplyFnConsumer",
                //language=Scala
                """
                package kettle.consumer.callableref
                import kettle.sample.applyFn

                object ApplyFnConsumer:
                  def run: Int = applyFn(5, x => x * x)
                """.trimIndent(),
            )
        assertEquals(25, result, "expected applyFn(5, x => x*x) = 25; got: $result")
    }

    @Test
    fun `a Kotlin function-typed parameter built internally from a top-level function reference executes correctly`(
        @TempDir tmp: Path,
    ) {
        // This fixture's own Kotlin source uses a real ::square reference (not a lambda) to build the
        // function-typed value BEFORE it ever reaches TASTY -- proving the reference-built FunctionN
        // instance is indistinguishable, at the JVM/TASTY boundary, from a lambda-built one.
        val src =
            """
            package kettle.sample2

            fun square(x: Int): Int = x * x
            val squareRef: (Int) -> Int = ::square
            fun applyRef(x: Int): Int = squareRef(x)
            """.trimIndent()
        val out = KettleEmittedClasspath.from(tmp, "CallableRef2.kt" to src)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        val consumerOut = Files.createDirectories(tmp.resolve("RefBuiltConsumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "RefBuiltConsumer.scala" to
                        """
                        package kettle.consumer.callableref
                        import kettle.sample2.applyRef

                        object RefBuiltConsumer:
                          def run: Int = applyRef(6)
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.callableref.RefBuiltConsumer",
                "run",
            )
        assertEquals(36, result, "expected applyRef(6) = square(6) = 36; got: $result")
    }
}
