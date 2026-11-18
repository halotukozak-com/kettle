package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toNonEmpty
import org.objectweb.asm.ModuleVisitor
import org.objectweb.asm.RecordComponentVisitor
import org.objectweb.asm.TypePath
import org.objectweb.asm.ClassVisitor as ASMClassVisitor
import org.objectweb.asm.FieldVisitor as ASMFieldVisitor
import org.objectweb.asm.MethodVisitor as ASMMethodVisitor

open class ClassVisitor(open val underlying: ASMClassVisitor) {
    /**
     * The next visitor to chain to (used by default, un-overridden `open fun visitXxx` bodies below) is
     * [underlying] directly, never [Bridge] below -- `underlying` must stay a real ASM target (the next
     * chained visitor's own, or an empty no-op one), or a default body forwarding through [Bridge] would
     * call straight back into this same wrapper and recurse forever.
     */
    constructor(
        api: APIVersion,
        visitor: ClassVisitor? = null,
    ) : this(object : ASMClassVisitor(api.underlying, visitor?.underlying) {})

    open fun visit(
        version: ClassFileVersion,
        access: AccessFlag,
        name: NonEmptyString,
        signature: String? = null,
        superName: NonEmptyString? = null,
        interfaces: List<NonEmptyString> = emptyList(),
    ) = underlying.visit(
        version.underlying,
        access.underlying,
        name.toString(),
        signature,
        superName?.toString(),
        interfaces.takeIf { it.isNotEmpty() }?.map { it.toString() }?.toTypedArray(),
    )

    @JvmName("visitWithInternalNames")
    fun visit(
        version: ClassFileVersion,
        access: AccessFlag,
        name: JvmInternalName,
        signature: String? = null,
        superName: JvmInternalName? = null,
        interfaces: List<JvmInternalName> = emptyList(),
    ) = visit(
        version,
        access,
        name.toNonEmptyString(),
        signature,
        superName?.toNonEmptyString(),
        interfaces.map { it.toNonEmptyString() },
    )

    open fun visitModule(
        name: NonEmptyString,
        access: AccessFlag,
        version: String? = null,
    ): ModuleVisitor = underlying.visitModule(name.toString(), access.underlying, version)

    open fun visitNestHost(nestHost: NonEmptyString) = underlying.visitNestHost(nestHost.toString())

    open fun visitOuterClass(
        owner: NonEmptyString,
        name: NonEmptyString? = null,
        descriptor: NonEmptyString? = null,
    ) = underlying.visitOuterClass(owner.toString(), name?.toString(), descriptor?.toString())

    open fun visitAnnotation(descriptor: NonEmptyString, visible: Boolean): AnnotationVisitor? =
        underlying.visitAnnotation(descriptor.toString(), visible)?.toKettle()

