package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldNotCompile
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.paths.shouldExist
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ScalaOracleSmokeTest {
    @Test
    fun `oracle jars match the requested scala 3 version`() {
        val version = ScalaOracle.scalaVersion
        ScalaVersions.parse(version).major shouldEqual 3
        ScalaOracle.scala3CompilerJar.fileName.toString() shouldEqual "scala3-compiler_3-$version.jar"
        ScalaOracle.scala3LibraryJar.fileName.toString() shouldEqual "scala3-library_3-$version.jar"
    }

    @Test
    fun `compiles the placeholder fixture and writes tasty beside class output`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("out")
        val result = ScalaOracle.compile(ScalaFixtures.placeholderSources(), outDir)

        result.shouldCompile()
        result.errorCount shouldEqual 0
        outDir.resolve(ScalaFixtures.PLACEHOLDER_TASTY_PATH).shouldExist()
        outDir.resolve(ScalaFixtures.PLACEHOLDER_CLASS_PATH).shouldExist()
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

        result.shouldNotCompile()
        result.errorCount shouldBeGreaterThanOrEqual 1
    }
}
