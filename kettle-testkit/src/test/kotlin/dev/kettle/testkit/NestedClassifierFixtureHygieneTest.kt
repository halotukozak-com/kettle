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
 * Grep-hard proof that the nested-classifier fixture jar (`kettle.nested.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built, unsigned jar carrying the three nested-classifier shapes (nested sealed subclasses,
 * a nested class as a declared supertype, a typealias to a nested type) that
 * `ClassifierRefNormalizationTest` / `NestedClassifierDifferentialTest` depend on. Ships in CI as a
 * regression guard.
 */
class NestedClassifierFixtureHygieneTest {
    private val nestedClassifierFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.nestedClassifierFixture.jar")
            ?: error(
                "kettle.nestedClassifierFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
            )
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.nestedClassifierFixture.jar"))
        assertTrue(
            Files.exists(nestedClassifierFixtureJarPath),
            "nested-classifier fixture jar does not exist: $nestedClassifierFixtureJarPath",
        )
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .names
                .toSet()
                .toList()
            assertTrue(names.none { "dev/kettle" in it }, "found a dev/kettle entry: $names")
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val classEntries = zip.classFiles().names
            assertTrue(classEntries.isNotEmpty(), "no .class entries found in the jar")
            classEntries.forEach { entryName ->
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
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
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
    fun `the nested-classifier class entries -- Node, Node's own Impl, Tree, and both sealed leaves -- are present`() {
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            val expected = listOf(
                "kettle/nested/Node.class",
                $$"kettle/nested/Node$Impl.class",
                "kettle/nested/Wrapper.class",
                "kettle/nested/Tree.class",
                $$"kettle/nested/Tree$Leaf.class",
                $$"kettle/nested/Tree$Branch.class",
            )
            expected.forEach { assertTrue(it in names, "missing $it: $names") }
        }
    }
}
