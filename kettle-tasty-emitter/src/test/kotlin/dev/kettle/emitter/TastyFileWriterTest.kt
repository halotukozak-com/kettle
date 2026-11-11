package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dotty.tools.tasty.TastyHash
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.nio.file.Files

class TastyFileWriterTest {
    companion {
        private lateinit var referenceTasty: ByteArray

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

        layout.majorVersion shouldBe TastyVersionTarget.MAJOR
        layout.minorVersion shouldBe TastyVersionTarget.MINOR
        layout.experimentalVersion shouldBe TastyVersionTarget.EXPERIMENTAL
        layout.toolingVersion shouldBe TastyVersionTarget.TOOLING
        layout.sectionNames shouldBe listOf("ASTs", "KettlePadding")
        withClue("the trailing padding section is zero-length") {
            layout.section("KettlePadding")!!.byteLength shouldBe 0
        }
        // `names` is mutated by assemble (the padding name is interned into it), so the name table
        // embedded in the file is the POST-assembly one — compare against names.toByteArray() taken now.
        layout.nameTableBytes shouldBe names.toByteArray()
        layout.section("ASTs")!!.bytes shouldBe asts
    }

    @Test
    fun `the file starts with the TASTY magic`() {
        val file = TastyFileWriter.assemble(NameTableWriter(), asts)
        file.take(4).map { it.toInt() and 0xFF } shouldBe listOf(0x5C, 0xA1, 0xAB, 0x1F)
    }

    @Test
    fun `uuidBytes matches the bytes embedded in the assembled header`() {
        val names = NameTableWriter()
        val uuid = TastyFileWriter.uuidBytes(names, asts)
        uuid shouldHaveSize 16

        val file = TastyFileWriter.assemble(names, asts)
        val layout = TastyDump.parse(file)
        // name table is mutated by uuidBytes/assemble alike (padding name interned); read it after.
        val expectedHigh = TastyHash.pjwHash64(names.toByteArray()) xor TastyHash.pjwHash64(asts)
        layout.uuid.mostSignificantBits shouldBe expectedHigh
        withClue("the low half is the xor over the single zero-length padding section") {
            layout.uuid.leastSignificantBits shouldBe TastyHash.pjwHash64(ByteArray(0))
        }

        val headerEnd = TastyDump.headerByteLength(file)
        withClue("uuidBytes drifted from the header") { file.copyOfRange(headerEnd - 16, headerEnd) shouldBe uuid }
    }

    @Test
    fun `Kettle's UUID algorithm is scalac's own, proven against real compiler output`() {
        val layout = TastyDump.parse(referenceTasty)
        val astsSection = layout.section("ASTs")!!.bytes
        val others = layout.sections.filter { it.name != "ASTs" }.map { it.bytes }

        val high = TastyHash.pjwHash64(layout.nameTableBytes) xor TastyHash.pjwHash64(astsSection)
        var low = 0L
        others.forEach { low = low xor TastyHash.pjwHash64(it) }

        withClue("high half of the UUID is nameTable xor ASTs") { high shouldBe layout.uuid.mostSignificantBits }
        withClue("low half is the xor of all other sections") { low shouldBe layout.uuid.leastSignificantBits }
    }

    /**
     * The exact hazard: dotc's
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

        withClue("the file must end on writeNat(0)'s single 0x80 byte") { (file.last().toInt() and 0xFF) shouldBe 0x80 }

        val layout = TastyDump.parse(file)
        withClue("framing changed, ASTs content did not — the ABSTRACT tag is still the ASTs section's last byte") {
            (layout.section("ASTs").shouldNotBeNull().bytes.last().toInt() and 0xFF) shouldBe 0x09
        }
    }

    /**
     * `dotty/tools/tasty/TastyFormat.scala:394-397` declares exactly four
     * standard section names. dotc registers a real `PositionsSectionUnpickler` for `"Positions"`;
     * handing it a zero-length reader would move the crash rather than remove it. An UNRECOGNISED name
     * is recorded by `TastyUnpickler.loadSections` and never parsed — which is what we need.
     */
    @Test
    fun `the trailing section's name is not one of dotc's four standard section names`() {
        withClue(
            "PADDING_SECTION_NAME must not collide with a standard section name",
        ) {
            ["ASTs", "Positions", "Comments", "Attributes"] shouldNotContain NameTableWriter.PADDING_SECTION_NAME
        }
    }

    /**
     * The padding name is interned at assemble time, at the LAST name-table
     * index — never in `NameTableWriter.init` (which would shift every subsequent index by one and
     * churn `ClassPickler`'s golden name table).
     */
    @Test
    fun `interning the padding name shifts no pre-existing name-table index`() {
        val names = NameTableWriter()
        val foo = names.utf8("com.example.Foo")
        val bar = names.qualified(NES("com.example.Bar"))
        val method = names.signed("doThing", NES("java.lang.String"))

        TastyFileWriter.assemble(names, asts)

        names.utf8("com.example.Foo") shouldBe foo
        names.qualified(NES("com.example.Bar")) shouldBe bar
        names.signed("doThing", NES("java.lang.String")) shouldBe method

        val padding = names.utf8(NameTableWriter.PADDING_SECTION_NAME)
        withClue("the padding name must land AFTER every pre-existing name") {
            padding shouldBeGreaterThan foo
            padding shouldBeGreaterThan bar
            padding shouldBeGreaterThan method
        }
    }
}
