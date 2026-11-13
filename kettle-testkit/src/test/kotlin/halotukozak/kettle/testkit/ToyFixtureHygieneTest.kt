package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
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
        val raw = withClue("kettle.toyFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.toyFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    @Test
    fun `the toy fixture jar exists and contains the plain Kotlin classes`() {
        System.getProperty("kettle.toyFixture.jar").shouldNotBeNull()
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
            names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()

            val pointBytes = withClue("Point.class not found in jar") {
                zip.getBytes("kettle/sample/Point.class").shouldNotBeNull()
            }
            val text = pointBytes.toString(StandardCharsets.ISO_8859_1)
            text shouldBeFreeOfKettleMarkers "kettle/sample/Point.class"
        }
    }

    @Test
    fun `the toy fixture source set declares no dev-kettle dependency`() {
        var dir = Path.of(System.getProperty("user.dir")).toAbsolutePath()
        while (!Files.exists(dir.resolve("settings.gradle.kts"))) {
            dir = withClue(
                "could not locate settings.gradle.kts by walking up from ${System.getProperty("user.dir")}",
            ) {
                dir.parent.shouldNotBeNull()
            }
        }
        val buildFile = dir.resolve("kettle-testkit").resolve("build.gradle.kts")
        buildFile.shouldExist()
        val toyFixtureDevKettleLines = Files.readAllLines(buildFile).filter { line ->
            Regex("""toyFixture.*com\.halotukozak""").containsMatchIn(line)
        }
        toyFixtureDevKettleLines.shouldBeEmpty()
    }
}
