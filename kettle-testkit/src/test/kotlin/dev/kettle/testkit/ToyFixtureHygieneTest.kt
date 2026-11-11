package dev.kettle.testkit

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Mechanical proof that the toy fixture jar (`kettle.sample.*`) is a genuinely un-Kettled, plain-kotlinc-
 * built jar -- the baseline every derived-jar proof is measured against.
 */
class ToyFixtureHygieneTest {
    private val toyFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.toyFixture.jar")
            ?: error("kettle.toyFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test")
        Path.of(raw)
    }

    @Test
    fun `the toy fixture jar exists and contains the plain Kotlin classes`() {
        assertNotNull(System.getProperty("kettle.toyFixture.jar"))
        toyFixtureJarPath.shouldExist()
        ZipFile(toyFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names shouldContain "kettle/sample/Point.class"
            names shouldContain "kettle/sample/Box.class"
        }
    }

    @Test
    fun `no class in the toy fixture jar was produced by Kettle`() {
        ZipFile(toyFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.filter { "dev/kettle" in it }.shouldBeEmpty()

            val pointBytes = zip.getBytes("kettle/sample/Point.class") ?: error("Point.class not found in jar")
            val text = pointBytes.toString(StandardCharsets.ISO_8859_1)
            withClue("Point.class unexpectedly contains the ASCII bytes 'TASTY'") {
                text shouldNotContain "TASTY"
            }
            withClue("Point.class unexpectedly contains 'dev/kettle'") {
                text shouldNotContain "dev/kettle"
            }
        }
    }

    @Test
    fun `the toy fixture source set declares no dev-kettle dependency`() {
        var dir = Path.of(System.getProperty("user.dir")).toAbsolutePath()
        while (!Files.exists(dir.resolve("settings.gradle.kts"))) {
            dir = dir.parent ?: error(
                "could not locate settings.gradle.kts by walking up from ${System.getProperty("user.dir")}",
            )
        }
        val buildFile = dir.resolve("kettle-testkit").resolve("build.gradle.kts")
        buildFile.shouldExist()
        val toyFixtureDevKettleLines = Files.readAllLines(buildFile).filter { line ->
            Regex("""toyFixture.*dev\.kettle""").containsMatchIn(line)
        }
        toyFixtureDevKettleLines.shouldBeEmpty()
    }
}
