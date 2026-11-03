package dev.kettle.emitter

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.ByteBuffer

/**
 * [KettleClassFileWriter] produces the minimal carrier class file that
 * [CompanionClassWriter.addTastyAttributes] then attributes with `TASTY` + `Scala`.
 */
class KettleClassFileWriterTest {
    private fun utf8At(buffer: ByteBuffer, constantIndex: Int): String {
        // Constant pool is 1-indexed and starts right after the 10-byte header (magic+minor+major+count).
        buffer.position(10)
        var index = 1
        while (true) {
            val tag = buffer.get().toInt() and 0xFF
            if (tag == 1) {
                val length = buffer.short.toInt() and 0xFFFF
                val bytes = ByteArray(length)
                buffer.get(bytes)
                if (index == constantIndex) return String(bytes, Charsets.UTF_8)
            } else if (tag == 7) {
                buffer.short // name index
            } else {
                error("unexpected tag $tag in test fixture")
            }
            index++
        }
    }

    @Test
    fun `emptyClass returns bytes with the correct magic, major version, this_class and super_class`() {
        val bytes = KettleClassFileWriter.emptyClass(Name($$"kettle/emitted/Solo$"))
        val buffer = ByteBuffer.wrap(bytes)
        assertEquals(-0x35014542, buffer.int) // 0xCAFEBABE
        buffer.short // minor
        assertEquals(52, buffer.short.toInt() and 0xFFFF)

        val constantPoolCount = buffer.short.toInt() and 0xFFFF
        assertEquals(5, constantPoolCount)

        // Skip past the constant pool to read access_flags/this_class/super_class.
        buffer.position(10)
        repeat(4) {
            val tag = buffer.get().toInt() and 0xFF
            if (tag == 1) {
                val length = buffer.short.toInt() and 0xFFFF
                buffer.position(buffer.position() + length)
            } else {
                buffer.short
            }
        }
        buffer.short // access_flags
        val thisClass = buffer.short.toInt() and 0xFFFF
        val superClass = buffer.short.toInt() and 0xFFFF
        assertEquals(2, thisClass)
        assertEquals(4, superClass)

        assertEquals($$"kettle/emitted/Solo$", utf8At(ByteBuffer.wrap(bytes), 1))
        assertEquals("java/lang/Object", utf8At(ByteBuffer.wrap(bytes), 3))
    }

    @Test
    fun `emptyClass accepts a name containing a dollar sign and a name with no package`() {
        assertTrue(KettleClassFileWriter.emptyClass(Name($$"kettle/emitted/Tops$package$")).isNotEmpty())
        assertTrue(KettleClassFileWriter.emptyClass(Name("NoPackage")).isNotEmpty())
    }

    @Test
    fun `emptyClass rejects a dotted name`() {
        assertThrows(IllegalArgumentException::class.java) {
            KettleClassFileWriter.emptyClass(Name("kettle.emitted.Solo"))
        }
    }

    @Test
    fun `CompanionClassWriter can attribute an emptyClass output with TASTY and Scala`() {
        val bytes = KettleClassFileWriter.emptyClass(Name($$"kettle/emitted/Solo$"))
        val uuid = ByteArray(16) { it.toByte() }
        val result = CompanionClassWriter.addTastyAttributes(bytes, uuid)
        val text = String(result, Charsets.ISO_8859_1)
        assertTrue(text.contains("TASTY"))
        assertTrue(text.contains("Scala"))
    }

    @Test
    fun `internalName joins package and simple name with slashes, or returns the bare name`() {
        assertEquals(
            Name($$"kettle/emitted/Solo$"),
            KettleClassFileWriter.internalName(Name("kettle.emitted"), Name($$"Solo$")),
        )
        assertEquals(Name("Solo"), KettleClassFileWriter.internalName(null, Name("Solo")))
    }
}
