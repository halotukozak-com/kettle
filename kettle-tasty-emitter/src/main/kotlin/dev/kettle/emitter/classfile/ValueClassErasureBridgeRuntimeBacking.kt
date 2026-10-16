package dev.kettle.emitter.classfile

import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Patches one real INSTANCE method per [RuntimeBackingSpec.valueClassErasureForwarders] entry directly
 * onto an ORDINARY class's own root -- [ValueClassMemberBridgeRuntimeBacking]'s sibling for any OTHER
 * class's own member calling into a value-class-erased parameter, never a value class's own member. A
 * single non-static scan for the forwarder's own (already-erased) descriptor resolves the real,
 * kotlinc-compiled `<hostName>-<hash>` target; the new method `INVOKEVIRTUAL`s it directly. Verify-before-
 * emit: a target is confirmed against the real class file before any bytecode referencing it is written,
 * never guessed.
 */
internal object ValueClassErasureBridgeRuntimeBacking {
    /** [apply]'s payload. [rootBytes] is the augmented root class. */
    class Applied(val rootBytes: ByteArray, val skipped: List<String>)

    /**
     * Resolves [forwarder] against [table]: a non-static scan for its own descriptor, prefixed by
     * [RuntimeBackingSpec.ValueClassErasureForwarder.hostName]. Zero or more than one candidate is a
     * located skip -- never a crash, never emitted bytecode.
     */
    private fun resolve(forwarder: RuntimeBackingSpec.ValueClassErasureForwarder, table: ClassMemberTable): BackingResult<String> {
        val loc = "${forwarder.hostInternalName}.${forwarder.name}${forwarder.descriptor}"
        val candidates = table.mangledCandidates(forwarder.hostName, forwarder.descriptor, static = false)
        return when (candidates.size) {
            1 -> BackingResult.Backed(candidates.single())
            else -> BackingResult.Skipped(
                "kettle: value-class erasure forwarder $loc: expected exactly one non-static method matching " +
                    "'${forwarder.hostName}-*${forwarder.descriptor}', found ${candidates.size}: " +
                    "${candidates.map { it + forwarder.descriptor }}; skipped",
            )
        }
    }

    /** Emits [forwarder]'s whole body into [mv]: `ALOAD 0`; load every declared parameter from local
     *  slots; `INVOKEVIRTUAL` [target]; return [forwarder]'s own return type (identical to [target]'s --
     *  only the name diverges, by construction). */
    private fun emitBody(mv: MethodVisitor, forwarder: RuntimeBackingSpec.ValueClassErasureForwarder, target: String) {
        with(mv) {
            visitVarInsn(Opcodes.ALOAD, 0)
            Type.getArgumentTypes(forwarder.descriptor).fold(1) { slot, argType ->
                visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
                slot + argType.size
            }
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, forwarder.hostInternalName, target, forwarder.descriptor, false)
            visitInsn(Type.getReturnType(forwarder.descriptor).getOpcode(Opcodes.IRETURN))
        }
    }

    /**
     * [RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE] only: augments [rootClassBytes] directly with one
     * new instance method per resolvable [RuntimeBackingSpec.valueClassErasureForwarders] entry. A
     * forwarder whose name+descriptor the root already declares is dropped SILENTLY (not a skip reason) --
     * kotlinc itself already gave it a real dispatchable form, so patching one in would be redundant, not
     * wrong. Every other entry is [resolve]d against the SAME real class bytes, read once; a failing one
     * is skipped with a reason, never emitted as bytecode that lies, and never aborts the others.
     */
    fun apply(spec: RuntimeBackingSpec, rootClassBytes: ByteArray): BackingResult<Applied> {
        require(spec.kind == RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE) {
            "ValueClassErasureBridgeRuntimeBacking.apply called with kind=${spec.kind} -- not a VALUE_CLASS_ERASURE_BRIDGE spec"
        }
        val table = ClassMemberTable.read(rootClassBytes)
        val skipped = mutableListOf<String>()
        val ready = spec.valueClassErasureForwarders
            .filterNot { "${it.name}${it.descriptor}" in table.methods }
            .mapNotNull { forwarder ->
                when (val result = resolve(forwarder, table)) {
                    is BackingResult.Backed -> forwarder to result.value
                    is BackingResult.Skipped -> {
                        skipped += result.reason
                        null
                    }
                }
            }
        if (ready.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable value-class erasure forwarders; skipped",
            )
        }
        val augmentedRoot = ClassFileEditor.augment(rootClassBytes) {
            ready.forEach { (forwarder, target) -> method(forwarder.name, forwarder.descriptor) { emitBody(this, forwarder, target) } }
        }
        return BackingResult.Backed(Applied(augmentedRoot, skipped))
    }
}
