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
        arrowGlueFixtureJarPath.shouldExist()
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        names.filter { "dev/kettle" in it }.shouldBeEmpty()
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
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
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
        withClue("jar must be unsigned") {
            signatureEntries.shouldBeEmpty()
        }
        val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
        withClue("jar must be single-release") {
            mrjarEntries.shouldBeEmpty()
        }
    }

    @Test
    fun `the glue class is present and no dev-kettle entry exists anywhere -- package is com-example-arrowglue`() {
        val names = ZipFile(arrowGlueFixtureJarPath.toFile()).names
        names shouldContain "com/example/arrowglue/ArrowGlueKt.class"
        names.filter { it.startsWith("dev/kettle") }.shouldBeEmpty()
    }
}
