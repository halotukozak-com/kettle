package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyHash

/** One named, length-framed TASTY section. */
internal class TastySectionData(
    internal val name: String,
    /** This section's name-table index, as returned by [NameTableWriter.utf8]. "ASTs" is always 0. */
    internal val nameRef: Int,
    internal val bytes: ByteArray,
)

/**
 * Assembles a complete .tasty file: header, UUID, name table, then each named section.
 *
 * Mirrors the shape of dotc's `TastyPickler.assembleParts()` without depending on it. Section order
 * is registration order. Kettle registers "ASTs" plus a zero-length [NameTableWriter.PADDING_SECTION_NAME]
 * section. That trailing section's payload is never read — nothing in dotc registers a `SectionUnpickler`
 * for the name — but its mere PRESENCE gives dotc's `TreeUnpickler` the trailing-byte margin that several
 * of its unguarded one-byte lookaheads implicitly assume (concretely `TreeUnpickler.scala:734`'s `ABSTRACT`
 * case, which peeks one byte past the tag it just consumed without a bounds check). Without it, a class
 * whose pickled tree ends on the `ABSTRACT` modifier byte makes that byte the file's literal last byte and
 * dotc reads past physical EOF — `ArrayIndexOutOfBoundsException: Index N out of bounds for length N`.
 * The "Positions and Comments are optional and proven omittable" claim stays
 * true for content-correctness but is incomplete for structural safety — hence this unconditional padding.
 */
internal object TastyFileWriter {
    /** Magic prefix: 0x5C 0xA1 0xAB 0x1F. */
    private val MAGIC = intArrayOf(0x5C, 0xA1, 0xAB, 0x1F)

    /**
     * The body of an "Attributes" section holding only `SCALA2STANDARDLIBRARYattr` (tag 1, no payload). dotc's
     * `TreeUnpickler` marks every class of a file carrying it as Scala 2 sourced, so `TypeErasure` erases an
     * intersection bound to its first component as kotlinc does, not through `erasedGlb`.
     */
    private val SCALA2_ERASURE_ATTRIBUTES = byteArrayOf(1)

    /**
     * The 16 UUID bytes for a file whose only section is [asts].
     *
     * Algorithm reverse-engineered from `TastyHash.pjwHash64` and verified numerically against a real
     * scalac 3.3.8 output during planning:
     *   high = pjwHash64(nameTable) xor pjwHash64(ASTs)
     *   low  = xor of pjwHash64 over every OTHER section
     */
    internal fun uuidBytes(
        nameTable: ByteArray,
        asts: ByteArray,
        otherSections: List<ByteArray> = [],
    ): ByteArray {
        val high = TastyHash.pjwHash64(nameTable) xor TastyHash.pjwHash64(asts)
        val low = otherSections.fold(0L) { low, it -> low xor TastyHash.pjwHash64(it) }
        val buffer = TastyBuffer(16)
        buffer.writeUncompressedLong(high)
        buffer.writeUncompressedLong(low)
        return buffer.bytes().copyOf(buffer.length())
    }

    /**
     * Assembles a file containing "ASTs" plus a zero-length [NameTableWriter.PADDING_SECTION_NAME]
     * trailing section. This is the production entry point; [names] is mutated (the padding name is
     * interned into it) and MUST be the same instance the ASTs bytes were pickled with.
     */
    internal fun assemble(
        names: NameTableWriter,
        asts: ByteArray,
        scala2Erasure: Boolean = false,
    ): ByteArray {
        val sections = sections(names, asts, scala2Erasure)
        return assemble(names.toByteArray(), sections)
    }

    private fun sections(
        names: NameTableWriter,
        asts: ByteArray,
        scala2Erasure: Boolean,
    ): List<TastySectionData> {
        val attributes = if (scala2Erasure) {
            val ref = names.utf8(NameTableWriter.ATTRIBUTES_SECTION_NAME)
            [TastySectionData(NameTableWriter.ATTRIBUTES_SECTION_NAME, ref, SCALA2_ERASURE_ATTRIBUTES)]
        } else {
            []
        }
        val paddingRef = names.utf8(NameTableWriter.PADDING_SECTION_NAME)
        return [TastySectionData(NameTableWriter.ASTS_SECTION_NAME, 0, asts)] + attributes +
            TastySectionData(NameTableWriter.PADDING_SECTION_NAME, paddingRef, ByteArray(0))
    }

    /**
     * The uuid bytes for the file [assemble] produces from the same [names]/[asts]. Interns the padding
     * name too (idempotent — [NameTableWriter.utf8] returns the existing index for a repeated name), so
     * both functions hash the IDENTICAL final name table regardless of which is called first.
     */
    internal fun uuidBytes(
        names: NameTableWriter,
        asts: ByteArray,
        scala2Erasure: Boolean = false,
    ): ByteArray {
        val others = sections(names, asts, scala2Erasure).drop(1).map { it.bytes }
        return uuidBytes(names.toByteArray(), asts, otherSections = others)
    }

    /**
     * Assembles a file from [sections] in order. [nameTable] must already contain an entry for every
     * section name; each section carries its own [TastySectionData.nameRef] into that table.
     */
    internal fun assemble(nameTable: ByteArray, sections: List<TastySectionData>): ByteArray {
        require(sections.isNotEmpty()) { "a TASTY file needs at least one section" }
        require(
            sections.first().name == NameTableWriter.ASTS_SECTION_NAME && sections.first().nameRef == 0,
        ) {
            "the ASTs section must come first at name-table index 0, got: " +
                "${sections.first().name}@${sections.first().nameRef}"
        }
        val astsIndex = sections.indexOfFirst { it.name == NameTableWriter.ASTS_SECTION_NAME }
        val uuid = uuidBytes(
            nameTable = nameTable,
            asts = sections[astsIndex].bytes,
            otherSections = sections.filterIndexed { i, _ -> i != astsIndex }.map { it.bytes },
        )

        val out = TastyBuffer(nameTable.size + sections.sumOf { it.bytes.size } + 128)
        for (prefix in MAGIC) {
            out.writeByte(prefix)
        }
        out.writeNat(TastyVersionTarget.MAJOR)
        out.writeNat(TastyVersionTarget.MINOR)
        out.writeNat(TastyVersionTarget.EXPERIMENTAL)
        val tooling = TastyVersionTarget.TOOLING.toByteArray(Charsets.UTF_8)
        out.writeNat(tooling.size)
        out.writeBytes(tooling, tooling.size)
        out.writeBytes(uuid, uuid.size)
        out.writeNat(nameTable.size)
        out.writeBytes(nameTable, nameTable.size)
        for (section in sections) {
            out.writeNat(section.nameRef)
            out.writeNat(section.bytes.size)
            out.writeBytes(section.bytes, section.bytes.size)
        }
        return out.bytes().copyOf(out.length())
    }
}
