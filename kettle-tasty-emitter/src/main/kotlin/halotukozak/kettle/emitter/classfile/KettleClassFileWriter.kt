package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replace
import java.io.ByteArrayOutputStream

/**
 * Writes a minimal, valid JVM class file for a Scala-shaped name that no Kotlin compiler will produce.
 *
 * Needed because Kotlin's bytecode naming and Scala 3's do not line up:
 *  - Kotlin `object Solo`      -> `Solo.class` with an `INSTANCE` field, never `Solo$.class`
 *  - Kotlin top-level in Tops.kt -> `TopsKt.class`, never `Tops$package.class` / `Tops$package$.class`
 * Scala 3 resolves `kettle.emitted.Solo` by finding `Solo.class`, reading its `TASTY` attribute, and
 * unpickling the sibling `Solo.tasty` -- measured directly: without the attribute the `.tasty` is silently
 * ignored. So every name the emitted TASTY declares needs a class file to hang that attribute on.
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
    fun emptyClass(internalName: NonEmptyString): ByteArray {
        require(!internalName.contains('.')) {
            "internal name must be slash-separated, got '$internalName'"
        }
        return with(ByteArrayOutputStream(128)) {
            writeInt(MAGIC)
            writeShort(0) // minor version
            writeShort(MAJOR_VERSION)
            writeShort(5) // constant_pool_count = entries + 1
            writeUtf8(internalName.toString()) // #1
            writeClassRef(1) // #2
            writeUtf8(OBJECT_INTERNAL_NAME) // #3
            writeClassRef(3) // #4
            writeShort(ACC_PUBLIC_SUPER)
            writeShort(2) // this_class  -> #2
            writeShort(4) // super_class -> #4
            writeShort(0) // interfaces_count
            writeShort(0) // fields_count
            writeShort(0) // methods_count
            writeShort(0) // attributes_count
            toByteArray()
        }
    }

    /** Convenience: `("kettle.emitted", "Solo$")` -> `kettle/emitted/Solo$`. */
    fun internalName(packageName: NonEmptyString?, simpleName: NonEmptyString): NonEmptyString =
        if (packageName == null) simpleName else packageName.replace('.', '/') + "/" + simpleName

    fun jvmInternalName(packageName: NonEmptyString?, simpleName: NonEmptyString): JvmInternalName =
        JvmInternalName(internalName(packageName, simpleName).toString())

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

internal fun ByteArrayOutputStream.writeShort(value: Int) {
    write((value ushr 8) and 0xFF)
    write(value and 0xFF)
}

internal fun ByteArrayOutputStream.writeInt(value: Int) {
    write((value ushr 24) and 0xFF)
    write((value ushr 16) and 0xFF)
    write((value ushr 8) and 0xFF)
    write(value and 0xFF)
}
