package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus

/**
 * Patches one real INSTANCE method per [RuntimeBackingSpec.ValueClassMemberBridgeRoot.valueClassMemberBridges] entry directly onto a
 * value class's own root class -- two possible bodies, chosen by what the REAL class file contains, never
 * by a flag crossing the mapper/emitter boundary. The non-static scan runs FIRST: when the root declares a
 * real, non-static `<hostName>-<hash>` method whose descriptor is the bridge's own (already-erased)
 * descriptor, the new method `INVOKEVIRTUAL`s it directly (shape 2, e.g. Duration's real
 * `compareTo-LRDsOJo(J)I`). Only when that scan finds ZERO candidates does resolution fall back to a
 * STATIC `<hostName>-<suffix>` twin taking the underlying value first -- the new method `GETFIELD`s the
 * underlying instance field, then `INVOKESTATIC`s it (shape 1, e.g. Duration's real `plus-LRDsOJo(JJ)J`).
 * Both scans can find a match on the same class (Duration declares both a `compareTo` instance AND static
 * twin) -- shape 2 always wins, since it is tried first and its own descriptor can never collide with the
 * static twin's field-prepended one. Verify-before-emit, exactly like every other `*RuntimeBacking` in this
 * file set: a target is confirmed against the real class file before any bytecode referencing it is
 * written, never guessed.
 */
internal object ValueClassMemberBridgeRuntimeBacking {
    // [apply]'s payload. `rootBytes` is the augmented root class.

    /** One resolved bridge target. [fieldDescriptor] null means the non-static instance form (shape 2);
     *  non-null is the real underlying field's own descriptor, read only for the shape-1 GETFIELD. */
    data class Target(
        val methodName: NonEmptyString,
        val methodDescriptor: Descriptor,
        val fieldDescriptor: Descriptor?,
    )

