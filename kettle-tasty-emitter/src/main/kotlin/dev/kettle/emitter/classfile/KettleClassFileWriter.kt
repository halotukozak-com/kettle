package dev.kettle.emitter.classfile

import java.io.ByteArrayOutputStream

/**
 * Writes a minimal, valid JVM class file for a Scala-shaped name that no Kotlin compiler will produce.
 *
 * Needed because Kotlin's bytecode naming and Scala 3's do not line up:
 *  - Kotlin `object Solo`      -> `Solo.class` with an `INSTANCE` field, never `Solo$.class`
 *  - Kotlin top-level in Tops.kt -> `TopsKt.class`, never `Tops$package.class` / `Tops$package$.class`
 * Scala 3 resolves `kettle.emitted.Solo` by finding `Solo.class`, reading its `TASTY` attribute, and
 * unpickling the sibling `Solo.tasty` (02-02 ground truth: without the attribute the `.tasty` is silently
 * ignored). So every name the emitted TASTY declares needs a class file to hang that attribute on.
 *
 * The produced class is deliberately empty — public, extends `java.lang.Object`, no fields, no methods,
 * no attributes. Scala 3 takes the entire signature from the `.tasty`; the class file is only the carrier.
 * Pair with [CompanionClassWriter.addTastyAttributes] to attach `TASTY` + `Scala`.
 *
 * Constant pool emitted (exactly four entries, both tags handled by [CompanionClassWriter]'s walk):
 *   1 Utf8  <internalName>
 *   2 Class -> 1
 *   3 Utf8  java/lang/Object
 *   4 Class -> 3
 */
object KettleClassFileWriter {
    private const val MAGIC = 0xCAFEBABE.toInt()
    private const val MAJOR_VERSION = 52 // Java 8 — universally accepted by every JVM/scalac in scope
    private const val CONSTANT_UTF8 = 1
    private const val CONSTANT_CLASS = 7
    private const val ACC_PUBLIC_SUPER = 0x0021
    private const val OBJECT_INTERNAL_NAME = "java/lang/Object"

    /**
     * @param internalName JVM internal name, slash-separated, e.g. `kettle/emitted/Solo$`.
     */
    fun emptyClass(internalName: String): ByteArray {
        require(internalName.isNotBlank()) { "internal name must not be blank" }
        require(!internalName.contains('.')) {
            "internal name must be slash-separated, got '$internalName'"
        }
        val out = ByteArrayOutputStream(128)
        out.writeInt(MAGIC)
        out.writeShort(0) // minor version
        out.writeShort(MAJOR_VERSION)
        out.writeShort(5) // constant_pool_count = entries + 1
        out.writeUtf8(internalName) // #1
        out.writeClassRef(1) // #2
        out.writeUtf8(OBJECT_INTERNAL_NAME) // #3
        out.writeClassRef(3) // #4
        out.writeShort(ACC_PUBLIC_SUPER)
        out.writeShort(2) // this_class  -> #2
        out.writeShort(4) // super_class -> #4
        out.writeShort(0) // interfaces_count
        out.writeShort(0) // fields_count
        out.writeShort(0) // methods_count
        out.writeShort(0) // attributes_count
        return out.toByteArray()
    }

    /** Convenience: `("kettle.emitted", "Solo$")` -> `kettle/emitted/Solo$`. */
    fun internalName(packageName: String, simpleName: String): String = if (packageName.isEmpty()) {
        simpleName
    } else {
        packageName.replace('.', '/') +
            "/" +
            simpleName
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

    private fun ByteArrayOutputStream.writeUtf8(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        write(CONSTANT_UTF8)
        writeShort(bytes.size)
        write(bytes, 0, bytes.size)
    }

    private fun ByteArrayOutputStream.writeClassRef(nameIndex: Int) {
        write(CONSTANT_CLASS)
        writeShort(nameIndex)
    }
}
