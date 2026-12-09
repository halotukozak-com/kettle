package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.Descriptor

/**
 * [RuntimeBackingSpec.CompanionCreators]: kotlinc's companion class has no `apply`, but Scala reads the bare owner
 * name as the companion instance and writes `Owner(args)` against it. Each constructor of the owner gets an
 * instance `apply` on the companion class that allocates the owner and runs that constructor.
 */
internal object CompanionCreatorsRuntimeBacking {
    /** The augmented companion class bytes with the creators that match a real owner constructor, plus skip reasons. */
    fun apply(
        spec: RuntimeBackingSpec.CompanionCreators,
        companionBytes: ByteArray,
        ownerBytes: ByteArray?,
    ): BackingResult<RootBytesWithSkips> {
        if (ownerBytes == null) {
            return BackingResult.Skipped("kettle: ${spec.ownerInternalName} has no compiled class file; skipped")
        }
        val declared = constructorDescriptors(ownerBytes)
        val (present, missing) = spec.constructorDescriptors.partition { it in declared }
        val skipped = missing.map {
            "kettle: ${spec.ownerInternalName} declares no <init>$it, so its creator on ${spec.rootInternalName} " +
                "is skipped"
        }
        if (present.isEmpty()) {
            return BackingResult.Skipped(skipped.firstOrNull() ?: "kettle: ${spec.rootInternalName} has no creators")
        }
        val augmented = ClassFileEditor.augment(companionBytes, addInterfaces = []) {
            for (constructor in present) {
                val returnDescriptor = "L${spec.ownerInternalName};"
                val applyDescriptor = Descriptor(constructor.toString().removeSuffix("V") + returnDescriptor)
                val parameters = Type.getType(constructor).argumentTypes.map { it.descriptor }
                method(ScalaRuntimeMemberNames.APPLY, applyDescriptor) {
                    visitTypeInsn(Opcode.NEW, spec.ownerInternalName)
                    visitInsn(Opcode.DUP)
                    loadArgs(parameters, firstSlot = 1)
                    visitMethodInsn(Opcode.INVOKESPECIAL, spec.ownerInternalName, CONSTRUCTOR_NAME, constructor, false)
                    visitInsn(Opcode.ARETURN)
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmented, skipped))
    }

    private fun constructorDescriptors(classBytes: ByteArray): Set<Descriptor> = buildSet {
        ClassReader(classBytes).visit(
            onMethod = { access, name, descriptor -> if (name.isConstructor && !access.isStatic) add(descriptor) },
        )
    }
}
