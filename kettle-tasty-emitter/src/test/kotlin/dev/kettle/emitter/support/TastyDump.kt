package dev.kettle.emitter.support

import dotty.tools.tasty.TastyHeaderUnpickler
import dotty.tools.tasty.TastyReader
import java.nio.charset.StandardCharsets

data class TastySection(val nameRef: Int, val name: String, val byteLength: Int, val bytes: ByteArray)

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
}

object TastyDump {

    private const val UTF8 = 1
    private const val QUALIFIED = 2
    private const val OBJECTCLASS = 23
    private const val SIGNED = 63

    fun parse(bytes: ByteArray): TastyFileLayout {
        val header = TastyHeaderUnpickler(bytes).readFullHeader()
        // Recompute where the header ended: magic(4) + 3 version nats + tooling length nat + tooling bytes + 16 uuid bytes.
        val probe = TastyReader(bytes)
        repeat(4) { probe.readByte() }
        probe.readNat(); probe.readNat(); probe.readNat()
        val toolingLen = probe.readNat()
        probe.readBytes(toolingLen)
        probe.readUncompressedLong(); probe.readUncompressedLong()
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
    fun retainSections(bytes: ByteArray, keep: Set<String>): ByteArray {
        val layout = parse(bytes)
        val out = java.io.ByteArrayOutputStream()
        // header + name-table length nat + name-table bytes are a contiguous prefix
        val firstSectionStart = bytes.size - layout.sections.sumOf { sectionEncodedSize(it) }
        out.write(bytes, 0, firstSectionStart)
        for (s in layout.sections) {
            if (s.name in keep) {
                val buf = dotty.tools.tasty.TastyBuffer(s.byteLength + 8)
                buf.writeNat(s.nameRef)
                buf.writeNat(s.byteLength)
                buf.writeBytes(s.bytes, s.bytes.size)
                out.write(buf.bytes(), 0, buf.length())
            }
        }
        return out.toByteArray()
    }

    private fun sectionEncodedSize(s: TastySection): Int =
        dotty.tools.tasty.TastyBuffer.natSize(s.nameRef) +
            dotty.tools.tasty.TastyBuffer.natSize(s.byteLength) + s.byteLength

    private fun decodeNames(nameTable: ByteArray): List<String> {
        val reader = TastyReader(nameTable)
        val names = mutableListOf<String>()
        while (!reader.isAtEnd) {
            val tag = reader.readByte()
            val len = reader.readNat()
            val end = reader.currentAddr() + len
            val name = when (tag) {
                UTF8 -> String(reader.readBytes(len), StandardCharsets.UTF_8)
                QUALIFIED -> {
                    val qualifier = names[reader.readNat()]
                    val selector = names[reader.readNat()]
                    "$qualifier.$selector"
                }
                SIGNED -> {
                    val original = names[reader.readNat()]
                    val result = names[reader.readNat()]
                    val params = mutableListOf<String>()
                    while (reader.currentAddr() < end) params += names[reader.readNat()]
                    "$original[Signed(${params.joinToString(",")}):$result]"
                }
                OBJECTCLASS -> names[reader.readNat()] + "$"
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
