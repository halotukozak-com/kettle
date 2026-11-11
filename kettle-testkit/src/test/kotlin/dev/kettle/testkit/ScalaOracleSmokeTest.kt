package dev.kettle.testkit

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.paths.shouldExist
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ScalaOracleSmokeTest {
    @Test
    fun `oracle jars match the requested scala 3 version`() {
        val version = ScalaOracle.scalaVersion
        assertEquals("3.9.0", version, "unexpected -PscalaTestVersion: $version")
        assertEquals("scala3-compiler_3-$version.jar", ScalaOracle.scala3CompilerJar.fileName.toString())
        assertEquals("scala3-library_3-$version.jar", ScalaOracle.scala3LibraryJar.fileName.toString())
    }

    @Test
    fun `compiles the placeholder fixture and writes tasty beside class output`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        val result = ScalaOracle.compile(ScalaFixtures.placeholderSources(), outDir)

        withClue("fixture compilation failed:\n" + result.output) {
            result.success.shouldBeTrue()
        }
        assertEquals(0, result.errorCount)
        withClue("missing .tasty output") {
            outDir.resolve(ScalaFixtures.PLACEHOLDER_TASTY_PATH).shouldExist()
        }
        withClue("missing .class output") {
            outDir.resolve(ScalaFixtures.PLACEHOLDER_CLASS_PATH).shouldExist()
        }
    }

    @Test
    fun `reports errors for source that does not typecheck`(
        @TempDir tmp: Path,
    ) {
        val broken = """
            package kettle.fixture.broken

            object Broken {
              val x: Int = "not an int"
            }
        """.trimIndent()

        val result = ScalaOracle.compile(mapOf("Broken.scala" to broken), tmp.resolve("out"))

        withClue("oracle must reject a type error, output:\n" + result.output) {
            result.success.shouldBeFalse()
        }
        result.errorCount shouldBeGreaterThanOrEqual 1
    }
}
