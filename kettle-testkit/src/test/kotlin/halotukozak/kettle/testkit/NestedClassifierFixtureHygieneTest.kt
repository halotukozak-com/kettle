package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.testkit.testing.shouldBeSingleReleaseJar
import halotukozak.kettle.testkit.testing.shouldBeUnsignedJar
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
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
        val raw = withClue(
            "kettle.nestedClassifierFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.nestedClassifierFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        System.getProperty("kettle.nestedClassifierFixture.jar").shouldNotBeNull()
        nestedClassifierFixtureJarPath.shouldExist()
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .names
                .toSet()
                .toList()
            names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val classEntries = zip.classFiles().names
            classEntries.shouldNotBeEmpty()
            for (entryName in classEntries) {
                val bytes = zip.getBytes(entryName).shouldNotBeNull()
                val text = bytes.toString(StandardCharsets.ISO_8859_1)
                text shouldBeFreeOfKettleMarkers entryName
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        ZipFile(nestedClassifierFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.shouldBeUnsignedJar()
            names.shouldBeSingleReleaseJar()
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
            names shouldContainAll expected
        }
    }
}
