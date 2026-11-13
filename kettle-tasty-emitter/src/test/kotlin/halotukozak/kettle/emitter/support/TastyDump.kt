package halotukozak.kettle.emitter.support

import dotty.tools.tasty.TastyReader
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import java.nio.charset.StandardCharsets

class TastySection(
    val nameRef: Int,
    val name: String,
    val byteLength: Int,
    val bytes: ByteArray,
)

class TastyFileLayout(
    val majorVersion: Int,
    val minorVersion: Int,
    val experimentalVersion: Int,
    val toolingVersion: String,
    val uuid: java.util.UUID,
    val headerByteLength: Int,
    val names: List<String>,
    val nameTableBytes: ByteArray,
    val sections: List<TastySection>,
) {
    val sectionNames: List<String> get() = sections.map { it.name }

    fun section(name: String): TastySection? = sections.firstOrNull { it.name == name }
}

object TastyDump {
    private const val UTF8 = 1
    private const val QUALIFIED = 2
    private const val EXPANDED = 3
    private const val EXPANDPREFIX = 4
    private const val UNIQUE = 10
    private const val DEFAULTGETTER = 11
    private const val SUPERACCESSOR = 20
    private const val INLINEACCESSOR = 21
    private const val BODYRETAINER = 22
    private const val OBJECTCLASS = 23
    private const val TARGETSIGNED = 62
    private const val SIGNED = 63

    fun parse(bytes: ByteArray): TastyFileLayout {
        // Read the header by hand instead of via TastyHeaderUnpickler.readFullHeader(): that call
        // enforces tasty-core_3's OWN bundled forward-compatibility ceiling (this project deliberately
        // pins tastyCore at 3.8.4 -- see gradle/libs.versions.toml's own comment -- whose bundled
        // unpickler only accepts TASTY minors up to 28.8). Real scalac 3.9.0 stamps TASTY 28.9-0, which that check classifies as "Forward
        // incompatible" and refuses to parse at all, even though the header's own byte LAYOUT (magic +
        // 3 version nats + tooling string + 16-byte uuid) is unchanged across both legs. This helper only
        // needs to READ those numbers for test introspection, never enforce dotc's own runtime
        // compatibility policy, so it walks the identical raw nat/byte sequence
        // TastyHeaderUnpickler.readFullHeader() itself performs internally (dotty.tools.tasty's own
        // TastyHeaderUnpickler.scala, `header.length` magic bytes then 3 nats then a length-prefixed
        // tooling string then two readUncompressedLong() calls for the uuid) without the version check.
        val probe = TastyReader(bytes)
        repeat(4) { probe.readByte() }
        val majorVersion = probe.readNat()
        val minorVersion = probe.readNat()
        val experimentalVersion = probe.readNat()
        val toolingLen = probe.readNat()
        val toolingVersion = probe.readBytes(toolingLen).toString(StandardCharsets.UTF_8)
        val uuid = java.util.UUID(probe.readUncompressedLong(), probe.readUncompressedLong())
        val headerEnd = probe.currentAddr()

        val reader = TastyReader(bytes, headerEnd, bytes.size, headerEnd)
        val nameTableLength = reader.readNat()
        val nameTableStart = reader.currentAddr()
        val nameTableBytes = reader.readBytes(nameTableLength)
        val names = decodeNames(nameTableBytes)

        val sections = mutableListOf<TastySection>()
        while (!reader.isAtEnd) {
            val nameRef = reader.readNat()
            val len = reader.readNat()
            val body = reader.readBytes(len)
            sections += TastySection(nameRef, names.getOrElse(nameRef) { "<$nameRef>" }, len, body)
        }
        nameTableStart shouldBeGreaterThanOrEqualTo 0

        return TastyFileLayout(
            majorVersion = majorVersion,
            minorVersion = minorVersion,
            experimentalVersion = experimentalVersion,
            toolingVersion = toolingVersion,
            uuid = uuid,
            headerByteLength = headerEnd,
            names = names,
            nameTableBytes = nameTableBytes,
            sections = sections,
        )
    }

    /** Offset of the first byte after the header, i.e. where the name-table length nat starts. */
    fun headerByteLength(bytes: ByteArray): Int = parse(bytes).headerByteLength

    /** Rebuilds [bytes] keeping only the sections named in [keep], header and name table untouched. */
    fun retainSections(bytes: ByteArray, keep: Set<String>): ByteArray {
        val layout = parse(bytes)
        val out = java.io.ByteArrayOutputStream()
        // header + name-table length nat + name-table bytes are a contiguous prefix
        val firstSectionStart = bytes.size - layout.sections.sumOf { sectionEncodedSize(it) }
        out.write(bytes, 0, firstSectionStart)
        for (section in layout.sections) {
            if (section.name in keep) {
                val buf = dotty.tools.tasty.TastyBuffer(section.byteLength + 8)
                buf.writeNat(section.nameRef)
                buf.writeNat(section.byteLength)
                buf.writeBytes(section.bytes, section.bytes.size)
                out.write(buf.bytes(), 0, buf.length())
            }
        }
        return out.toByteArray()
    }

    private fun sectionEncodedSize(s: TastySection): Int = dotty.tools.tasty.TastyBuffer
        .natSize(s.nameRef) +
        dotty.tools.tasty.TastyBuffer
            .natSize(s.byteLength) + s.byteLength

    /**
     * Resolves a nat read from a composite name-table entry (QUALIFIED/SIGNED/OBJECTCLASS) against
     * the names decoded so far. Composite entries normally reference an earlier name by table index,
     * but dotc's `Signature.ParamSig` encoding for polymorphic/erased-to-Object synthetic methods
     * (e.g. `$asInstanceOf$`, `isInstanceOf`) packs a non-index sentinel value into the same nat slot
     * instead of a real name-table ref. Falling back to a placeholder instead of indexing directly
     * keeps this a read-only decoder (never throws) without needing to reverse-engineer that sentinel
     * encoding, which no ground-truth assertion in this repo depends on.
     */
    private fun resolveRef(names: List<String>, ref: Int): String = names.getOrElse(ref) { "<ref$ref>" }

    private fun decodeNames(nameTable: ByteArray): List<String> {
        val reader = TastyReader(nameTable)
        val names = mutableListOf<String>()
        while (!reader.isAtEnd) {
            val tag = reader.readByte()
            val len = reader.readNat()
            val end = reader.currentAddr() + len
            val name = when (tag) {
                UTF8 -> {
                    reader.readBytes(len).toString(StandardCharsets.UTF_8)
                }

                QUALIFIED -> {
                    val qualifier = resolveRef(names, reader.readNat())
                    val selector = resolveRef(names, reader.readNat())
                    "$qualifier.$selector"
                }

                SIGNED -> {
                    val original = resolveRef(names, reader.readNat())
                    val result = resolveRef(names, reader.readNat())
                    val params = mutableListOf<String>()
                    while (reader.currentAddr() < end) params += resolveRef(names, reader.readNat())
                    "$original[Signed(${params.joinToString(",")}):$result]"
                }

                OBJECTCLASS -> {
                    resolveRef(names, reader.readNat()) + "$"
                }

                else -> {
                    reader.readBytes(len)
                    "<tag$tag>"
                }
            }
            names += name
        }
        return names
    }
}
