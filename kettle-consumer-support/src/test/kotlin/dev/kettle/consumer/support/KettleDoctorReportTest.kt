package dev.kettle.consumer.support

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Coverage of [KettleDoctorReport]: every fixture is a genuine zip written to a JUnit `@TempDir`, mirroring
 * [KotlinJarClassifierTest]'s approach. Proves the decision/cache-status per entry, the fixed line format,
 * and that the report never creates or writes anything under a cache root.
 */
class KettleDoctorReportTest {
    private val kettleVersion = "0.1.0"
    private val scalaVersion = "3.3.8"

    // --- WOULD_SUBSTITUTE / MISS ------------------------------------------------------------------

    @Test
    fun `metadata-carrying jar with empty cache is WOULD_SUBSTITUTE MISS naming the cache key`(
        @TempDir dir: Path,
        @TempDir cacheRoot: File,
    ) {
        val jar = writeJar(dir, "widget-lib-1.0.jar", mapOf("pkg/Widget.class" to metadataCarryingClassBytes()))
        val cache = DerivedJarCache(cacheRoot)
        val hash = DerivedJarCache.contentHash(jar)

        val entries = KettleDoctorReport.of([jar], kettleVersion, scalaVersion, cache)

        assertEquals(1, entries.size)
        val entry = entries[0]
        assertEquals(DoctorDecision.WOULD_SUBSTITUTE, entry.decision)
        assertEquals(DoctorCacheStatus.MISS, entry.cacheStatus)
        assertTrue(
            entry.reason.contains("$hash-$kettleVersion-$scalaVersion"),
            "reason must name the cache key, was: ${entry.reason}",
        )
    }

    // --- WOULD_SUBSTITUTE / HIT -------------------------------------------------------------------

    @Test
    fun `metadata-carrying jar after a store is WOULD_SUBSTITUTE HIT naming the cached file`(
        @TempDir dir: Path,
        @TempDir cacheRoot: File,
    ) {
        val jar = writeJar(dir, "widget-lib-1.0.jar", mapOf("pkg/Widget.class" to metadataCarryingClassBytes()))
        val cache = DerivedJarCache(cacheRoot)
        val hash = DerivedJarCache.contentHash(jar)
        val stored = cache.store(hash, kettleVersion, scalaVersion, "derived payload".toByteArray())

        val entries = KettleDoctorReport.of([jar], kettleVersion, scalaVersion, cache)

        val entry = entries[0]
        assertEquals(DoctorDecision.WOULD_SUBSTITUTE, entry.decision)
        assertEquals(DoctorCacheStatus.HIT, entry.cacheStatus)
        assertTrue(
            entry.reason.contains(stored.name),
            "reason must name the cached file, was: ${entry.reason}",
        )
    }

    // --- WOULD_SUBSTITUTE / TOOL_MANAGED ------------------------------------------------------------

    @Test
    fun `metadata-carrying jar with a null cache is WOULD_SUBSTITUTE TOOL_MANAGED`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(dir, "widget-lib-1.0.jar", mapOf("pkg/Widget.class" to metadataCarryingClassBytes()))

        val entries = KettleDoctorReport.of([jar], kettleVersion, scalaVersion, cache = null)

