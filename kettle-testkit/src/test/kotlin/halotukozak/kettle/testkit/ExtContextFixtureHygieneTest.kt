package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.testkit.testing.shouldBeSingleReleaseJar
import halotukozak.kettle.testkit.testing.shouldBeUnsignedJar
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldNotContain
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
        val raw = withClue(
            "kettle.extContextFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.extContextFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        System.getProperty("kettle.extContextFixture.jar").shouldNotBeNull()
        extContextFixtureJarPath.shouldExist()
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            val classEntries = names.filter { it.endsWith(".class") }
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
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.shouldBeUnsignedJar()
            names.shouldBeSingleReleaseJar()
        }
    }

    @Test
    fun `the exact class-entry set is present -- Point, PointKt, WeighingKt, Logger, CapturedTypes, no companion`() {
        ZipFile(extContextFixtureJarPath.toFile()).use { zip ->
            val names = zip.classFiles().names
            val expected = setOf(
                "kettle/extctx/Point.class",
                "kettle/extctx/PointKt.class",
                "kettle/extctx/WeighingKt.class",
                "kettle/extctx/Logger.class",
                "kettle/extctx/TypeToken.class",
                "kettle/extctx/Describer.class",
                $$"kettle/extctx/Describer$describeMember$1.class",
                "kettle/extctx/CapturedTypesKt.class",
                $$"kettle/extctx/CapturedTypesKt$describe$1.class",
                $$"kettle/extctx/CapturedTypesKt$describeAnonymous$1.class",
                $$"kettle/extctx/CapturedTypesKt$describeAt$1.class",
                $$"kettle/extctx/CapturedTypesKt$describePair$1.class",
                $$"kettle/extctx/CapturedTypesKt$describePair$2.class",
                $$"kettle/extctx/CapturedTypesKt$describeValue$1.class",
            )
            names shouldContainAll expected
            names shouldNotContain $$"kettle/extctx/Point$Companion.class"
            // Assert the EXACT set -- no unexpected extra class, per this test's own name.
            names shouldEqual expected
        }
    }
}
