@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.metadata

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream
import kotlin.metadata.jvm.JvmMetadataVersion

/**
 * The lenient-metadata-version-handling half: a dependency jar compiled with a
 * `@Metadata` version NEWER than Kettle's pinned reader must read leniently, stay fully usable, and emit
 * EXACTLY ONE module-level diagnostic -- never one per class, never an abort. The already-shipped
 * `@Metadata`-less-class refusal (in `MetadataModuleExtractor.kt`) is a SEPARATE, per-class channel and is
 * unaffected.
 *
 * Fixture technique: a temp-file COPY of the pinned `coreFixture` jar with `.class` entries' `mv` array
 * ASM-patched to a synthetic too-new version (`[99, 0, 0]`), reusing the `patchMetadataVersion`
 * helper -- no new Gradle-level fixture, no new source set. The original fixture jar is never mutated.
 */
class TooNewMetadataVersionDiagnosticTest {
    private val tooNewMv = [99, 0, 0]
    private val moduleSubject = NES("<module>")

    private fun hasMetadata(classBytes: ByteArray): Boolean = classNodeOf(classBytes).metadataAnnotation() != null

    /** A fresh COPY of [coreFixtureJar] with each `.class` entry rewritten by [transform] (return `null` to
     *  copy the entry byte-for-byte). The original jar is only ever opened for reading. */
    private fun rebuiltCoreJar(out: Path, transform: (name: String, bytes: ByteArray) -> ByteArray?): Path {
        val entries = ZipFile(coreFixtureJar.toFile()).use { zip ->
            zip.files().associate { e -> e.name to zip.getInputStream(e).use { it.readBytes() } }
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

    private fun patchEveryClass(out: Path): Path = rebuiltCoreJar(out) { _, bytes ->
        ifOrNull(hasMetadata(bytes)) {
            patchMetadataVersion(bytes, tooNewMv)
        }
    }

    private fun extract(jar: Path): MetadataExtractionResult =
        MetadataModuleExtractor.extractFrom(jar, [kotlinStdlibJar])

    @Test
    fun `exactly one module-level diagnostic, never one per class`(
        @TempDir tmp: Path,
    ) {
        val result = extract(patchEveryClass(tmp.resolve("all-too-new.jar")))

        val moduleDiagnostics = result.diagnostics.filter { it.subject == moduleSubject }
        moduleDiagnostics shouldHaveSize 1
        val reason = moduleDiagnostics.single().reason
        reason shouldContain "99.0.0"
        reason shouldContain JvmMetadataVersion.LATEST_STABLE_SUPPORTED.toString()
        result.diagnostics
            .filter { it.subject.startsWith("kettle/core/") && "metadata version" in it.reason }
            .shouldBeEmpty()
    }

    @Test
    fun `the module stays fully usable -- identical to the un-patched extraction`(
        @TempDir tmp: Path,
    ) {
        val patched = extract(patchEveryClass(tmp.resolve("all-too-new.jar")))
        val baseline = extract(coreFixtureJar)

        patched.module shouldEqual baseline.module
    }

    @Test
    fun `one too-new class among pinned ones still yields exactly one module-level diagnostic`(
        @TempDir tmp: Path,
    ) {
        val jar = rebuiltCoreJar(tmp.resolve("one-too-new.jar")) { name, bytes ->
            ifOrNull(name == "kettle/core/Point.class") { patchMetadataVersion(bytes, tooNewMv) }
        }
        val result = extract(jar)

        withClue(
            "the flag is global to the extract() call, not conditioned on how many classes trip it: ${result.diagnostics}",
        ) {
            result.diagnostics.count { it.subject == moduleSubject } shouldEqual 1
        }
    }

    @Test
    fun `the already-shipped stripped-class refusal is separate and unaffected`(
        @TempDir tmp: Path,
    ) {
        val jar = rebuiltCoreJar(tmp.resolve("mixed.jar")) { name, bytes ->
            when {
                name == "kettle/core/Point.class" -> stripMetadata(bytes)
                hasMetadata(bytes) -> patchMetadataVersion(bytes, tooNewMv)
                else -> null
            }
        }
        val result = extract(jar)

        val moduleDiagnostics = result.diagnostics.filter { it.subject == moduleSubject }
        moduleDiagnostics shouldHaveSize 1

        val strippedDiagnostics = result.diagnostics.filter { it.subject == NES("kettle/core/Point") }
        withClue(
            "expected the shipped per-class stripped-@Metadata refusal (MetadataModuleExtractor.kt:132), got: ${result.diagnostics}",
        ) {
            strippedDiagnostics shouldHaveSize 1
        }
        strippedDiagnostics.single().reason shouldContain "no @kotlin.Metadata"
        moduleDiagnostics.single().subject shouldNotEqual strippedDiagnostics.single().subject
    }

    @Test
    fun `the original pinned fixture produces zero too-new-mv diagnostics`() {
        val result = extract(coreFixtureJar)

        result.diagnostics.filter { it.subject == moduleSubject }.shouldBeEmpty()
    }
}
