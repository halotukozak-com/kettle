package dev.kettle.testkit

import dev.kettle.util.ZipFile
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the multi-release fixture jar (`kettle.mrjar.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built jar that is structurally a real JEP 238 multi-release jar -- `Multi-Release: true`
 * in the manifest, a base `kettle/mrjar/Coupon.class`, and a `META-INF/versions/9/kettle/mrjar/Coupon.class`
 * whose raw bytes are byte-identical to the base copy (API-identical by duplication, by design). Pinned
 * here so a future change to the fixture-generation task cannot silently drift from that design. Ships
 * in CI as a regression guard.
 */
class MrjarFixtureHygieneTest {
    private val mrjarFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.mrjarFixture.jar")
            ?: error("kettle.mrjarFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        Path.of(raw)
    }

    private val baseEntry = "kettle/mrjar/Coupon.class"
    private val versionedEntry = "META-INF/versions/9/kettle/mrjar/Coupon.class"

    @Test
    fun `the fixture jar exists and no class in it was produced by Kettle`() {
        assertNotNull(System.getProperty("kettle.mrjarFixture.jar"))
        assertTrue(Files.exists(mrjarFixtureJarPath), "MRJAR fixture jar does not exist: $mrjarFixtureJarPath")
        ZipFile(mrjarFixtureJarPath.toFile()).use { zip ->
            for (entry in zip.classFiles()) {
                val text = zip.getBytes(entry)!!.toString(StandardCharsets.ISO_8859_1)
                assertFalse("TASTY" in text, "${entry.name} unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse("dev/kettle" in text, "${entry.name} unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the manifest carries Multi-Release true`() {
        val manifest = ZipFile(mrjarFixtureJarPath.toFile()).getBytes("META-INF/MANIFEST.MF")!!.toString(UTF_8)
        assertTrue(
            Regex("""(?im)^Multi-Release:\s*true\s*$""").containsMatchIn(manifest),
            "expected 'Multi-Release: true' in the fixture jar manifest:\n$manifest",
        )
    }

    @Test
    fun `both the base and the META-INF versions 9 copy of Coupon exist`() {
        val names = ZipFile(mrjarFixtureJarPath.toFile()).use { zip ->
            zip.names
        }
        assertTrue(baseEntry in names, "missing base entry $baseEntry: $names")
        assertTrue(versionedEntry in names, "missing versioned entry $versionedEntry: $names")
    }

    @Test
    fun `the base and versioned Coupon class entries are byte-identical (API-identical by duplication)`() {
        val base = ZipFile(mrjarFixtureJarPath.toFile()).getBytes(baseEntry)!!
        val versioned = ZipFile(mrjarFixtureJarPath.toFile()).getBytes(versionedEntry)!!
        // The fixture-generation task duplicates the same compiled bytes.
        println("[MrjarFixtureHygieneTest] Coupon.class base size=${base.size}, versions/9 size=${versioned.size}")
        assertArrayEquals(
            base,
            versioned,
            "the META-INF/versions/9 copy of Coupon.class must be byte-for-byte identical to the base copy",
        )
    }
}