    open fun visitTypeAnnotation(
        typeRef: Int,
        typePath: TypePath?,
        descriptor: NonEmptyString,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    open fun visitNestMember(nestMember: NonEmptyString) = underlying.visitNestMember(nestMember.toString())

    open fun visitPermittedSubclass(permittedSubclass: NonEmptyString) =
        underlying.visitPermittedSubclass(permittedSubclass.toString())

    open fun visitInnerClass(
        name: NonEmptyString,
        outerName: NonEmptyString? = null,
        innerName: NonEmptyString? = null,
        access: Int,
    ) = underlying.visitInnerClass(name.toString(), outerName?.toString(), innerName?.toString(), access)

    open fun visitRecordComponent(
        name: NonEmptyString,
        descriptor: NonEmptyString,
        signature: String? = null,
    ): RecordComponentVisitor = underlying.visitRecordComponent(name.toString(), descriptor.toString(), signature)

    @IgnorableReturnValue
    open fun visitField(
        access: AccessFlag,
        name: NonEmptyString,
        descriptor: NonEmptyString,
        signature: String? = null,
        value: Any? = null,
    ): FieldVisitor? = underlying
        .visitField(access.underlying, name.toString(), descriptor.toString(), signature, value)
        ?.toKettle()

    open fun visitMethod(
        access: AccessFlag,
        name: NonEmptyString,
        descriptor: NonEmptyString,
        signature: String? = null,
        exceptions: List<NonEmptyString> = emptyList(),
    ): MethodVisitor? = underlying
        .visitMethod(
            access.underlying,
            name.toString(),
            descriptor.toString(),
            signature,
            exceptions.takeIf { it.isNotEmpty() }?.map { it.toString() }?.toTypedArray(),
        )?.toKettle()

    open fun visitEnd() = underlying.visitEnd()

    /**
     * The raw ASM object ASM's real traversal (`ClassReader.accept`) must call into, so that every
     * Kotlin-level `override fun visitXxx` this instance declares actually runs: real ASM calls methods on
     * whatever raw visitor it was handed, never on [underlying] (which [Bridge] itself must never be, see
     * the two-arg constructor above) and never on this Kotlin object directly.
     */
    internal fun asInboundVisitor(): ASMClassVisitor = Bridge(this)

    private class Bridge(val wrapper: ClassVisitor) : ASMClassVisitor(APIVersion.ASM9.underlying) {
        override fun visit(
            version: Int,
            access: Int,
            name: String,
            signature: String?,
            superName: String?,
            interfaces: Array<out String>?,
        ) = wrapper.visit(
            ClassFileVersion(version),
            AccessFlag(access),
            NES(name),
            signature,
            superName?.toNonEmpty(),
            interfaces?.map { NES(it) } ?: emptyList(),
        )

        override fun visitModule(
            name: String,
            access: Int,
            version: String?,
        ): ModuleVisitor = wrapper.visitModule(NES(name), AccessFlag(access), version)

        override fun visitNestHost(nestHost: String) = wrapper.visitNestHost(NES(nestHost))

        override fun visitOuterClass(
            owner: String,
            name: String?,
            descriptor: String?,
        ) = wrapper.visitOuterClass(NES(owner), name?.toNonEmpty(), descriptor?.toNonEmpty())

        override fun visitAnnotation(descriptor: String, visible: Boolean) =
            wrapper.visitAnnotation(NES(descriptor), visible)?.underlying

        override fun visitTypeAnnotation(
            typeRef: Int,
            typePath: TypePath?,
            descriptor: String,
            visible: Boolean,
        ) = wrapper.visitTypeAnnotation(typeRef, typePath, NES(descriptor), visible)?.underlying

        override fun visitNestMember(nestMember: String) = wrapper.visitNestMember(NES(nestMember))

        override fun visitPermittedSubclass(permittedSubclass: String) =
            wrapper.visitPermittedSubclass(NES(permittedSubclass))

        override fun visitInnerClass(
            name: String,
            outerName: String?,
            innerName: String?,
            access: Int,
        ) = wrapper.visitInnerClass(NES(name), outerName?.toNonEmpty(), innerName?.toNonEmpty(), access)

        override fun visitRecordComponent(
            name: String,
            descriptor: String,
            signature: String?,
        ): RecordComponentVisitor = wrapper.visitRecordComponent(NES(name), NES(descriptor), signature)

        override fun visitField(
            access: Int,
            name: String,
            descriptor: String,
            signature: String?,
            value: Any?,
        ): ASMFieldVisitor? = wrapper
            .visitField(
                AccessFlag(access),
                NES(name),
                NES(descriptor),
                signature,
                value,
            )?.underlying

        override fun visitMethod(
            access: Int,
            name: String,
            descriptor: String,
            signature: String?,
            exceptions: Array<out String>?,
        ): ASMMethodVisitor? = wrapper
            .visitMethod(
                AccessFlag(access),
                NES(name),
                NES(descriptor),
                signature,
                exceptions?.map { NES(it) } ?: emptyList(),
            )?.asInboundVisitor()

        override fun visitEnd() = wrapper.visitEnd()
    }
}
