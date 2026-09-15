package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyHash
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.nio.file.Files

class TastyFileWriterTest {
    companion object {
        private lateinit var referenceTasty: ByteArray

        @JvmStatic
        @BeforeAll
        fun compileReference() {
            val out = Files.createTempDirectory("kettle-filewriter-ref")
            val result = ScalaOracle.compile(mapOf("Foo.scala" to "package kettle.ref\n\nclass Foo\n"), out)
            check(result.success) { "reference compile failed:\n" + result.output }
            referenceTasty = Files.readAllBytes(out.resolve("kettle/ref/Foo.tasty"))
        }
    }

    private val asts = byteArrayOf(1, 2, 3, 4, 5)

    @Test
    fun `assembled file carries the pinned version, tooling string and an ASTs section followed by a zero-length padding section`() {
        val names = NameTableWriter()
        val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts))

        assertEquals(TastyVersionTarget.MAJOR, layout.majorVersion)
        assertEquals(TastyVersionTarget.MINOR, layout.minorVersion)
        assertEquals(TastyVersionTarget.EXPERIMENTAL, layout.experimentalVersion)
        assertEquals(TastyVersionTarget.TOOLING, layout.toolingVersion)
        assertEquals(listOf("ASTs", "KettlePadding"), layout.sectionNames)
        assertEquals(0, layout.section("KettlePadding")!!.byteLength, "the trailing padding section is zero-length")
        // `names` is mutated by assemble (the padding name is interned into it), so the name table
        // embedded in the file is the POST-assembly one — compare against names.toByteArray() taken now.
        assertArrayEquals(names.toByteArray(), layout.nameTableBytes)
        assertArrayEquals(asts, layout.section("ASTs")!!.bytes)
    }

    @Test
    fun `the file starts with the TASTY magic`() {
        val file = TastyFileWriter.assemble(NameTableWriter(), asts)
        assertEquals(listOf(0x5C, 0xA1, 0xAB, 0x1F), file.take(4).map { it.toInt() and 0xFF })
    }

    @Test
    fun `uuidBytes matches the bytes embedded in the assembled header`() {
        val names = NameTableWriter()
        val uuid = TastyFileWriter.uuidBytes(names, asts)
        assertEquals(16, uuid.size)

        val file = TastyFileWriter.assemble(names, asts)
        val layout = TastyDump.parse(file)
        // name table is mutated by uuidBytes/assemble alike (padding name interned); read it after.
        val expectedHigh = TastyHash.pjwHash64(names.toByteArray()) xor TastyHash.pjwHash64(asts)
        assertEquals(expectedHigh, layout.uuid.mostSignificantBits)
        assertEquals(
            TastyHash.pjwHash64(ByteArray(0)),
            layout.uuid.leastSignificantBits,
            "the low half is the xor over the single zero-length padding section",
        )

        val headerEnd = TastyDump.headerByteLength(file)
        assertArrayEquals(uuid, file.copyOfRange(headerEnd - 16, headerEnd), "uuidBytes drifted from the header")
    }

    @Test
    fun `Kettle's UUID algorithm is scalac's own, proven against real compiler output`() {
        val layout = TastyDump.parse(referenceTasty)
        val astsSection = layout.section("ASTs")!!.bytes
        val others = layout.sections.filter { it.name != "ASTs" }.map { it.bytes }

        val high = TastyHash.pjwHash64(layout.nameTableBytes) xor TastyHash.pjwHash64(astsSection)
        var low = 0L
        others.forEach { low = low xor TastyHash.pjwHash64(it) }

        assertEquals(layout.uuid.mostSignificantBits, high, "high half of the UUID is nameTable xor ASTs")
        assertEquals(layout.uuid.leastSignificantBits, low, "low half is the xor of all other sections")
    }

    /**
     * Phase 30 / CORRUPT-01. The exact hazard from `30-RESEARCH.md`: dotc's
     * `TreeUnpickler.readModifiers` (`TreeUnpickler.scala:734`) consumes the `ABSTRACT` tag byte
     * (`0x09`) then peeks one more byte unconditionally. If that byte is the file's literal last byte,
     * the peek reads past physical EOF -> `ArrayIndexOutOfBoundsException: Index N out of bounds for
     * length N`. The trailing zero-length section makes the file's last byte `0x80` (the single byte
     * `TastyBuffer.writeNat(0)` emits) instead, while the ASTs section's own content is untouched.
     */
    @Test
    fun `the assembled file never ends on a pickled modifier byte`() {
        val astsEndingOnAbstract = byteArrayOf(1, 2, 3, 0x09)
        val file = TastyFileWriter.assemble(NameTableWriter(), astsEndingOnAbstract)

        assertEquals(0x80, file.last().toInt() and 0xFF, "the file must end on writeNat(0)'s single 0x80 byte")

        val layout = TastyDump.parse(file)
        assertEquals(
            0x09,
            layout
                .section("ASTs")!!
                .bytes
                .last()
                .toInt() and 0xFF,
            "framing changed, ASTs content did not — the ABSTRACT tag is still the ASTs section's last byte",
        )
    }

    /**
     * Phase 30 / CORRUPT-01. `dotty/tools/tasty/TastyFormat.scala:394-397` declares exactly four
     * standard section names. dotc registers a real `PositionsSectionUnpickler` for `"Positions"`;
     * handing it a zero-length reader would move the crash rather than remove it. An UNRECOGNISED name
     * is recorded by `TastyUnpickler.loadSections` and never parsed — which is what we need.
     */
    @Test
    fun `the trailing section's name is not one of dotc's four standard section names`() {
        assertTrue(
            NameTableWriter.PADDING_SECTION_NAME !in setOf("ASTs", "Positions", "Comments", "Attributes"),
            "PADDING_SECTION_NAME must not collide with a standard section name, was: " +
                NameTableWriter.PADDING_SECTION_NAME,
        )
    }

    /**
     * Phase 30 / CORRUPT-01. The padding name is interned at assemble time, at the LAST name-table
     * index — never in `NameTableWriter.init` (which would shift every subsequent index by one and
     * churn `ClassPickler`'s golden name table).
     */
    @Test
    fun `interning the padding name shifts no pre-existing name-table index`() {
        val names = NameTableWriter()
        val foo = names.utf8("com.example.Foo")
        val bar = names.qualified("com.example.Bar")
        val method = names.signed("doThing", "java.lang.String")

        TastyFileWriter.assemble(names, asts)

        assertEquals(foo, names.utf8("com.example.Foo"))
        assertEquals(bar, names.qualified("com.example.Bar"))
        assertEquals(method, names.signed("doThing", "java.lang.String"))

        val padding = names.utf8(NameTableWriter.PADDING_SECTION_NAME)
        assertTrue(
            padding > foo && padding > bar && padding > method,
            "the padding name must land AFTER every pre-existing name (padding=$padding, " +
                "foo=$foo, bar=$bar, method=$method)",
        )
    }
}
