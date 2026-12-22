package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES

/**
 * Patches a derived `@JvmInline value class`'s companion module with its ONLY real construction path: a
 * new `apply(underlying): V` instance method that `INVOKESTATIC`s the real, kotlinc-compiled static
 * `constructor-impl`, which runs the class's `init` blocks, then boxes its result with `box-impl` -- mirroring [CaseClassRuntimeBacking]'s own
 * companion-`apply`-forwards-to-a-real-allocator shape, just targeting `box-impl` instead of `<init>`.
 *
 * AUGMENTS the companion module class [ModuleFacadeRuntimeBacking] already wrote (`MODULE$` plus any
 * ordinary companion members) rather than building it fresh a second time -- see
 * [RuntimeBackingSpec.ValueClass]'s own KDoc for the sidecar-ordering dependency this relies on. Never
 * touches the root class: construction needs no change there, only a new companion entry point.
 */
internal object ValueClassRuntimeBacking {
    class Applied(val moduleBytes: ByteArray)

    /**
     * `spec.accessors` carries exactly the underlying field's `(name, descriptor)` pair -- reusing the same
     * [RuntimeBackingSpec.Accessor] shape [CaseClassRuntimeBacking] already uses for constructor
     * parameters, one entry here. `apply`'s own descriptor is rebuilt from it directly, never trusted from
     * anywhere else, mirroring every other runtime-backing kind's descriptor-safety rule.
     */
    fun apply(spec: RuntimeBackingSpec.ValueClass, moduleClassBytes: ByteArray): BackingResult<Applied> {
        val underlying = spec.accessors.singleOrNull() ?: return BackingResult.Skipped(
            "kettle: ${spec.moduleInternalName} value-class construction spec carries " +
                "${spec.accessors.size} accessors, expected exactly 1; skipped",
        )
        val root = spec.rootInternalName
        val applyDescriptor = Descriptor("(${underlying.descriptor})L$root;")
        val constructorDescriptor = Descriptor("(${underlying.descriptor})${underlying.descriptor}")

        val augmented = ClassFileEditor.augment(moduleClassBytes) {
            if (spec.anyValAccessor != null) {
                method(ScalaRuntimeMemberNames.APPLY, constructorDescriptor) {
                    val underlyingType = Type.getType(underlying.descriptor)
                    visitVarInsn(underlyingType.getOpcode(Opcode.ILOAD), 1)
                    visitMethodInsn(Opcode.INVOKESTATIC, root, JvmNames.CONSTRUCTOR_IMPL, constructorDescriptor, false)
                    visitInsn(underlyingType.getOpcode(Opcode.IRETURN))
                }
            } else {
                method(ScalaRuntimeMemberNames.APPLY, applyDescriptor) {
                    visitVarInsn(Type.getType(underlying.descriptor).getOpcode(Opcode.ILOAD), 1)
                    visitMethodInsn(Opcode.INVOKESTATIC, root, JvmNames.CONSTRUCTOR_IMPL, constructorDescriptor, false)
                    visitMethodInsn(Opcode.INVOKESTATIC, root, JvmNames.BOX_IMPL, applyDescriptor, false)
                    visitInsn(Opcode.ARETURN)
                }
            }
        }
        return BackingResult.Backed(Applied(augmented))
    }

    /**
     * Prepares the root class of a value class derived as a Scala `AnyVal` class: scalac boxes it with
     * `new X(v)`, so kotlinc's private constructor is widened to public, and unboxes it through the accessor of its
     * constructor parameter, which is added next to kotlinc's own `unbox-impl`. The two Kotlin entry points
     * (`box-impl`, `unbox-impl`) stay as they are.
     */
    fun applyToRoot(spec: RuntimeBackingSpec.ValueClass, rootClassBytes: ByteArray): BackingResult<ByteArray> {
        val accessorName = spec.anyValAccessor ?: return BackingResult.Skipped(
            "kettle: ${spec.rootInternalName} is not an AnyVal value class; root patch skipped",
        )
        val underlying = spec.accessors.singleOrNull() ?: return BackingResult.Skipped(
            "kettle: ${spec.rootInternalName} AnyVal spec carries ${spec.accessors.size} accessors, expected 1; skipped",
        )
        val constructorKey = "<init>(${underlying.descriptor})V"
        val widened = ClassFileEditor.widenToPublic(rootClassBytes, constructorKey)
        val accessorDescriptor = Descriptor("()${underlying.descriptor}")
        val root = spec.rootInternalName
        val withAccessor = ClassFileEditor.augment(widened) {
            method(accessorName, accessorDescriptor) {
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, root, JvmNames.UNBOX_IMPL, accessorDescriptor, false)
                visitInsn(Type.getType(underlying.descriptor).getOpcode(Opcode.IRETURN))
            }
        }
        return BackingResult.Backed(withAccessor)
    }
}
