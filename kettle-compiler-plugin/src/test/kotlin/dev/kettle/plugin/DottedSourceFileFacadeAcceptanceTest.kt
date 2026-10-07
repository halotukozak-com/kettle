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
 * Real kotlinc -> Kettle -> scalac -Werror -> JVM round trip proving the KMP `X.common.kt` file-naming
 * convention derives a legal `$package` facade module instead of being skipped.
 *
 * KMP source sets name a file `Handler.common.kt` so that the common and platform-specific declarations
 * for the same logical unit land in one JVM facade (kotlinc itself would otherwise mint two different
 * `XKt` classes). The extra dot in the file name used to produce an illegal JVM internal name for the
 * derived Scala module and silently dropped the whole unit from the derived jar.
 */
class DottedSourceFileFacadeAcceptanceTest {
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
        const val SOURCE = """
            package kettle.dottedfile

            typealias Handler = (Int) -> String

            fun twice(h: Handler, n: Int): String = h(n) + h(n)

            val GREETING: String = "hi"
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.fromFiles(
        tmp,
        listOf(
            Files.createDirectories(tmp.resolve("src")).resolve("Handlers.common.kt").also {
                Files.writeString(it, SOURCE.trimIndent())
            },
        ),
    )

    @Test
    fun `a dotted source file derives a legal facade module`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        println("DOTTED-PRODUCER-TASTY: " + out.files.filter { it.endsWith(".tasty") })
        assertTrue(
            out.files.contains("kettle/dottedfile/Handlers_common\$package.tasty"),
            "expected a legal Handlers_common\$package.tasty facade; got: ${out.files}",
        )
        assertFalse(
            out.files.any { it.contains("Handlers.common\$package") },
            "an illegal dotted facade name leaked into the output: ${out.files}",
        )
    }

    @Test
    fun `top-level members and the alias of a dotted file are usable from Scala`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("DottedProbe"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "DottedProbe.scala" to
                    """
                    package kettle.consumer.dottedfile
                    object DottedProbe:
                      def run: String =
                        val h: kettle.dottedfile.Handler = (n: Int) => "x" + n
                        kettle.dottedfile.twice(h, 2) + "|" + kettle.dottedfile.GREETING
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val value = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.dottedfile.DottedProbe",
            "run",
        )
        println("DOTTED-PRODUCER-E2E: $value")
        assertEquals("x2x2|hi", value)
    }
}
