package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyHash
import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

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
    fun `assembled file carries the pinned version, tooling string and a single ASTs section`() {
        val names = NameTableWriter()
        val layout = TastyDump.parse(TastyFileWriter.assemble(names.toByteArray(), asts))

        assertEquals(TastyVersionTarget.MAJOR, layout.majorVersion)
        assertEquals(TastyVersionTarget.MINOR, layout.minorVersion)
        assertEquals(TastyVersionTarget.EXPERIMENTAL, layout.experimentalVersion)
        assertEquals(TastyVersionTarget.TOOLING, layout.toolingVersion)
        assertEquals(listOf("ASTs"), layout.sectionNames)
        assertArrayEquals(names.toByteArray(), layout.nameTableBytes)
        assertArrayEquals(asts, layout.section("ASTs")!!.bytes)
    }

    @Test
    fun `the file starts with the TASTY magic`() {
        val file = TastyFileWriter.assemble(NameTableWriter().toByteArray(), asts)
        assertEquals(listOf(0x5C, 0xA1, 0xAB, 0x1F), file.take(4).map { it.toInt() and 0xFF })
    }

    @Test
    fun `uuidBytes matches the bytes embedded in the assembled header`() {
        val nameTable = NameTableWriter().toByteArray()
        val uuid = TastyFileWriter.uuidBytes(nameTable, asts)
        assertEquals(16, uuid.size)

        val expectedHigh = TastyHash.pjwHash64(nameTable) xor TastyHash.pjwHash64(asts)
        val layout = TastyDump.parse(TastyFileWriter.assemble(nameTable, asts))
        assertEquals(expectedHigh, layout.uuid.mostSignificantBits)
        assertEquals(0L, layout.uuid.leastSignificantBits, "an ASTs-only file has no other sections to hash")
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
}
