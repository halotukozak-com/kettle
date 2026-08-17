package dev.kettle.emitter.pickle

import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyHash

/** One named, length-framed TASTY section. */
data class TastySectionData(
    val name: String,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is TastySectionData && name == other.name && bytes.contentEquals(other.bytes))

    override fun hashCode(): Int = 31 * name.hashCode() + bytes.contentHashCode()
}

/**
 * Assembles a complete .tasty file: header, UUID, name table, then each named section.
 *
 * Mirrors the shape of dotc's `TastyPickler.assembleParts()` without depending on it. Section order
 * is registration order; Kettle registers only "ASTs" (Positions and Comments are optional and were
 * proven omittable during planning — see 02-01's ground-truth tests).
 */
object TastyFileWriter {
    /** Magic prefix: 0x5C 0xA1 0xAB 0x1F. */
    private val MAGIC = intArrayOf(0x5C, 0xA1, 0xAB, 0x1F)

    /**
     * The 16 UUID bytes for a file whose only section is [asts].
     *
     * Algorithm reverse-engineered from `TastyHash.pjwHash64` and verified numerically against a real
     * scalac 3.3.8 output during planning:
     *   high = pjwHash64(nameTable) xor pjwHash64(ASTs)
     *   low  = xor of pjwHash64 over every OTHER section (none here, so 0)
     */
    fun uuidBytes(
        nameTable: ByteArray,
        asts: ByteArray,
        otherSections: List<ByteArray> = emptyList(),
    ): ByteArray {
        val high = TastyHash.pjwHash64(nameTable) xor TastyHash.pjwHash64(asts)
        var low = 0L
        otherSections.forEach { low = low xor TastyHash.pjwHash64(it) }
        val buffer = TastyBuffer(16)
        buffer.writeUncompressedLong(high)
        buffer.writeUncompressedLong(low)
        return buffer.bytes().copyOf(buffer.length())
    }

    /** Assembles a file containing exactly one section, "ASTs". */
    fun assemble(
        nameTable: ByteArray,
        asts: ByteArray,
    ): ByteArray = assemble(nameTable, listOf(TastySectionData(NameTableWriter.ASTS_SECTION_NAME, asts)))

    /**
     * Assembles a file from [sections] in order. [nameTable] must already contain an entry for every
     * section name; the index is looked up by re-deriving it, so callers pass the same
     * [NameTableWriter]-produced bytes that named them.
     */
    fun assemble(
        nameTable: ByteArray,
        sections: List<TastySectionData>,
    ): ByteArray {
        require(sections.isNotEmpty()) { "a TASTY file needs at least one section" }
        val astsIndex = sections.indexOfFirst { it.name == NameTableWriter.ASTS_SECTION_NAME }
        require(astsIndex >= 0) { "the ASTs section is mandatory" }
        val uuid =
            uuidBytes(
                nameTable = nameTable,
                asts = sections[astsIndex].bytes,
                otherSections = sections.filterIndexed { i, _ -> i != astsIndex }.map { it.bytes },
            )

        val out = TastyBuffer(nameTable.size + sections.sumOf { it.bytes.size } + 128)
        MAGIC.forEach { out.writeByte(it) }
        out.writeNat(TastyVersionTarget.MAJOR)
        out.writeNat(TastyVersionTarget.MINOR)
        out.writeNat(TastyVersionTarget.EXPERIMENTAL)
        val tooling = TastyVersionTarget.TOOLING.toByteArray(Charsets.UTF_8)
        out.writeNat(tooling.size)
        out.writeBytes(tooling, tooling.size)
        out.writeBytes(uuid, uuid.size)
        out.writeNat(nameTable.size)
        out.writeBytes(nameTable, nameTable.size)
        sections.forEach { section ->
            // "ASTs" is always name-table index 0 (NameTableWriter interns it first); other section
            // names are not used by this phase. Guard rather than silently mis-referencing.
            require(section.name == NameTableWriter.ASTS_SECTION_NAME) {
                "only the ASTs section is supported in this phase, got: ${section.name}"
            }
            out.writeNat(0)
            out.writeNat(section.bytes.size)
            out.writeBytes(section.bytes, section.bytes.size)
        }
        return out.bytes().copyOf(out.length())
    }
}
