package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.fail
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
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
                if (index == constantIndex) return bytes.toString(Charsets.UTF_8)
            } else if (tag == 7) {
                buffer.short // name index
            } else {
                fail("unexpected tag $tag in test fixture")
            }
            index++
        }
    }

    @Test
    fun `emptyClass returns bytes with the correct magic, major version, this_class and super_class`() {
        val bytes = KettleClassFileWriter.emptyClass(JvmInternalName("kettle/emitted/Solo$"))
        val buffer = ByteBuffer.wrap(bytes)
        buffer.int shouldEqual -0x35014542 // 0xCAFEBABE
        buffer.short // minor
        (buffer.short.toInt() and 0xFFFF) shouldEqual 52

        val constantPoolCount = buffer.short.toInt() and 0xFFFF
        constantPoolCount shouldEqual 5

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
        thisClass shouldEqual 2
        superClass shouldEqual 4

        utf8At(ByteBuffer.wrap(bytes), 1) shouldEqual "kettle/emitted/Solo$"
        utf8At(ByteBuffer.wrap(bytes), 3) shouldEqual "java/lang/Object"
    }

    @Test
    fun `emptyClass accepts a name containing a dollar sign and a name with no package`() {
        KettleClassFileWriter.emptyClass(JvmInternalName($$"kettle/emitted/Tops$package$")).shouldNotBeEmpty()
        KettleClassFileWriter.emptyClass(JvmInternalName("NoPackage")).shouldNotBeEmpty()
    }

    @Test
    fun `emptyClass rejects a dotted name`() {
        shouldThrow<IllegalArgumentException> {
            KettleClassFileWriter.emptyClass(JvmInternalName("kettle.emitted.Solo"))
        }
    }

    @Test
    fun `CompanionClassWriter can attribute an emptyClass output with TASTY and Scala`() {
        val bytes = KettleClassFileWriter.emptyClass(JvmInternalName("kettle/emitted/Solo$"))
        val uuid = ByteArray(16) { it.toByte() }
        val result = CompanionClassWriter.addTastyAttributes(bytes, uuid)
        val text = result.toString(Charsets.ISO_8859_1)
        text shouldContain "TASTY"
        text shouldContain "Scala"
    }

    @Test
    fun `internalName joins package and simple name with slashes, or returns the bare name`() {
        KettleClassFileWriter.internalName(NES("kettle.emitted"), NES("Solo$")) shouldEqual
            JvmInternalName("kettle/emitted/Solo$")
        KettleClassFileWriter.internalName(null, NES("Solo")) shouldEqual JvmInternalName("Solo")
    }
}
