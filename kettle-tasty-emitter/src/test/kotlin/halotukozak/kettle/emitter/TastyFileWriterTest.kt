package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyHash
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.emitter.pickle.TastyVersionTarget
import halotukozak.kettle.emitter.support.TastyDump
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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
            withClue("reference compile failed:\n" + result.output) { result.success.shouldBeTrue() }
            referenceTasty = Files.readAllBytes(out.resolve("kettle/ref/Foo.tasty"))
        }
    }

    private val asts = byteArrayOf(1, 2, 3, 4, 5)

    @Test
    fun `assembled file carries the pinned version, tooling string and an ASTs section followed by a zero-length padding section`() {
        val names = NameTableWriter()
        val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts))

        layout.majorVersion shouldEqual TastyVersionTarget.MAJOR
        layout.minorVersion shouldEqual TastyVersionTarget.MINOR
        layout.experimentalVersion shouldEqual TastyVersionTarget.EXPERIMENTAL
        layout.toolingVersion shouldEqual TastyVersionTarget.TOOLING
        layout.sectionNames shouldEqual listOf("ASTs", "KettlePadding")
        layout.section("KettlePadding").shouldNotBeNull().byteLength shouldEqual 0
        // `names` is mutated by assemble (the padding name is interned into it), so the name table
        // embedded in the file is the POST-assembly one — compare against names.toByteArray() taken now.
        layout.nameTableBytes.toList() shouldEqual names.toByteArray().toList()
        layout
            .section("ASTs")
            .shouldNotBeNull()
            .bytes
            .toList() shouldEqual asts.toList()
    }

    @Test
    fun `a Scala 2 erasure file carries an Attributes section holding SCALA2STANDARDLIBRARYattr between ASTs and padding`() {
        val names = NameTableWriter()
        val uuid = TastyFileWriter.uuidBytes(names, asts, scala2Erasure = true)
        val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts, scala2Erasure = true))

        layout.sectionNames shouldEqual listOf("ASTs", "Attributes", "KettlePadding")
        layout
            .section("Attributes")
            .shouldNotBeNull()
            .bytes
            .toList() shouldEqual listOf<Byte>(1)
        layout.uuid.mostSignificantBits shouldEqual
            (TastyHash.pjwHash64(names.toByteArray()) xor TastyHash.pjwHash64(asts))
        layout.uuid.leastSignificantBits shouldEqual
            (TastyHash.pjwHash64(byteArrayOf(1)) xor TastyHash.pjwHash64(ByteArray(0)))
        uuid.toList() shouldEqual
            TastyFileWriter.uuidBytes(names, asts, scala2Erasure = true).toList()
    }

    @Test
    fun `the file starts with the TASTY magic`() {
        val file = TastyFileWriter.assemble(NameTableWriter(), asts)
        file.take(4).map { it.toInt() and 0xFF } shouldEqual listOf(0x5C, 0xA1, 0xAB, 0x1F)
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
        layout.uuid.mostSignificantBits shouldEqual expectedHigh
        withClue("the low half is the xor over the single zero-length padding section") {
            layout.uuid.leastSignificantBits shouldEqual TastyHash.pjwHash64(ByteArray(0))
        }

        val headerEnd = TastyDump.headerByteLength(file)
        file.copyOfRange(headerEnd - 16, headerEnd).toList() shouldEqual uuid.toList()
    }

    @Test
    fun `Kettle's UUID algorithm is scalac's own, proven against real compiler output`() {
        val layout = TastyDump.parse(referenceTasty)
        val astsSection = layout.section("ASTs").shouldNotBeNull().bytes
        val others = layout.sections.filter { it.name != "ASTs" }.map { it.bytes }

        val high = TastyHash.pjwHash64(layout.nameTableBytes) xor TastyHash.pjwHash64(astsSection)
        var low = 0L
        others.forEach { low = low xor TastyHash.pjwHash64(it) }

        high shouldEqual layout.uuid.mostSignificantBits
        low shouldEqual layout.uuid.leastSignificantBits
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

        withClue("the file must end on writeNat(0)'s single 0x80 byte") {
            (file.last().toInt() and 0xFF) shouldEqual 0x80
        }

        val layout = TastyDump.parse(file)
        withClue("framing changed, ASTs content did not — the ABSTRACT tag is still the ASTs section's last byte") {
            (
                layout
                    .section("ASTs")
                    .shouldNotBeNull()
                    .bytes
                    .last()
                    .toInt() and 0xFF
            ) shouldEqual 0x09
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
        ["ASTs", "Positions", "Comments", "Attributes"] shouldNotContain NameTableWriter.PADDING_SECTION_NAME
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

        TastyFileWriter.assemble(names, asts).size shouldBeGreaterThan 0

        names.utf8("com.example.Foo") shouldEqual foo
        names.qualified(NES("com.example.Bar")) shouldEqual bar
        names.signed("doThing", NES("java.lang.String")) shouldEqual method

        val padding = names.utf8(NameTableWriter.PADDING_SECTION_NAME)
        padding shouldBeGreaterThan foo
        padding shouldBeGreaterThan bar
        padding shouldBeGreaterThan method
    }
}
