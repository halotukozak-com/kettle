package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * **What this proves:** the 08-04 unsupported-feature registry's "skip with warning, never abort the
 * module" contract, from REAL Kotlin source through the real Kettle compiler plugin: a module containing
 * one supported and one deliberately-out-of-v1-scope declaration compiles fully, emits usable TASTY for the
 * supported declaration, and produces a located, categorised warning for the other — proven on this small
 * fixture BEFORE Arrow's real source is ever pointed at the registry (08-10).
 *
 * **What this does NOT prove:** nothing about Arrow itself, and nothing about the registry's OTHER
 * categories (`CONTEXT_RECEIVER_OR_RAISE`, `NESTED_CLASS`, ...) — [UnsupportedFeatureRegistryTest] already
 * covers those at the mapper-unit level; this test's whole point is the real-pipeline, real-scalac,
 * real-execution rung for exactly one representative category.
 */
class UnsupportedFeatureSkipAcceptanceTest {
    companion object {
        private const val CONSUMER_FQN = "kettle.consumer.registry.RegistryConsumer"

        /**
         * `identity`'s own type parameter makes it `METHOD_TYPE_PARAMETER` — refused today. If a future
         * plan (08-06) lifts that gate, this fixture must be changed to a construct that is still genuinely
         * out of v1 scope (a `suspend fun`, or a delegated property) and the expected category below
         * updated to match; do not simply delete the negative case.
         */
        private fun mixedFixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(
                tmp,
                "Mixed.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    class Supported {
                        fun twice(x: Int): Int = x * 2
                    }

                    class Unsupported {
                        fun <T> identity(value: T): T = value
                    }
                    """.trimIndent(),
            )

        //language=Scala
        private val CONSUMER_SOURCE =
            """
            package kettle.consumer.registry
            import kettle.sample.Supported

            object RegistryConsumer:
              def run: String = new Supported().twice(21).toString
            """.trimIndent()

        /** Same idiom as `MethodBodyAcceptanceTest`: a real consumer needs `kotlin-stdlib` transitively. */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    @Test
    fun `the module compiles and the supported declaration still emits tasty`(
        @TempDir tmp: Path,
    ) {
        val out = mixedFixture(tmp)
        assertTrue(out.attribution.total > 0, "the Kotlin build must not have aborted — no TASTY was written at all")
        assertTrue(out.files.contains("kettle/sample/Supported.tasty"), "files were: " + out.files)
    }

    @Test
    fun `the unsupported declaration produces a located, categorised warning`(
        @TempDir tmp: Path,
    ) {
        val out = mixedFixture(tmp)
        assertEquals(1, out.kettleWarnings.size, "warnings were: " + out.kettleWarnings)
        val warning = out.kettleWarnings.single()
        assertTrue(warning.contains("kettle.sample.Unsupported.identity"), "warning was: $warning")
        assertTrue(warning.contains("[at Mixed.kt:"), "warning was: $warning")
        assertTrue(warning.contains("method-level type parameter"), "warning was: $warning")
    }

    @Test
    fun `a real scala 3 consumer can still use the supported declaration`(
        @TempDir tmp: Path,
    ) {
        val out = mixedFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf("RegistryConsumer.scala" to CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                CONSUMER_FQN,
                "run",
            ) as String
        assertEquals("42", result, "expected the supported declaration to still execute correctly; got: $result")
    }
}
