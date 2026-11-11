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
        nestedClassifierFixtureJarPath.shouldExist()
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .names
                .toSet()
                .toList()
            names.filter { "dev/kettle" in it }.shouldBeEmpty()
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val classEntries = zip.classFiles().names
            withClue("no .class entries found in the jar") {
                classEntries.shouldNotBeEmpty()
            }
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
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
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
            expected.forEach { names shouldContain it }
        }
    }
}
