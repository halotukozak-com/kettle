package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream
import kotlin.metadata.jvm.JvmMetadataVersion

/**
 * EXTRACT-04's genuinely-unshipped half (`19-SPIKE-VERDICT.md` §2): a dependency jar compiled with a
 * `@Metadata` version NEWER than Kettle's pinned reader must read leniently, stay fully usable, and emit
 * EXACTLY ONE module-level diagnostic -- never one per class, never an abort. The already-shipped
 * `@Metadata`-less-class refusal (`MetadataModuleExtractor.kt:132`) is a SEPARATE, per-class channel and is
 * unaffected.
 *
 * Fixture technique: a temp-file COPY of the pinned `coreFixture` jar with `.class` entries' `mv` array
 * ASM-patched to a synthetic too-new version (`[99, 0, 0]`), reusing the Phase-19 `patchMetadataVersion`
 * helper -- no new Gradle-level fixture, no new source set. The original fixture jar is never mutated.
 */
class TooNewMetadataVersionDiagnosticTest {
    private val tooNewMv = listOf(99, 0, 0)
    private val moduleSubject = "<module>"

    private fun hasMetadata(classBytes: ByteArray): Boolean = classNodeOf(classBytes).metadataAnnotation() != null

    /** A fresh COPY of [coreFixtureJar] with each `.class` entry rewritten by [transform] (return `null` to
     *  copy the entry byte-for-byte). The original jar is only ever opened for reading. */
    private fun rebuiltCoreJar(
        out: Path,
        transform: (name: String, bytes: ByteArray) -> ByteArray?,
    ): Path {
        val entries =
            ZipFile(coreFixtureJar.toFile()).use { zip ->
                zip.entries().asSequence().filterNot { it.isDirectory }
                    .associate { e -> e.name to zip.getInputStream(e).use { it.readBytes() } }
            }
        Files.createDirectories(out.parent)
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in entries.keys.sorted()) {
                val original = entries.getValue(name)
                val bytes = if (name.endsWith(".class")) transform(name, original) ?: original else original
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out
    }

    private fun patchEveryClass(out: Path): Path =
        rebuiltCoreJar(out) { _, bytes -> if (hasMetadata(bytes)) patchMetadataVersion(bytes, tooNewMv) else null }

    private fun extract(jar: Path): MetadataExtractionResult = MetadataModuleExtractor.extractFrom(jar, listOf(kotlinStdlibJar))

    @Test
    fun `exactly one module-level diagnostic, never one per class`(
        @TempDir tmp: Path,
    ) {
        val result = extract(patchEveryClass(tmp.resolve("all-too-new.jar")))

        val moduleDiagnostics = result.diagnostics.filter { it.subject == moduleSubject }
        assertEquals(
            1,
            moduleDiagnostics.size,
            "expected EXACTLY ONE '<module>' diagnostic regardless of how many classes trip it, got: ${result.diagnostics}",
        )
        val reason = moduleDiagnostics.single().reason
        assertTrue(reason.contains("99.0.0"), "reason must name the too-new version: $reason")
        assertTrue(
            reason.contains(JvmMetadataVersion.LATEST_STABLE_SUPPORTED.toString()),
            "reason must name the pinned reader ceiling: $reason",
        )
        assertTrue(
            result.diagnostics.none { it.subject.startsWith("kettle/core/") && it.reason.contains("metadata version") },
            "the too-new-mv diagnostic must never be emitted per-class, got: ${result.diagnostics}",
        )
    }

    @Test
    fun `the module stays fully usable -- identical to the un-patched extraction`(
        @TempDir tmp: Path,
    ) {
        val patched = extract(patchEveryClass(tmp.resolve("all-too-new.jar")))
        val baseline = extract(coreFixtureJar)

        assertEquals(
            baseline.module,
            patched.module,
            "a too-new mv must never degrade/partial the module -- it must extract byte-for-byte identically",
        )
    }

    @Test
    fun `one too-new class among pinned ones still yields exactly one module-level diagnostic`(
        @TempDir tmp: Path,
    ) {
        val jar =
            rebuiltCoreJar(tmp.resolve("one-too-new.jar")) { name, bytes ->
                if (name == "kettle/core/Point.class") patchMetadataVersion(bytes, tooNewMv) else null
            }
        val result = extract(jar)

        assertEquals(
            1,
            result.diagnostics.count { it.subject == moduleSubject },
            "the flag is global to the extract() call, not conditioned on how many classes trip it: ${result.diagnostics}",
        )
    }

    @Test
    fun `the already-shipped stripped-class refusal is separate and unaffected`(
        @TempDir tmp: Path,
    ) {
        val jar =
            rebuiltCoreJar(tmp.resolve("mixed.jar")) { name, bytes ->
                when {
                    name == "kettle/core/Point.class" -> stripMetadata(bytes)
                    hasMetadata(bytes) -> patchMetadataVersion(bytes, tooNewMv)
                    else -> null
                }
            }
        val result = extract(jar)

        val moduleDiagnostics = result.diagnostics.filter { it.subject == moduleSubject }
        assertEquals(1, moduleDiagnostics.size, "expected the one too-new-mv diagnostic, got: ${result.diagnostics}")

        val strippedDiagnostics = result.diagnostics.filter { it.subject == "kettle/core/Point" }
        assertEquals(
            1,
            strippedDiagnostics.size,
            "expected the shipped per-class stripped-@Metadata refusal (MetadataModuleExtractor.kt:132), got: ${result.diagnostics}",
        )
        assertTrue(
            strippedDiagnostics.single().reason.contains("no @kotlin.Metadata"),
            "the stripped-class reason text must be unchanged by this plan: ${strippedDiagnostics.single().reason}",
        )
        assertTrue(
            moduleDiagnostics.single().subject != strippedDiagnostics.single().subject,
            "the two diagnostic kinds must stay distinguishable -- '<module>' vs. the class's own internal name",
        )
    }

    @Test
    fun `the original pinned fixture produces zero too-new-mv diagnostics`() {
        val result = extract(coreFixtureJar)

        assertTrue(
            result.diagnostics.none { it.subject == moduleSubject },
            "the un-patched pinned fixture must produce NO too-new-mv diagnostic, got: ${result.diagnostics}",
        )
    }
}
