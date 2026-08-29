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
 * FUTURE-01 (`.planning/FEATURE-PARITY.md`): a Kotlin `inline fun <reified T>` is refused with a located,
 * categorised warning and excluded from Kettle-emitted TASTY entirely — NOT silently mapped as an ordinary
 * generic method.
 *
 * **Found, not assumed** (2026-08-29, root-causing `examples/feature-showcase`'s original "no direct TASTY
 * analog" framing): `UnsupportedConstruct.REIFIED_TYPE_PARAMETER` existed in the model but was NEVER
 * actually checked anywhere — `className<T>(): String = T::class.java.simpleName` compiled straight through
 * as an ordinary generic method, typechecked fine from a real Scala 3 consumer (`className[String]()`), and
 * THREW at runtime (`InvocationTargetException`) the moment it was actually called — a real, previously-
 * undocumented correctness defect (silently broken, not merely unimplemented). Root cause: reification is
 * achieved ENTIRELY by kotlinc inlining the function's SOURCE at every real call site, substituting the
 * concrete type argument directly; the function's own separately-compiled fallback method (kept for Java
 * interop/reflection) carries no parameter conveying that type info at all, so invoking it directly --
 * unavoidable for a Scala caller, which cannot inline Kotlin source -- has no correct behavior to fall back
 * to. `KTypeParam.isReified` (newly threaded through from `IrTypeParameter.isReified`) lets
 * `KotlinToScala3Mapper.mapFunction` refuse the WHOLE function up front, matching the already-established
 * "skip-with-warning" pattern (`UnsupportedFeatureSkipAcceptanceTest`) instead of exposing a runtime trap.
 */
class ReifiedTypeParameterAcceptanceTest {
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

            inline fun <reified T> isInstanceOfT(x: Any?): Boolean = x is T

            inline fun <reified T> classNameOfT(): String = T::class.java.simpleName

            fun greet(name: String): String = "hello " + name
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Reified.kt" to FIXTURE_SOURCE.trimIndent())

    @Test
    fun `every reified function is refused with a located, categorised warning naming FUTURE-01`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertTrue(
            out.kettleWarnings.any { it.contains("isInstanceOfT") && it.contains("FUTURE-01") },
            "expected a FUTURE-01 warning naming isInstanceOfT; got:\n$warningsText",
        )
        assertTrue(
            out.kettleWarnings.any { it.contains("classNameOfT") && it.contains("FUTURE-01") },
            "expected a FUTURE-01 warning naming classNameOfT; got:\n$warningsText",
        )
        // The ORDINARY declaration alongside them must NOT be refused -- one unrepresentable declaration
        // doesn't sacrifice the rest of the module.
        assertFalse(
            out.kettleWarnings.any { it.contains("greet") },
            "the ordinary, unrelated `greet` function should not be refused; got:\n$warningsText",
        )
    }

    @Test
    fun `a reified function is genuinely ABSENT from Kettle-emitted TASTY, not merely warned about`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer.scala" to
                        """
                        package kettle.consumer.reified
                        import kettle.sample.classNameOfT

                        object Consumer:
                          def run: String = classNameOfT[String]()
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertFalse(
            compiled.success,
            "expected classNameOfT to be genuinely unresolvable from Scala (not silently present and " +
                "broken at runtime):\n" + compiled.output,
        )
    }

    @Test
    fun `an ordinary function in the SAME module as a refused reified one still works end to end`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer2"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer2.scala" to
                        """
                        package kettle.consumer.reified
                        import kettle.sample.greet

                        object Consumer2:
                          def run: String = greet("world")
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "greet should compile fine despite its reified siblings:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.reified.Consumer2",
                "run",
            )
        assertEquals("hello world", result)
    }
}
