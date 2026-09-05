package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 22 / DJAR-04 (MRJAR half): grep-hard proof that the multi-release fixture jar (`kettle.mrjar.*`)
 * is a genuinely un-Kettled, plain-kotlinc-built jar that is structurally a real JEP 238 multi-release
 * jar -- `Multi-Release: true` in the manifest, a base `kettle/mrjar/Coupon.class`, AND a
 * `META-INF/versions/9/kettle/mrjar/Coupon.class` whose raw bytes are BYTE-IDENTICAL to the base copy
 * (the deliberate API-identical-by-duplication design, 22-RESEARCH.md Pitfall 4). Pinned here as a
 * measured fact so a future change to the fixture-generation task cannot silently drift from that design.
 *
 * PERMANENT -- ships in CI as a regression guard, like `DataEnumSealedFixtureHygieneTest`. Ticks no
 * requirement ID.
 */
class MrjarFixtureHygieneTest {
    private val mrjarFixtureJarPath: Path by lazy {
        val raw =
            System.getProperty("kettle.mrjarFixture.jar")
                ?: error("kettle.mrjarFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        Path.of(raw)
    }

    private val baseEntry = "kettle/mrjar/Coupon.class"
    private val versionedEntry = "META-INF/versions/9/kettle/mrjar/Coupon.class"

    private fun entryNames(): List<String> =
        ZipFile(mrjarFixtureJarPath.toFile()).use { zip -> zip.entries().asSequence().map { it.name }.toList() }

    private fun entryBytes(name: String): ByteArray =
        ZipFile(mrjarFixtureJarPath.toFile()).use { zip ->
            val entry = zip.getEntry(name) ?: error("$name not found in $mrjarFixtureJarPath")
            zip.getInputStream(entry).use { it.readBytes() }
        }

    private fun manifestText(): String =
        ZipFile(mrjarFixtureJarPath.toFile()).use { zip ->
            val e = zip.getEntry("META-INF/MANIFEST.MF") ?: error("no META-INF/MANIFEST.MF in $mrjarFixtureJarPath")
            zip.getInputStream(e).use { String(it.readBytes(), StandardCharsets.UTF_8) }
        }

    @Test
    fun `the fixture jar exists and no class in it was produced by Kettle`() {
        assertNotNull(System.getProperty("kettle.mrjarFixture.jar"))
        assertTrue(Files.exists(mrjarFixtureJarPath), "MRJAR fixture jar does not exist: $mrjarFixtureJarPath")
        ZipFile(mrjarFixtureJarPath.toFile()).use { zip ->
            zip.entries().asSequence().filter { it.name.endsWith(".class") }.forEach { entry ->
                val text = zip.getInputStream(entry).use { String(it.readBytes(), StandardCharsets.ISO_8859_1) }
                assertFalse(text.contains("TASTY"), "${entry.name} unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse(text.contains("dev/kettle"), "${entry.name} unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the manifest carries Multi-Release true`() {
        val manifest = manifestText()
        assertTrue(
            Regex("""(?im)^Multi-Release:\s*true\s*$""").containsMatchIn(manifest),
            "expected 'Multi-Release: true' in the fixture jar manifest:\n$manifest",
        )
    }

    @Test
    fun `both the base and the META-INF versions 9 copy of Coupon exist`() {
        val names = entryNames()
        assertTrue(baseEntry in names, "missing base entry $baseEntry: $names")
        assertTrue(versionedEntry in names, "missing versioned entry $versionedEntry: $names")
    }

    @Test
    fun `the base and versioned Coupon class entries are byte-identical (API-identical by duplication)`() {
        val base = entryBytes(baseEntry)
        val versioned = entryBytes(versionedEntry)
        // Pinned measured fact -- the fixture-generation task duplicates the SAME compiled bytes.
        println("[MrjarFixtureHygieneTest] Coupon.class base size=${base.size}, versions/9 size=${versioned.size}")
        assertArrayEquals(
            base,
            versioned,
            "the META-INF/versions/9 copy of Coupon.class must be byte-for-byte identical to the base copy",
        )
    }
}
