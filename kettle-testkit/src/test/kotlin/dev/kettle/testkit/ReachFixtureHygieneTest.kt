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
 * Grep-hard proof that the fidelity-reach fixture jar (`kettle.reach.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built, unsigned, single-release jar carrying no `dev.kettle` and no `TASTY` bytes. Ships
 * in CI as a regression guard, like `NestedClassifierFixtureHygieneTest` / `SkewFixtureHygieneTest`.
 */
class ReachFixtureHygieneTest {
    private val reachFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.reachFixture.jar")
            ?: error("kettle.reachFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test")
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.reachFixture.jar"))
        assertTrue(Files.exists(reachFixtureJarPath), "reach fixture jar does not exist: $reachFixtureJarPath")
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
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
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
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
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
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
    fun `the reach construct class entries are present`() {
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toSet()
            val expected = listOf(
                "kettle/reach/NullableHolder.class",
                "kettle/reach/Tree.class",
                "kettle/reach/Tree\$Leaf.class",
                "kettle/reach/Repo.class",
                "kettle/reach/CachingRepo.class",
            )
            expected.forEach { assertTrue(it in names, "missing $it: $names") }
        }
    }
}
