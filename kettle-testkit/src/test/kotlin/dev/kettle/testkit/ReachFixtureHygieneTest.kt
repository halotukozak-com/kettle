package dev.kettle.testkit

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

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
        reachFixtureJarPath.shouldExist()
        val names = ZipFile(reachFixtureJarPath.toFile()).names
        names.filter { "dev/kettle" in it }.shouldBeEmpty()
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            val classEntries = zip.classFiles().names
            classEntries.shouldNotBeEmpty()
            for (entryName in classEntries) {
                val bytes = zip.getBytes(entryName)!!
                val text = bytes.toString(StandardCharsets.ISO_8859_1)
                withClue(entryName) {
                    text shouldNotContain "TASTY"
                    text shouldNotContain "dev/kettle"
                }
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
            withClue("jar must be unsigned") {
                signatureEntries.shouldBeEmpty()
            }
            val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
            withClue("jar must be single-release") {
                mrjarEntries.shouldBeEmpty()
            }
        }
    }

    @Test
    fun `the reach construct class entries are present`() {
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip.names

            for (name in [
                "kettle/reach/NullableHolder.class",
                "kettle/reach/Tree.class",
                $$"kettle/reach/Tree$Leaf.class",
                "kettle/reach/Repo.class",
                "kettle/reach/CachingRepo.class",
            ]) {
                names shouldContain name
            }
        }
    }
}