        val entry = entries[0]
        assertEquals(DoctorDecision.WOULD_SUBSTITUTE, entry.decision)
        assertEquals(DoctorCacheStatus.TOOL_MANAGED, entry.cacheStatus)
    }

    // --- WOULD_SKIP_KOTLIN_RUNTIME -----------------------------------------------------------------

    @Test
    fun `a Kotlin runtime jar is WOULD_SKIP_KOTLIN_RUNTIME NOT_APPLICABLE`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(dir, "kotlin-stdlib-2.4.0.jar", emptyMap())

        val entries = KettleDoctorReport.of([jar], kettleVersion, scalaVersion, cache = null)

        val entry = entries[0]
        assertEquals(DoctorDecision.WOULD_SKIP_KOTLIN_RUNTIME, entry.decision)
        assertEquals(DoctorCacheStatus.NOT_APPLICABLE, entry.cacheStatus)
    }

    // --- WOULD_SKIP_NO_KOTLIN_METADATA -------------------------------------------------------------

    @Test
    fun `a jar with only a plain class is WOULD_SKIP_NO_KOTLIN_METADATA NOT_APPLICABLE`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "plain-java-1.0.jar",
            mapOf("pkg/Plain.class" to "no marker here, just plain bytes".toByteArray(Charsets.UTF_8)),
        )

        val entries = KettleDoctorReport.of([jar], kettleVersion, scalaVersion, cache = null)

        val entry = entries[0]
        assertEquals(DoctorDecision.WOULD_SKIP_NO_KOTLIN_METADATA, entry.decision)
        assertEquals(DoctorCacheStatus.NOT_APPLICABLE, entry.cacheStatus)
    }

    // --- WOULD_SKIP_NOT_A_JAR ------------------------------------------------------------------------

    @Test
    fun `a directory entry and a non-jar file are WOULD_SKIP_NOT_A_JAR NOT_APPLICABLE`(
        @TempDir dir: Path,
    ) {
        val directory = dir.resolve("some-dir").also { Files.createDirectory(it) }.toFile()
        val textFile = dir.resolve("notes.txt").also { Files.write(it, "not a jar".toByteArray()) }.toFile()

        val entries = KettleDoctorReport.of([directory, textFile], kettleVersion, scalaVersion, cache = null)

        for (entry in entries) {
            assertEquals(DoctorDecision.WOULD_SKIP_NOT_A_JAR, entry.decision)
            assertEquals(DoctorCacheStatus.NOT_APPLICABLE, entry.cacheStatus)
        }
    }

    // --- of() preserves order and never writes the cache root ---------------------------------------

    @Test
    fun `of preserves input order and never creates or writes under the cache root`(
        @TempDir dir: Path,
        @TempDir parent: File,
    ) {
        val cacheRoot = File(parent, "never-created")
        assertFalse(cacheRoot.exists(), "precondition: cache root absent before")
        val cache = DerivedJarCache(cacheRoot)

        val stdlibJar = writeJar(dir, "kotlin-stdlib-2.4.0.jar", emptyMap())
        val metadataJar = writeJar(dir, "widget-lib-1.0.jar", mapOf("pkg/Widget.class" to metadataCarryingClassBytes()))
        val plainJar = writeJar(dir, "plain-java-1.0.jar", mapOf("pkg/Plain.class" to "plain bytes".toByteArray()))

        val entries = KettleDoctorReport.of([stdlibJar, metadataJar, plainJar], kettleVersion, scalaVersion, cache)

        assertEquals(
            listOf("kotlin-stdlib-2.4.0.jar", "widget-lib-1.0.jar", "plain-java-1.0.jar"),
            entries.map { it.fileName },
        )
        assertFalse(cacheRoot.exists(), "of() must never create or write under the cache root")
    }

    // --- render: fixed line format -------------------------------------------------------------------

    @Test
    fun `render produces a header and one row per entry matching the fixed line format`(
        @TempDir dir: Path,
    ) {
        val stdlibJar = writeJar(dir, "kotlin-stdlib-2.4.0.jar", emptyMap())
        val metadataJar = writeJar(dir, "widget-lib-1.0.jar", mapOf("pkg/Widget.class" to metadataCarryingClassBytes()))

        val entries = KettleDoctorReport.of([stdlibJar, metadataJar], kettleVersion, scalaVersion, cache = null)
        val rendered = KettleDoctorReport.render("sbt", "compile", entries)
        val lines = rendered.lines()

        assertEquals(3, lines.size, "one header + one row per entry, was:\n$rendered")
        assertTrue(
            lines[0].matches(
                Regex(
                    "^kettle-doctor: tool=(gradle|sbt|mill) scope=(compile|runtime) entries=\\d+ substitute=\\d+ skip=\\d+\$",
                ),
            ),
            "header did not match, was: ${lines[0]}",
        )
        val rowPattern = Regex(KettleDoctorReport.ROW_PATTERN)
        for (row in lines.drop(1)) {
            assertTrue(row.matches(rowPattern), "row did not match ROW_PATTERN, was: $row")
        }
        assertEquals("kettle-doctor: tool=sbt scope=compile entries=2 substitute=1 skip=1", lines[0])
    }

    // --- ROW_PATTERN is the public constant every other module parses with --------------------------

    @Test
    fun `ROW_PATTERN is exposed as a public constant equal to the documented regex`() {
        assertEquals(
            "^kettle-doctor \\| scope=(compile|runtime) \\| ([^|]+) \\| (WOULD_[A-Z_]+) \\| cache=(HIT|MISS|TOOL_MANAGED|NOT_APPLICABLE) \\| (.+)\$",
            KettleDoctorReport.ROW_PATTERN,
        )
    }

    // --- helpers ----------------------------------------------------------------------------------

    /** Class-file bytes that contain the ASCII sequence `kotlin/Metadata`, as a real kotlinc-compiled
     *  class's constant pool would. */
    private fun metadataCarryingClassBytes(): ByteArray =
        byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()) +
            "fake constant pool ... Lkotlin/Metadata; ... rest".toByteArray(Charsets.UTF_8)

    /** Writes a genuine zip at [dir]/[name]. */
    private fun writeJar(
        dir: Path,
        name: String,
        entries: Map<String, ByteArray>,
    ): File {
        val jar = dir.resolve(name)
        ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
            for ((entryName, bytes) in entries) {
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return jar.toFile()
    }
}
