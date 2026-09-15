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
 * Grep-hard proof that the extension-function/context-parameter fixture jar (`kettle.extctx.*`) is a
 * genuinely un-Kettled, plain-kotlinc-built, unsigned, single-release jar that structurally carries every
 * construct these tests need. Ships in CI as a regression guard.
 */
class ExtContextFixtureHygieneTest {
    private val extContextFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.extContextFixture.jar")
            ?: error(
                "kettle.extContextFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
            )
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.extContextFixture.jar"))
        assertTrue(
            Files.exists(extContextFixtureJarPath),
            "ext-context fixture jar does not exist: $extContextFixtureJarPath",
        )
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
            assertTrue(names.none { it.contains("dev/kettle") }, "found a dev/kettle entry: $names")
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
            val classEntries = names.filter { it.endsWith(".class") }
            assertTrue(classEntries.isNotEmpty(), "no .class entries found in the jar: $names")
            classEntries.forEach { entryName ->
                val entry = zip.getEntry(entryName) ?: error("$entryName not found in jar")
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val text = String(bytes, StandardCharsets.ISO_8859_1)
                assertFalse(text.contains("TASTY"), "$entryName unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse(text.contains("dev/kettle"), "$entryName unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
            val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
            assertTrue(signatureEntries.isEmpty(), "found signing entries, jar must be unsigned: $signatureEntries")
            val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
            assertTrue(
                mrjarEntries.isEmpty(),
                "found META-INF/versions/ entries, jar must be single-release: $mrjarEntries",
            )
        }
    }

    @Test
    fun `the exact class-entry set is present -- Point, PointKt, WeighingKt, Logger, no companion`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .filter { it.endsWith(".class") }
                .toSet()
            val expected = setOf(
                "kettle/extctx/Point.class",
                "kettle/extctx/PointKt.class",
                "kettle/extctx/WeighingKt.class",
                "kettle/extctx/Logger.class",
            )
            expected.forEach { assertTrue(it in names, "missing $it: $names") }
            assertFalse(
                "kettle/extctx/Point\$Companion.class" in names,
                "did not expect a Point\$Companion.class entry (Point declares no companion object): $names",
            )
            // Assert the EXACT set -- no unexpected extra class, per this test's own name.
            assertTrue(
                names == expected,
                "expected the class-entry set to be exactly $expected, got $names",
            )
        }
    }
}
