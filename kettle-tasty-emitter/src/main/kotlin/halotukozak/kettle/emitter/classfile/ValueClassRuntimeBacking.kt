package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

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
    class Applied(val moduleBytes: ByteArray, val skipped: List<String> = [])

    /**
     * `spec.accessors` carries exactly the underlying field's `(name, descriptor)` pair -- reusing the same
     * [RuntimeBackingSpec.Accessor] shape [CaseClassRuntimeBacking] already uses for constructor
     * parameters, one entry here. `apply`'s own descriptor is rebuilt from it directly, never trusted from
     * anywhere else, mirroring every other runtime-backing kind's descriptor-safety rule.
     */
    fun apply(
        spec: RuntimeBackingSpec.ValueClass,
        moduleClassBytes: ByteArray,
        rootClassBytes: ByteArray? = null,
    ): BackingResult<Applied> {
        val underlying = spec.accessors.singleOrNull() ?: return BackingResult.Skipped(
            "kettle: ${spec.moduleInternalName} value-class construction spec carries " +
                "${spec.accessors.size} accessors, expected exactly 1; skipped",
        )
        val root = spec.rootInternalName
        val applyDescriptor = Descriptor("(${underlying.descriptor})L$root;")
        val constructorDescriptor = Descriptor("(${underlying.descriptor})${underlying.descriptor}")

        val skipped = mutableListOf<String>()
        val members = resolveMembers(spec, rootClassBytes, skipped)
        val augmented = ClassFileEditor.augment(moduleClassBytes) {
            for ([bridge, target] in members) {
                method(extensionName(bridge), extensionDescriptor(underlying.descriptor, bridge.descriptor)) {
                    emitExtensionBody(bridge, target, underlying.descriptor)
                }
            }
            for (forward in spec.anyValRootForwards) {
                method(
                    NES("${forward.name}\$extension"),
                    extensionDescriptor(underlying.descriptor, forward.descriptor),
                ) {
                    emitRootForwardBody(forward, root, underlying.descriptor)
                }
            }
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
        return BackingResult.Backed(Applied(augmented, skipped))
    }

    private fun resolveMembers(
        spec: RuntimeBackingSpec.ValueClass,
        rootClassBytes: ByteArray?,
        skipped: MutableList<String>,
    ): List<Pair<RuntimeBackingSpec.ValueClassMemberBridge, ValueClassMemberBridgeRuntimeBacking.Target>> {
        if (spec.anyValMembers.isEmpty()) return []
        val table = ClassMemberTable
            .read(checkNotNull(rootClassBytes) { "${spec.rootInternalName}: members need the root class" })
        return spec.anyValMembers.asSequence().resolveBacked(skipped) {
            ValueClassMemberBridgeRuntimeBacking.resolve(it, table)
        }
    }

    /** The name scalac calls a member of a value class by on the companion: the encoded name plus `$extension`. */
    private fun extensionName(bridge: RuntimeBackingSpec.ValueClassMemberBridge): NonEmptyString =
        NES("${bridge.name}\$extension")

    private fun extensionDescriptor(receiver: Descriptor, memberDescriptor: Descriptor): Descriptor =
        Descriptor("($receiver${memberDescriptor.toString().removePrefix("(")}")

    /**
     * The body of a companion forwarder `name$extension(receiver, ...)`: the real static `name-impl` takes the
     * underlying value first, so the arguments are passed on as they are. A real instance method is called on the
     * receiver boxed with `box-impl`.
     */
    private fun MethodVisitor.emitExtensionBody(
        bridge: RuntimeBackingSpec.ValueClassMemberBridge,
        target: ValueClassMemberBridgeRuntimeBacking.Target,
        receiverDescriptor: Descriptor,
    ) {
        val root = bridge.hostInternalName
        val receiverType = Type.getType(receiverDescriptor)
        visitVarInsn(receiverType.getOpcode(Opcode.ILOAD), 1)
        val isStatic = target.fieldDescriptor != null
        if (!isStatic) {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                root,
                JvmNames.BOX_IMPL,
                Descriptor("($receiverDescriptor)L$root;"),
                false,
            )
        }
        var slot = 1 + receiverType.size
        val targetArgs = Type.getArgumentTypes(target.methodDescriptor).drop(if (isStatic) 1 else 0)
        for ([index, argType] in Type.getArgumentTypes(bridge.descriptor).withIndex()) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
            if (argType.descriptor == JvmTypes.OBJECT_DESCRIPTOR &&
                targetArgs[index].descriptor != JvmTypes.OBJECT_DESCRIPTOR
            ) {
                visitTypeInsn(Opcode.CHECKCAST, targetArgs[index])
            }
        }
        visitMethodInsn(
            if (isStatic) Opcode.INVOKESTATIC else Opcode.INVOKEVIRTUAL,
            root,
            target.methodName,
            target.methodDescriptor,
            false,
        )
        visitInsn(Type.getReturnType(bridge.descriptor).getOpcode(Opcode.IRETURN))
    }

    /** The body of a companion forwarder for a default-argument overload: box the receiver, call the root's method. */
    private fun MethodVisitor.emitRootForwardBody(
        forward: RuntimeBackingSpec.AnyValRootForward,
        root: JvmInternalName,
        receiverDescriptor: Descriptor,
    ) {
        val receiverType = Type.getType(receiverDescriptor)
        visitVarInsn(receiverType.getOpcode(Opcode.ILOAD), 1)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            root,
            JvmNames.BOX_IMPL,
            Descriptor("($receiverDescriptor)L$root;"),
            false,
        )
        var slot = 1 + receiverType.size
        for (argType in Type.getArgumentTypes(forward.descriptor)) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
        }
        visitMethodInsn(Opcode.INVOKEVIRTUAL, root, forward.name, forward.descriptor, false)
        visitInsn(Type.getReturnType(forward.descriptor).getOpcode(Opcode.IRETURN))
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
