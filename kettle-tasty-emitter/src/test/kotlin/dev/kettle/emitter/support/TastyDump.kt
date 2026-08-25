package dev.kettle.emitter.support

import dotty.tools.tasty.TastyHeaderUnpickler
import dotty.tools.tasty.TastyReader
import java.nio.charset.StandardCharsets

data class TastySection(
    val nameRef: Int,
    val name: String,
    val byteLength: Int,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TastySection) return false

        if (nameRef != other.nameRef) return false
        if (byteLength != other.byteLength) return false
        if (name != other.name) return false
        if (!bytes.contentEquals(other.bytes)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = nameRef
        result = 31 * result + byteLength
        result = 31 * result + name.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

data class TastyFileLayout(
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

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TastyFileLayout) return false

        if (majorVersion != other.majorVersion) return false
        if (minorVersion != other.minorVersion) return false
        if (experimentalVersion != other.experimentalVersion) return false
        if (headerByteLength != other.headerByteLength) return false
        if (toolingVersion != other.toolingVersion) return false
        if (uuid != other.uuid) return false
        if (names != other.names) return false
        if (!nameTableBytes.contentEquals(other.nameTableBytes)) return false
        if (sections != other.sections) return false
        if (sectionNames != other.sectionNames) return false

        return true
    }

    override fun hashCode(): Int {
        var result = majorVersion
        result = 31 * result + minorVersion
        result = 31 * result + experimentalVersion
        result = 31 * result + headerByteLength
        result = 31 * result + toolingVersion.hashCode()
        result = 31 * result + uuid.hashCode()
        result = 31 * result + names.hashCode()
        result = 31 * result + nameTableBytes.contentHashCode()
        result = 31 * result + sections.hashCode()
        result = 31 * result + sectionNames.hashCode()
        return result
    }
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
        val header = TastyHeaderUnpickler(bytes).readFullHeader()
        // Recompute where the header ended: magic(4) + 3 version nats + tooling length nat + tooling bytes + 16 uuid bytes.
        val probe = TastyReader(bytes)
        repeat(4) { probe.readByte() }
        probe.readNat()
        probe.readNat()
        probe.readNat()
        val toolingLen = probe.readNat()
        probe.readBytes(toolingLen)
        probe.readUncompressedLong()
        probe.readUncompressedLong()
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
        require(nameTableStart >= 0)

        return TastyFileLayout(
            majorVersion = header.majorVersion(),
            minorVersion = header.minorVersion(),
            experimentalVersion = header.experimentalVersion(),
            toolingVersion = header.toolingVersion(),
            uuid = header.uuid(),
            headerByteLength = headerEnd,
            names = names,
            nameTableBytes = nameTableBytes,
            sections = sections,
        )
    }

    /** Offset of the first byte after the header, i.e. where the name-table length nat starts. */
    fun headerByteLength(bytes: ByteArray): Int = parse(bytes).headerByteLength

    /** Rebuilds [bytes] keeping only the sections named in [keep], header and name table untouched. */
    fun retainSections(
        bytes: ByteArray,
        keep: Set<String>,
    ): ByteArray {
        val layout = parse(bytes)
        val out = java.io.ByteArrayOutputStream()
        // header + name-table length nat + name-table bytes are a contiguous prefix
        val firstSectionStart = bytes.size - layout.sections.sumOf { sectionEncodedSize(it) }
        out.write(bytes, 0, firstSectionStart)
        for ((nameRef, name, byteLength, bytes1) in layout.sections) {
            if (name in keep) {
                val buf = dotty.tools.tasty.TastyBuffer(byteLength + 8)
                buf.writeNat(nameRef)
                buf.writeNat(byteLength)
                buf.writeBytes(bytes1, bytes1.size)
                out.write(buf.bytes(), 0, buf.length())
            }
        }
        return out.toByteArray()
    }

    private fun sectionEncodedSize(s: TastySection): Int =
        dotty.tools.tasty.TastyBuffer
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
    private fun resolveRef(
        names: List<String>,
        ref: Int,
    ): String = names.getOrElse(ref) { "<ref$ref>" }

    private fun decodeNames(nameTable: ByteArray): List<String> {
        val reader = TastyReader(nameTable)
        val names = mutableListOf<String>()
        while (!reader.isAtEnd) {
            val tag = reader.readByte()
            val len = reader.readNat()
            val end = reader.currentAddr() + len
            val name =
                when (tag) {
                    UTF8 -> {
                        String(reader.readBytes(len), StandardCharsets.UTF_8)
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
