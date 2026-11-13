package halotukozak.kettle.testkit.consumer

import dotty.tools.tasty.TastyReader
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.charset.StandardCharsets
import java.nio.file.Path

/**
 * A deliberately NARROWER port of
 * `kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/support/TastyDump.kt`'s `parse`/`decodeNames`.
 *
 * This inspector reads ONLY section framing (name, nameRef, byteLength, bytes) and UTF8 name-table
 * entries -- it does NOT decode `QUALIFIED`/`SIGNED`/`OBJECTCLASS` composite name-table entries the way
 * `TastyDump` does, because nothing here needs golden-byte assertions over those. If a future
 * need arises for both readers to share more, consolidate deliberately by porting THIS inspector's callers
 * onto `TastyDump` (or vice versa) rather than letting the two drift apart by accident.
 */
internal class TastySectionFrame(
    val nameRef: Int,
    val name: String,
    val byteLength: Int,
    val bytes: ByteArray,
)

internal object DerivedTastyInspector {
    private const val UTF8_TAG = 1

    /** Every section in [tastyBytes], in file order, with its resolved name-table name. */
    fun sections(tastyBytes: ByteArray): List<TastySectionFrame> {
        // Skip the header by re-walking it with a probe TastyReader, exactly as TastyDump.parse does:
        // magic(4 bytes) + 3 version nats + tooling-length nat + tooling bytes + 2 uncompressed-long uuid halves.
        val probe = TastyReader(tastyBytes)
        repeat(4) { probe.readByte() }
        probe.readNat()
        probe.readNat()
        probe.readNat()
        val toolingLen = probe.readNat()
        probe.readBytes(toolingLen)
        probe.readUncompressedLong()
        probe.readUncompressedLong()
        val headerEnd = probe.currentAddr()

        val reader = TastyReader(tastyBytes, headerEnd, tastyBytes.size, headerEnd)
        val nameTableLength = reader.readNat()
        val nameTableBytes = reader.readBytes(nameTableLength)
        val names = decodeNames(nameTableBytes)

        val frames = mutableListOf<TastySectionFrame>()
        while (!reader.isAtEnd) {
            val nameRef = reader.readNat()
            val len = reader.readNat()
            val body = reader.readBytes(len)
            frames += TastySectionFrame(nameRef, names.getOrElse(nameRef) { "<$nameRef>" }, len, body)
        }
        return frames
    }

    /** [sections] mapped to names -- e.g. `["ASTs"]` without padding, `["ASTs", "KettlePadding"]` with it. */
    fun sectionNames(tastyBytes: ByteArray): List<String> = sections(tastyBytes).map { it.name }

    /**
     * The LAST byte of the "ASTs" section, as an unsigned 0..255 Int. `0x09` is
     * `dotty.tools.tasty.TastyFormat.ABSTRACT` -- a lookahead-sensitive terminal tag: the TASTY reader
     * peeks one byte past the end of a section to disambiguate it, so a section that legitimately ends
     * in this byte value is easy to misparse. Throws if there is no "ASTs" section or it is empty.
     */
    fun astsLastByte(tastyBytes: ByteArray): Int {
        val asts = withClue("no \"ASTs\" section found in this .tasty file") {
            sections(tastyBytes).firstOrNull { it.name == "ASTs" }.shouldNotBeNull()
        }
        withClue("the \"ASTs\" section is empty -- cannot read its last byte") { asts.bytes.shouldNotBeEmpty() }
        return asts.bytes.last().toInt() and 0xFF
    }

    /** Every `*.tasty` entry inside [jar], keyed by its zip entry name (e.g. `okhttp3/WebSocketListener.tasty`). */
    fun tastyEntries(jar: Path): Map<String, ByteArray> = ZipFile(jar.toFile()).use { zip ->
        zip
            .tastyFiles()
            .associate { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
    }

    // Decode names by walking the name-table bytes: tag(1 byte) | nat(payloadLength) | payload.
    // For tag == 1 (UTF8) the name is the raw UTF-8 payload; every other tag gets a placeholder --
    // this inspector deliberately does not decode QUALIFIED/SIGNED/OBJECTCLASS (see class KDoc).
    private fun decodeNames(nameTable: ByteArray): List<String> {
        val reader = TastyReader(nameTable)
        val names = mutableListOf<String>()
        while (!reader.isAtEnd) {
            val tag = reader.readByte()
            val len = reader.readNat()
            val name = if (tag == UTF8_TAG) {
                reader.readBytes(len).toString(StandardCharsets.UTF_8)
            } else {
                reader.readBytes(len)
                "<tag$tag>"
            }
            names += name
        }
        return names
    }
}
