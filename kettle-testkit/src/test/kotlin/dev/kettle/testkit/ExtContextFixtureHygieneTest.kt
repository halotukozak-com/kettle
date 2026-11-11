package dev.kettle.testkit

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the extension-function/context-parameter fixture jar (`kettle.extctx.*`) is a
 * genuinely un-Kettled, plain-kotlinc-built, unsigned, single-release jar that structurally carries every
 * construct these tests need. Ships in CI as a regression guard.
 */
class ExtContextFixtureHygieneTest {
    private val extContextFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.extContextFixture.jar") ?: error(
            "kettle.extContextFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        )
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.extContextFixture.jar"))
        extContextFixtureJarPath.shouldExist()
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.filter { "dev/kettle" in it }.shouldBeEmpty()
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            val classEntries = names.filter { it.endsWith(".class") }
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
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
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
    fun `the exact class-entry set is present -- Point, PointKt, WeighingKt, Logger, no companion`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.classFiles().names
            val expected = setOf(
                "kettle/extctx/Point.class",
                "kettle/extctx/PointKt.class",
                "kettle/extctx/WeighingKt.class",
                "kettle/extctx/Logger.class",
            )
            for (it in expected) {
                names shouldContain it
            }
            withClue("Point declares no companion object") {
                names shouldNotContain $$"kettle/extctx/Point$Companion.class"
            }
            // Assert the EXACT set -- no unexpected extra class, per this test's own name.
            names shouldBe expected
        }
    }
}