    /**
     * Resolves [bridge] against [table]: a non-static scan for its own descriptor first (shape 2); only on
     * zero candidates, a static scan for the field-prepended descriptor (shape 1). Either scan finding MORE
     * than one candidate, or a shape-1 fallback with no matching instance field, is a located skip -- never
     * a crash, never emitted bytecode.
     */
    fun resolve(bridge: RuntimeBackingSpec.ValueClassMemberBridge, table: ClassMemberTable): BackingResult<Target> {
        val loc = "${bridge.hostInternalName}.${bridge.name}.${bridge.descriptor}"
        val hostDescriptor = hostDescriptorOf(bridge)

        // table.mangledCandidates returns bare names (its own descriptor suffix already stripped); map
        // back with "+ descriptor" wherever a full "<name><descriptor>" key is printed, so this skip
        // message's own text stays byte-identical to before the shared-helper extraction.
        fun scan(static: Boolean, descriptor: Descriptor): List<NonEmptyString> {
            val candidates = table.mangledCandidates(bridge.hostName, descriptor, static)
            if (candidates.size < 2) return candidates
            // Two overloads can share a name prefix and a descriptor (`CodePoint.minus` by Int or by CodePoint);
            // the hash kotlinc derives from the value class types names the right one.
            val suffixes = ValueClassMangling.suffixesOf(bridge)
            return candidates.filter { it.hashSuffix(bridge.hostName) in suffixes }.takeIf { it.size == 1 }
                ?: candidates
        }

        val instance = scan(static = false, hostDescriptor)
        return when {
            instance.size == 1 && !namesAnotherOverload(bridge, table, hostDescriptor, instance.single()) -> {
                BackingResult.Backed(
                    Target(instance.single(), hostDescriptor, null),
                )
            }

            instance.size > 1 -> {
                BackingResult.Skipped(
                    "kettle: value-class member bridge $loc: expected at most one non-static method matching " +
                        "'${bridge.hostName}-*${bridge.descriptor}', found ${instance.size}: " +
                        "${instance.map { "$it${bridge.descriptor}" }}; skipped",
                )
            }

            else -> {
                val fieldDescriptor = table.instanceFields[bridge.underlyingFieldName]
                when {
                    fieldDescriptor == null -> {
                        BackingResult.Skipped(
                            "kettle: value-class member bridge $loc: no non-static method matches " +
                                "'${bridge.hostName}-*${bridge.descriptor}' and the class declares no instance " +
                                "field '${bridge.underlyingFieldName}'; skipped",
                        )
                    }

                    else -> {
                        val staticDescriptor = staticDescriptorOf(fieldDescriptor, hostDescriptor)
                        val statics = scan(static = true, staticDescriptor)
                        when {
                            statics.size != 1 -> BackingResult.Skipped(
                                "kettle: value-class member bridge $loc: no non-static method matches " +
                                    "'${bridge.hostName}-*${bridge.descriptor}'; expected exactly one static " +
                                    "method matching '${bridge.hostName}-*$staticDescriptor', found " +
                                    "${statics.size}: ${statics.map { "$it$staticDescriptor" }}; skipped",
                            )

                            else -> BackingResult.Backed(
                                Target(statics.single(), staticDescriptor, fieldDescriptor),
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * True when [instance] only shares its erased shape with the member: its name does not carry the member's value
     * class hash, and a static method does (`ValueTimeMark.minus(ValueTimeMark)` next to `minus(Duration)`).
     */
    private fun namesAnotherOverload(
        bridge: RuntimeBackingSpec.ValueClassMemberBridge,
        table: ClassMemberTable,
        hostDescriptor: Descriptor,
        instance: NonEmptyString,
    ): Boolean {
        val suffixes = ValueClassMangling.suffixesOf(bridge)
        val fieldDescriptor = table.instanceFields[bridge.underlyingFieldName] ?: return false
        return instance.hashSuffix(bridge.hostName) !in suffixes &&
            table
                .mangledCandidates(bridge.hostName, staticDescriptorOf(fieldDescriptor, hostDescriptor), static = true)
                .any { it.hashSuffix(bridge.hostName) in suffixes }
    }

    /** Everything after `<hostName>-`: the hash is URL-safe Base64, so it may itself contain '-'. */
    private fun NonEmptyString.hashSuffix(hostName: NonEmptyString): String = toString().removePrefix("$hostName-")

    private fun staticDescriptorOf(fieldDescriptor: Descriptor, hostDescriptor: Descriptor): Descriptor = Descriptor(
        "($fieldDescriptor" +
            Type.getArgumentTypes(hostDescriptor).joinToString("") { it.descriptor } + ")" +
            Type.getReturnType(hostDescriptor).descriptor,
    )

    /**
     * [bridge]'s descriptor as kotlinc compiled it: [RuntimeBackingSpec.ValueClassMemberBridge.hostDescriptor]
     * when a generic value class is bridged, else `Object` at every direct `kotlin.Result` position.
     */
    internal fun hostDescriptorOf(bridge: RuntimeBackingSpec.ValueClassMemberBridge): Descriptor {
        bridge.hostDescriptor?.let { return it }
        val type = Type.getMethodType(bridge.descriptor)
        val params = type.argumentTypes.mapIndexed { index, argType ->
            if (index in bridge.paramBridgedIndices) JvmTypes.OBJECT_DESCRIPTOR else argType.descriptor
        }
        val returnDescriptor = if (bridge.returnBridged) JvmTypes.OBJECT_DESCRIPTOR else type.returnType.descriptor
        return Descriptor("(${params.joinToString("")})$returnDescriptor")
    }

    private fun MethodVisitor.emitUnboxParam(
        bridge: RuntimeBackingSpec.ValueClassMemberBridge,
        argType: Type,
        hostParam: Type,
    ) {
        if (bridge.hostDescriptor == null) {
            with(DirectBoxBridgeRuntimeBacking) { emitUnboxImpl() }
        } else {
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                argType.internalName,
                JvmNames.UNBOX_IMPL,
                Descriptor("()${hostParam.descriptor}"),
                false,
            )
        }
    }

    /** Converts the argument just loaded for [bridge]'s parameter [index] to the type the host method takes. */
    internal fun MethodVisitor.emitHostArgument(
        bridge: RuntimeBackingSpec.ValueClassMemberBridge,
        index: Int,
        argType: Type,
        hostParam: Type,
    ) {
        if (index in bridge.paramBridgedIndices) {
            emitUnboxParam(bridge, argType, hostParam)
        } else if (argType.descriptor == JvmTypes.OBJECT_DESCRIPTOR &&
            hostParam.descriptor != JvmTypes.OBJECT_DESCRIPTOR
        ) {
            visitTypeInsn(Opcode.CHECKCAST, hostParam)
        }
    }

    /** Boxes the host method's result into [bridge]'s return type when that position is bridged. */
    internal fun MethodVisitor.emitBridgedReturn(bridge: RuntimeBackingSpec.ValueClassMemberBridge) {
        if (!bridge.returnBridged) return
        if (bridge.hostDescriptor == null) {
            with(DirectBoxBridgeRuntimeBacking) { emitBoxImpl() }
        } else {
            val box = Type.getReturnType(bridge.descriptor).internalName
            val raw = Type.getReturnType(hostDescriptorOf(bridge)).descriptor
            visitMethodInsn(Opcode.INVOKESTATIC, box, JvmNames.BOX_IMPL, Descriptor("($raw)L$box;"), false)
        }
    }

    /** Emits [bridge]'s whole body into [this@emitBody]: `ALOAD 0`; `GETFIELD` the underlying value ONLY when
     *  [target] is a static twin (shape 1, [Target.fieldDescriptor] non-null); load every declared
     *  parameter from local slots; `INVOKEVIRTUAL`/`INVOKESTATIC` [target]; return [bridge]'s own return
     *  type (never [target]'s, which is always identical here by construction). */
    fun MethodVisitor.emitBody(bridge: RuntimeBackingSpec.ValueClassMemberBridge, target: Target,) {
        visitVarInsn(Opcode.ALOAD, 0)
        if (target.fieldDescriptor != null) {
            visitFieldInsn(
                Opcode.GETFIELD,
                bridge.hostInternalName,
                bridge.underlyingFieldName,
                target.fieldDescriptor,
            )
        }
        val hostParams = Type.getArgumentTypes(hostDescriptorOf(bridge))
        var slot = 1
        for ((index, argType) in Type.getArgumentTypes(bridge.descriptor).withIndex()) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            emitHostArgument(bridge, index, argType, hostParams[index])
            slot += argType.size
        }
        visitMethodInsn(
            if (target.fieldDescriptor == null) Opcode.INVOKEVIRTUAL else Opcode.INVOKESTATIC,
            bridge.hostInternalName,
            target.methodName,
            target.methodDescriptor,
            false,
        )
        emitBridgedReturnAndReturn(bridge)
    }

    /** Boxes the host result as [bridge] requires and returns it; a suspend `kotlin.Result` return passes the suspension marker through. */
    internal fun MethodVisitor.emitBridgedReturnAndReturn(bridge: RuntimeBackingSpec.ValueClassMemberBridge) {
        if (bridge.returnsSuspendedResult()) {
            with(DirectBoxBridgeRuntimeBacking) { emitSuspendCheckedBoxReturn() }
            return
        }
        emitBridgedReturn(bridge)
        visitInsn(Type.getReturnType(bridge.descriptor).getOpcode(Opcode.IRETURN))
    }

    /** A suspend bridge over a direct `kotlin.Result` return: the host may hand back the suspension marker, which must not be boxed. */
    private fun RuntimeBackingSpec.ValueClassMemberBridge.returnsSuspendedResult(): Boolean =
        returnBridged && hostDescriptor == null && descriptor.toString().endsWith(JvmTypes.SUSPEND_DESCRIPTOR_TAIL)

    /**
     * [RuntimeBackingSpec.ValueClassMemberBridgeRoot] only: augments [rootClassBytes] directly with one new
     * instance method per resolvable [RuntimeBackingSpec.ValueClassMemberBridgeRoot.valueClassMemberBridges] entry. A bridge whose
     * name+descriptor the root already declares is dropped SILENTLY (not a skip reason) -- kotlinc itself
     * already gave it a real dispatchable form, so patching one in would be redundant, not wrong. Every
     * other entry is [resolve]d against the SAME real class bytes, read once; a failing one is skipped with
     * a reason, never emitted as bytecode that lies, and never aborts the others.
     */
    fun apply(
        spec: RuntimeBackingSpec.ValueClassMemberBridgeRoot,
        rootClassBytes: ByteArray,
    ): BackingResult<RootBytesWithSkips> {
        val table = ClassMemberTable.read(rootClassBytes)
        val skipped = mutableListOf<String>()
        val ready = spec.valueClassMemberBridges
            .asSequence()
            .filterNot { NES("${it.name}${it.descriptor}") in table.methods }
            .resolveBacked(skipped) { resolve(it, table) }
        if (ready.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable value-class member bridges; skipped",
            )
        }
        val augmentedRoot = ClassFileEditor.augment(rootClassBytes) {
            for ([bridge, target] in ready) {
                method(bridge.name, bridge.descriptor) {
                    this.emitBody(bridge, target)
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped))
    }
}
