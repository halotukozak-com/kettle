package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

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
        assertTrue(Files.exists(toyFixtureJarPath), "toy fixture jar does not exist: $toyFixtureJarPath")
        ZipFile(toyFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toSet()
            assertTrue("kettle/sample/Point.class" in names, "missing kettle/sample/Point.class: $names")
            assertTrue("kettle/sample/Box.class" in names, "missing kettle/sample/Box.class: $names")
        }
    }

    @Test
    fun `no class in the toy fixture jar was produced by Kettle`() {
        ZipFile(toyFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
            assertTrue(names.none { it.contains("dev/kettle") }, "found a dev/kettle entry: $names")

            val pointEntry = zip.getEntry("kettle/sample/Point.class") ?: error("Point.class not found in jar")
            val pointBytes = zip.getInputStream(pointEntry).use { it.readBytes() }
            val text = String(pointBytes, StandardCharsets.ISO_8859_1)
            assertFalse(text.contains("TASTY"), "Point.class unexpectedly contains the ASCII bytes 'TASTY'")
            assertFalse(text.contains("dev/kettle"), "Point.class unexpectedly contains 'dev/kettle'")
        }
    }

    @Test
    fun `the toy fixture source set declares no dev-kettle dependency`() {
        var dir = Path.of(System.getProperty("user.dir")).toAbsolutePath()
        while (!Files.exists(dir.resolve("settings.gradle.kts"))) {
            dir = dir.parent
                ?: error(
                    "could not locate settings.gradle.kts by walking up from ${System.getProperty("user.dir")}",
                )
        }
        val buildFile = dir.resolve("kettle-testkit").resolve("build.gradle.kts")
        assertTrue(Files.exists(buildFile), "build file not found: $buildFile")
        val toyFixtureDevKettleLines = Files.readAllLines(buildFile).filter { line ->
            Regex("""toyFixture.*dev\.kettle""").containsMatchIn(line)
        }
        assertTrue(
            toyFixtureDevKettleLines.isEmpty(),
            "found a toyFixture line referencing dev.kettle: $toyFixtureDevKettleLines",
        )
    }
}
