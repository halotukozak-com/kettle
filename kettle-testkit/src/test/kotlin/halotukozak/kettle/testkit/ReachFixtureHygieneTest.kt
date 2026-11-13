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
 * Grep-hard proof that the fidelity-reach fixture jar (`kettle.reach.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built, unsigned, single-release jar carrying no `halotukozak.kettle` and no `TASTY` bytes. Ships
 * in CI as a regression guard, like `NestedClassifierFixtureHygieneTest` / `SkewFixtureHygieneTest`.
 */
class ReachFixtureHygieneTest {
    private val reachFixtureJarPath: Path by lazy {
        val raw = withClue("kettle.reachFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.reachFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        System.getProperty("kettle.reachFixture.jar").shouldNotBeNull()
        reachFixtureJarPath.shouldExist()
        val names = ZipFile(reachFixtureJarPath.toFile()).names
        names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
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
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.shouldBeUnsignedJar()
            names.shouldBeSingleReleaseJar()
        }
    }

    @Test
    fun `the reach construct class entries are present`() {
        ZipFile(reachFixtureJarPath.toFile()).use { zip ->
            val names = zip.names

            names shouldContainAll listOf(
                "kettle/reach/NullableHolder.class",
                "kettle/reach/Tree.class",
                $$"kettle/reach/Tree$Leaf.class",
                "kettle/reach/Repo.class",
                "kettle/reach/CachingRepo.class",
            )
        }
    }
}
