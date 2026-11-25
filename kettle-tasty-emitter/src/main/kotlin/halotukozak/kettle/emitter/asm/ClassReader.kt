package halotukozak.kettle.emitter.asm

import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.breakable
import halotukozak.kettle.util.toNonEmpty
import org.objectweb.asm.Attribute
import org.objectweb.asm.ClassReader as ASMClassReader

internal open class ClassReader(internal val underlying: ASMClassReader) {
    internal constructor(classFile: ByteArray) : this(ASMClassReader(classFile))

    internal val header: Int
        get() = underlying.header

    internal val maxStringLength: Int
        get() = underlying.maxStringLength

    internal val access: AccessFlag
        get() = AccessFlag(underlying.access)

    internal val className: JvmInternalName
        get() = JvmInternalName(underlying.className)

    internal val superName: JvmInternalName
        get() = JvmInternalName(underlying.superName)

    internal val interfaces: List<JvmInternalName>
        get() = underlying.interfaces.map(::JvmInternalName)

    internal fun accept(classVisitor: ClassVisitor, parsingOptions: ParsingOptions = ParsingOptions.NONE): Unit =
        underlying.accept(classVisitor.asInboundVisitor(), parsingOptions.underlying)

    internal fun accept(
        classVisitor: ClassVisitor,
        attributePrototypes: Array<Attribute>,
        parsingOptions: ParsingOptions = ParsingOptions.NONE,
    ) = underlying.accept(classVisitor.asInboundVisitor(), attributePrototypes, parsingOptions.underlying)

    internal val itemCount: Int
        get() = underlying.itemCount

    internal fun getItem(constantPoolEntryIndex: Int): Int = underlying.getItem(constantPoolEntryIndex)

    internal fun readByte(offset: Int): Int = underlying.readByte(offset)

    internal fun readBytes(offset: Int, length: Int): ByteArray = underlying.readBytes(offset, length)

    internal open fun readUnsignedShort(offset: Int): Int = underlying.readUnsignedShort(offset)

    internal fun readShort(offset: Int): Short = underlying.readShort(offset)

    internal fun readInt(offset: Int): Int = underlying.readInt(offset)

    internal fun readLong(offset: Int): Long = underlying.readLong(offset)

    internal open fun readUTF8(offset: Int, charBuffer: CharArray): String? = underlying.readUTF8(offset, charBuffer)

    internal fun readUtf(constantPoolEntryIndex: Int, charBuffer: CharArray): String =
        underlying.readUTF8(constantPoolEntryIndex, charBuffer)

    internal fun readClass(offset: Int, charBuffer: CharArray): String? = underlying.readClass(offset, charBuffer)

    internal fun readModule(offset: Int, charBuffer: CharArray): String? = underlying.readModule(offset, charBuffer)

    internal fun readPackage(offset: Int, charBuffer: CharArray): String? = underlying.readPackage(offset, charBuffer)

    internal open fun readConst(constantPoolEntryIndex: Int, charBuffer: CharArray): Any? =
        underlying.readConst(constantPoolEntryIndex, charBuffer)

    internal fun visit(
        onField: context(BreakContext) (
            access: AccessFlag,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) -> Unit = { _, _, _ -> },
        onMethod: context(BreakContext) (
            access: AccessFlag,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) -> Unit = { _, _, _ -> },
        onPermittedSubclass: context(BreakContext) (permittedSubclassName: NonEmptyString) -> Unit = { _ -> },
        parsingOptions: ParsingOptions = SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
    ): Unit = breakable {
        accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitField(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    onField(access, name, descriptor)
                    return null
                }

                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    onMethod(access, name, descriptor)
                    return null
                }

                override fun visitPermittedSubclass(permittedSubclass: NonEmptyString) {
                    onPermittedSubclass(permittedSubclass)
                }
            },
            parsingOptions,
        )
    }
}

@JvmInline
internal value class ParsingOptions(internal val underlying: Int) {
    internal infix fun or(other: ParsingOptions): ParsingOptions = ParsingOptions(underlying or other.underlying)

    internal companion object {
        internal val NONE = ParsingOptions(0)

        internal val SKIP_CODE: ParsingOptions = ParsingOptions(ASMClassReader.SKIP_CODE)
        internal val SKIP_DEBUG: ParsingOptions = ParsingOptions(ASMClassReader.SKIP_DEBUG)
        internal val SKIP_FRAMES: ParsingOptions = ParsingOptions(ASMClassReader.SKIP_FRAMES)
        internal val EXPAND_FRAMES: ParsingOptions = ParsingOptions(ASMClassReader.EXPAND_FRAMES)
    }
}
