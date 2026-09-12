package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ScalaOracleSmokeTest {
    @Test
    fun `oracle jars match the requested scala 3 version`() {
        val version = ScalaOracle.scalaVersion
        assertTrue(version == "3.3.8" || version == "3.9.0", "unexpected -PscalaTestVersion: $version")
        assertEquals("scala3-compiler_3-$version.jar", ScalaOracle.scala3CompilerJar.fileName.toString())
        assertEquals("scala3-library_3-$version.jar", ScalaOracle.scala3LibraryJar.fileName.toString())
    }

    @Test
    fun `compiles the placeholder fixture and writes tasty beside class output`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        val result = ScalaOracle.compile(ScalaFixtures.placeholderSources(), outDir)

        assertTrue(result.success, "fixture compilation failed:\n" + result.output)
        assertEquals(0, result.errorCount)
        assertTrue(Files.exists(outDir.resolve(ScalaFixtures.PLACEHOLDER_TASTY_PATH)), "missing .tasty output")
        assertTrue(Files.exists(outDir.resolve(ScalaFixtures.PLACEHOLDER_CLASS_PATH)), "missing .class output")
    }

    @Test
    fun `reports errors for source that does not typecheck`(
        @TempDir tmp: Path,
    ) {
        val broken =
            """
            package kettle.fixture.broken

            object Broken {
              val x: Int = "not an int"
            }
            """.trimIndent()

        val result = ScalaOracle.compile(mapOf("Broken.scala" to broken), tmp.resolve("out"))

        assertFalse(result.success, "oracle must reject a type error, output:\n" + result.output)
        assertTrue(result.errorCount >= 1, "expected at least one error, got " + result.errorCount)
    }
}
