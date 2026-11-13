package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.testkit.testing.shouldBeSingleReleaseJar
import halotukozak.kettle.testkit.testing.shouldBeUnsignedJar
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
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
        val raw = withClue(
            "kettle.arrowGlueFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.arrowGlueFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        System.getProperty("kettle.arrowGlueFixture.jar").shouldNotBeNull()
        arrowGlueFixtureJarPath.shouldExist()
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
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
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        names.shouldBeUnsignedJar()
        names.shouldBeSingleReleaseJar()
    }

    @Test
    fun `the glue class is present and no dev-kettle entry exists anywhere -- package is com-example-arrowglue`() {
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        names shouldContain "com/example/arrowglue/ArrowGlueKt.class"
        names.filter { it.startsWith("halotukozak/kettle") }.shouldBeEmpty()
    }
}
