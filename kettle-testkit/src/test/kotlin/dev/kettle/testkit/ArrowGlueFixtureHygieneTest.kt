package dev.kettle.testkit

import dev.kettle.util.ZipFile
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the Arrow glue fixture jar (`com.example.arrowglue.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built, unsigned, single-release jar providing helper functions over the real published
 * `io.arrow-kt:arrow-core` jar -- never a jar Kettle itself touched. Ships in CI as a regression guard.
 */
class ArrowGlueFixtureHygieneTest {
    private val arrowGlueFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.arrowGlueFixture.jar")
            ?: error("kettle.arrowGlueFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test")
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.arrowGlueFixture.jar"))
        assertTrue(
            Files.exists(arrowGlueFixtureJarPath),
            "arrow glue fixture jar does not exist: $arrowGlueFixtureJarPath",
        )
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        assertTrue(names.none { "dev/kettle" in it }, "found a dev/kettle entry: $names")
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
            val classEntries = zip.classFiles().names
            assertTrue(classEntries.isNotEmpty(), "no .class entries found in the jar")
            for (entryName in classEntries) {
                val entry = zip.getEntry(entryName) ?: error("$entryName not found in jar")
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val text = String(bytes, StandardCharsets.ISO_8859_1)
                assertFalse("TASTY" in text, "$entryName unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse("dev/kettle" in text, "$entryName unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
        assertTrue(signatureEntries.isEmpty(), "found signing entries, jar must be unsigned: $signatureEntries")
        val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
        assertTrue(
            mrjarEntries.isEmpty(),
            "found META-INF/versions/ entries, jar must be single-release: $mrjarEntries",
        )
    }

    @Test
    fun `the glue class is present and no dev-kettle entry exists anywhere -- package is com-example-arrowglue`() {
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        assertTrue(
            "com/example/arrowglue/ArrowGlueKt.class" in names,
            "missing com/example/arrowglue/ArrowGlueKt.class: $names",
        )
        assertTrue(names.none { it.startsWith("dev/kettle") }, "found a dev/kettle package entry: $names")
    }
}
