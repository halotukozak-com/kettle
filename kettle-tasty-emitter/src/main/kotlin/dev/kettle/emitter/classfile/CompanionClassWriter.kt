package dev.kettle.emitter.classfile

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * Adds the two class-file attributes that make a sibling `.tasty` visible to scalac.
 *
 * Measured during planning: without `TASTY` + `Scala`, scalac parses the class as a plain Java class
 * and never opens the `.tasty` at all — a .tasty declaring a completely different class still
 * "compiles fine" because it is simply ignored. With them, scalac unpickles the .tasty and a mismatch
 * surfaces immediately. This writer is therefore load-bearing, not cosmetic.
 *
 * Real scalac output for `class Foo` carries: SourceFile, TASTY (16 bytes = the .tasty header UUID),
 * Scala (0 bytes).
 */
object CompanionClassWriter {
    private const val CONSTANT_UTF8 = 1
    private const val CONSTANT_LONG = 5
    private const val CONSTANT_DOUBLE = 6

    /** Constant-pool tag -> fixed payload size in bytes (UTF8 is variable and handled separately). */
    private val FIXED_SIZE = mapOf(
        3 to 4,
        4 to 4,
        5 to 8,
        6 to 8,
        7 to 2,
        8 to 2,
        9 to 4,
        10 to 4,
        11 to 4,
        12 to 4,
        15 to 3,
        16 to 2,
        17 to 4,
        18 to 4,
        19 to 2,
        20 to 2,
    )

    /**
     * Returns [classBytes] with `TASTY` (payload [uuid16]) and `Scala` (empty) class attributes added.
     * [uuid16] must be exactly the 16 UUID bytes from the matching `.tasty` header — see
     * `TastyFileWriter.uuidBytes`.
     */
    fun addTastyAttributes(classBytes: ByteArray, uuid16: ByteArray): ByteArray {
        require(uuid16.size == 16) { "TASTY attribute payload must be exactly 16 bytes, got ${uuid16.size}" }
        val buffer = ByteBuffer.wrap(classBytes)
        require(buffer.int == -0x35014542) { "not a class file (bad magic)" } // 0xCAFEBABE
        buffer.short // minor
        buffer.short // major

        val constantPoolCount = buffer.short.toInt() and 0xFFFF
        var entry = 1
        while (entry < constantPoolCount) {
            val tag = buffer.get().toInt() and 0xFF
            when (tag) {
                CONSTANT_UTF8 -> {
                    val length = buffer.short.toInt() and 0xFFFF
                    buffer.position(buffer.position() + length)
                }

                else -> {
                    val size = FIXED_SIZE[tag] ?: error("unsupported constant pool tag $tag")
                    buffer.position(buffer.position() + size)
                }
            }
            entry += if (tag == CONSTANT_LONG || tag == CONSTANT_DOUBLE) 2 else 1
        }
        val constantPoolEnd = buffer.position()

        buffer.position(buffer.position() + 6) // access_flags, this_class, super_class
        val interfaceCount = buffer.short.toInt() and 0xFFFF
        buffer.position(buffer.position() + 2 * interfaceCount)
        repeat(2) {
            // fields, then methods — identical layout
            val count = buffer.short.toInt() and 0xFFFF
            repeat(count) {
                buffer.position(buffer.position() + 6) // access_flags, name_index, descriptor_index
                val attributeCount = buffer.short.toInt() and 0xFFFF
                repeat(attributeCount) {
                    buffer.short // attribute_name_index
                    val length = buffer.int
                    buffer.position(buffer.position() + length)
                }
            }
        }
        val classAttributesCountOffset = buffer.position()
        val classAttributeCount = buffer.short.toInt() and 0xFFFF

        val tastyNameIndex = constantPoolCount
        val scalaNameIndex = constantPoolCount + 1

        return with(ByteArrayOutputStream(classBytes.size + 64)) {
            write(classBytes, 0, 8) // magic + version
            writeShort(constantPoolCount + 2) // grown constant pool
            write(classBytes, 10, constantPoolEnd - 10) // existing constant pool entries
            writeUtf8Constant("TASTY")
            writeUtf8Constant("Scala")
            write(classBytes, constantPoolEnd, classAttributesCountOffset - constantPoolEnd)
            writeShort(classAttributeCount + 2) // grown class attribute count
            write(
                classBytes,
                classAttributesCountOffset + 2,
                classBytes.size - (classAttributesCountOffset + 2),
            )
            writeShort(tastyNameIndex)
            writeInt(16)
            write(uuid16, 0, 16)
            writeShort(scalaNameIndex)
            writeInt(0)
            toByteArray()
        }
    }

    private fun ByteArrayOutputStream.writeShort(value: Int) {
        write((value ushr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        write((value ushr 24) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeUtf8Constant(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        write(CONSTANT_UTF8)
        writeShort(bytes.size)
        write(bytes, 0, bytes.size)
    }
}
