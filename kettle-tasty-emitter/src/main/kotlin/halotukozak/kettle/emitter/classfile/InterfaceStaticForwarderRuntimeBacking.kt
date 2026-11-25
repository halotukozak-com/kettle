package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * [RuntimeBackingSpec.InterfaceStaticForwarders]: the scalac view of a derived interface is a Scala trait, so a
 * Scala class implementing it gets one mixin forwarder per concrete member that calls the trait's
 * `<name>$(<Trait>, <params>)` static. kotlinc writes no such static, which is a `NoSuchMethodError` at the first
 * call. Each concrete instance method of the (already augmented) interface gets that static, whose body is a
 * non-virtual `INVOKESPECIAL` of the member itself -- the shape scalac emits for a Scala trait.
 *
 * A member is forwarded when it is a real default method, or when it is abstract on the interface but has a
 * same-named static taking the interface as receiver on `<Interface>$DefaultImpls`: kotlinc's legacy
 * `-Xjvm-default=disable` shape, whose static then forwards to that body. A plain abstract member has nothing to
 * call and gets no static.
 */
internal object InterfaceStaticForwarderRuntimeBacking {
    /** The augmented class bytes, or null when there is nothing to forward (not an interface, or no concrete member). */
    fun apply(
        spec: RuntimeBackingSpec.InterfaceStaticForwarders,
        rootClassBytes: ByteArray,
        defaultImplsClassBytes: ByteArray? = null,
    ): ByteArray? {
        val reader = ClassReader(rootClassBytes)
        if (!reader.access.isInterface) return null
        val defaultImplsOwner = spec.rootInternalName.child("DefaultImpls")
        val defaultImplsStatics = defaultImplsClassBytes?.let(::staticMethods).orEmpty()
        val members = forwardableMembers(reader, defaultImplsStatics).ifEmpty { return null }
        return ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
            for ([name, descriptor, viaDefaultImpls] in members) {
                val staticDescriptor =
                    Descriptor("(L${spec.rootInternalName};" + descriptor.toString().removePrefix("("))
                method(NES("$name$"), staticDescriptor, AccessFlag.PUBLIC or AccessFlag.STATIC) {
                    if (viaDefaultImpls) {
                        emitBody(Opcode.INVOKESTATIC, defaultImplsOwner, name, staticDescriptor, false)
                    } else {
                        emitBody(Opcode.INVOKESPECIAL, spec.rootInternalName, name, descriptor, true)
                    }
                }
            }
        }
    }

    private data class StaticMethod(val name: NonEmptyString, val descriptor: Descriptor)

    private data class Member(
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val viaDefaultImpls: Boolean
    )

    private fun staticMethods(classBytes: ByteArray): Set<StaticMethod> = buildSet {
        ClassReader(classBytes).visit(
            onField = { _, _, _ -> },
            onMethod = { access, name, descriptor -> if (access.isStatic) add(StaticMethod(name, descriptor)) },
        )
    }

    private fun forwardableMembers(reader: ClassReader, defaultImplsStatics: Set<StaticMethod>,): List<Member> =
        buildList {
            reader.visit(
                onField = { _, _, _ -> },
                onMethod = { access, name, descriptor ->
                    val instanceMember = !access.isStatic && !access.isPrivate && !access.isBridgeOrSynthetic &&
                        !name.startsWith("<")
                    if (instanceMember) {
                        val staticDescriptor =
                            Descriptor("(L${reader.className};" + descriptor.toString().removePrefix("("))
                        when {
                            !access.isAbstract -> add(Member(name, descriptor, viaDefaultImpls = false))

                            StaticMethod(name, staticDescriptor) in defaultImplsStatics ->
                                add(Member(name, descriptor, viaDefaultImpls = true))
                        }
                    }
                },
            )
        }

    private fun MethodVisitor.emitBody(
        opcode: Opcode,
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
        isInterface: Boolean,
    ) {
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for (argType in Type.getArgumentTypes(descriptor).drop(if (opcode == Opcode.INVOKESTATIC) 1 else 0)) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
        }
        visitMethodInsn(opcode, owner, name, descriptor, isInterface)
        visitInsn(Type.getReturnType(descriptor).getOpcode(Opcode.IRETURN))
    }
}
