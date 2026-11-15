package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * [RuntimeBackingSpec.InterfaceStaticForwarders]: the scalac view of a derived interface is a Scala trait, so a
 * Scala class implementing it gets one mixin forwarder per concrete member that calls the trait's
 * `<name>$(<Trait>, <params>)` static. kotlinc writes no such static, which is a `NoSuchMethodError` at the first
 * call. Each concrete instance method of the (already augmented) interface gets that static, whose body is a
 * non-virtual `INVOKESPECIAL` of the member itself -- the shape scalac emits for a Scala trait.
 *
 * Only members that exist as real default methods are forwarded: an abstract method has nothing to call, and
 * kotlinc's legacy `-Xjvm-default=disable` shape keeps the body in `$DefaultImpls`, not on the interface.
 */
internal object InterfaceStaticForwarderRuntimeBacking {
    /** The augmented class bytes, or null when there is nothing to forward (not an interface, or no concrete member). */
    fun apply(spec: RuntimeBackingSpec.InterfaceStaticForwarders, rootClassBytes: ByteArray): ByteArray? {
        val reader = ClassReader(rootClassBytes)
        if (!reader.access.isInterface) return null
        val members = forwardableMembers(reader).ifEmpty { return null }
        return ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
            for ([name, descriptor] in members) {
                val staticDescriptor = NES("(L${spec.rootInternalName};" + descriptor.toString().removePrefix("("))
                method(NES("$name$"), staticDescriptor, AccessFlag.PUBLIC or AccessFlag.STATIC) {
                    emitBody(spec.rootInternalName, name, descriptor)
                }
            }
        }
    }

    private fun forwardableMembers(reader: ClassReader): List<Pair<NonEmptyString, NonEmptyString>> {
        val members = mutableListOf<Pair<NonEmptyString, NonEmptyString>>()
        reader.visit(
            onField = { _, _, _ -> },
            onMethod = { access, name, descriptor ->
                val concrete = !access.isStatic && !access.isAbstract && !access.isPrivate && !access.isBridgeOrSynthetic
                if (concrete && !name.startsWith("<")) members += name to descriptor
            },
        )
        return members
    }

    private fun MethodVisitor.emitBody(owner: NonEmptyString, name: NonEmptyString, descriptor: NonEmptyString) {
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for (argType in Type.getArgumentTypes(descriptor)) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
        }
        visitMethodInsn(Opcode.INVOKESPECIAL, owner, name, descriptor, true)
        visitInsn(Type.getReturnType(descriptor).getOpcode(Opcode.IRETURN))
    }
}
