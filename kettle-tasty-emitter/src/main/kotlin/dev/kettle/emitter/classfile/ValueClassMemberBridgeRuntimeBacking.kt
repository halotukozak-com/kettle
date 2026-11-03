package dev.kettle.emitter.classfile

import dev.kettle.emitter.visitFieldInsn
import dev.kettle.emitter.visitMethodInsn
import dev.kettle.util.Name
import dev.kettle.util.plus
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Patches one real INSTANCE method per [RuntimeBackingSpec.valueClassMemberBridges] entry directly onto a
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
    /** [apply]'s payload. [rootBytes] is the augmented root class. */

    /** One resolved bridge target. [fieldDescriptor] null means the non-static instance form (shape 2);
     *  non-null is the real underlying field's own descriptor, read only for the shape-1 GETFIELD. */
    data class Target(
        val methodName: Name,
        val methodDescriptor: Name,
        val fieldDescriptor: Name?,
    )

    /**
     * Resolves [bridge] against [table]: a non-static scan for its own descriptor first (shape 2); only on
     * zero candidates, a static scan for the field-prepended descriptor (shape 1). Either scan finding MORE
     * than one candidate, or a shape-1 fallback with no matching instance field, is a located skip -- never
     * a crash, never emitted bytecode.
     */
    fun resolve(bridge: RuntimeBackingSpec.ValueClassMemberBridge, table: ClassMemberTable): BackingResult<Target> {
        val loc = "${bridge.hostInternalName}.${bridge.name}${bridge.descriptor}"

        // table.mangledCandidates returns bare names (its own descriptor suffix already stripped); map
        // back with "+ descriptor" wherever a full "<name><descriptor>" key is printed, so this skip
        // message's own text stays byte-identical to before the shared-helper extraction.
        fun scan(static: Boolean, descriptor: Name): List<Name> =
            table.mangledCandidates(bridge.hostName, descriptor, static)

        val instance = scan(static = false, bridge.descriptor)
        return when {
            instance.size == 1 -> {
                BackingResult.Backed(
                    Target(instance.single(), bridge.descriptor, null),
                )
            }

            instance.size > 1 -> {
                BackingResult.Skipped(
                    "kettle: value-class member bridge $loc: expected at most one non-static method matching " +
                        "'${bridge.hostName}-*${bridge.descriptor}', found ${instance.size}: " +
                        "${instance.map { it + bridge.descriptor }}; skipped",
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
                        val staticDescriptor = Name(
                            "(" + fieldDescriptor +
                                Type
                                    .getArgumentTypes(
                                        bridge.descriptor.toString(),
                                    ).joinToString("") { it.descriptor } + ")" +
                                Type.getReturnType(bridge.descriptor.toString()).descriptor,
                        )
                        val statics = scan(static = true, staticDescriptor)
                        when {
                            statics.size != 1 -> BackingResult.Skipped(
                                "kettle: value-class member bridge $loc: no non-static method matches " +
                                    "'${bridge.hostName}-*${bridge.descriptor}'; expected exactly one static " +
                                    "method matching '${bridge.hostName}-*$staticDescriptor', found " +
                                    "${statics.size}: ${statics.map { it + staticDescriptor }}; skipped",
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

    /** Emits [bridge]'s whole body into [mv]: `ALOAD 0`; `GETFIELD` the underlying value ONLY when
     *  [target] is a static twin (shape 1, [Target.fieldDescriptor] non-null); load every declared
     *  parameter from local slots; `INVOKEVIRTUAL`/`INVOKESTATIC` [target]; return [bridge]'s own return
     *  type (never [target]'s, which is always identical here by construction). */
    fun emitBody(
        mv: MethodVisitor,
        bridge: RuntimeBackingSpec.ValueClassMemberBridge,
        target: Target,
    ) {
        with(mv) {
            visitVarInsn(Opcodes.ALOAD, 0)
            if (target.fieldDescriptor != null) {
                visitFieldInsn(Opcodes.GETFIELD, bridge.hostInternalName, bridge.underlyingFieldName, target.fieldDescriptor)
            }
            var slot = 1
            for (argType in Type.getArgumentTypes(bridge.descriptor.toString())) {
                visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
                slot += argType.size
            }
            visitMethodInsn(
                if (target.fieldDescriptor == null) Opcodes.INVOKEVIRTUAL else Opcodes.INVOKESTATIC,
                bridge.hostInternalName,
                target.methodName,
                target.methodDescriptor,
                false,
            )
            visitInsn(Type.getReturnType(bridge.descriptor.toString()).getOpcode(Opcodes.IRETURN))
        }
    }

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
        rootClassBytes: ByteArray
    ): BackingResult<RootBytesWithSkips> {
        val table = ClassMemberTable.read(rootClassBytes)
        val skipped = mutableListOf<String>()
        val ready = spec.valueClassMemberBridges
            .asSequence()
            .filterNot { Name("${it.name}${it.descriptor}") in table.methods }
            .mapNotNull { bridge ->
                when (val result = resolve(bridge, table)) {
                    is BackingResult.Backed -> {
                        bridge to result.value
                    }

                    is BackingResult.Skipped -> {
                        skipped += result.reason
                        null
                    }
                }
            }.toList()
        if (ready.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable value-class member bridges; skipped",
            )
        }
        val augmentedRoot = ClassFileEditor.augment(rootClassBytes) {
            for ((bridge, target) in ready) {
                method(bridge.name, bridge.descriptor) {
                    emitBody(this, bridge, target)
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped))
    }
}
