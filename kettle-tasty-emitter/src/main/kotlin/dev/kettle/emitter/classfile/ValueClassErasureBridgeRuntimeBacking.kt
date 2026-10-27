package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.ValueClassErasureBridgeRuntimeBacking.resolve
import dev.kettle.emitter.classfile.ValueClassErasureBridgeRuntimeBacking.widenErasedCtor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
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
    private fun resolve(
        forwarder: RuntimeBackingSpec.ValueClassErasureForwarder,
        table: ClassMemberTable,
    ): BackingResult<String> {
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
    private fun emitBody(
        mv: MethodVisitor,
        forwarder: RuntimeBackingSpec.ValueClassErasureForwarder,
        target: String,
    ) {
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
     * [keys]' own real ASM access flags, read directly off [bytes] in one pass -- a small, local scan
     * (never [ClassMemberTable], which tracks only staticness) since only the constructor-widening check
     * below needs the full access int, and only for exactly two method keys.
     */
    private fun methodAccessFlags(bytes: ByteArray, keys: Set<String>): Map<String, Int> {
        val found = mutableMapOf<String, Int>()
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    val key = "$name$descriptor"
                    if (key in keys) found[key] = access
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    /**
     * [spec.erasedCtorDescriptor]'s own check: kotlinc's hidden, value-class-erased primary constructor is
     * only ever widened PRIVATE-to-PUBLIC when the real bytes show EXACTLY the pattern measured against a
     * real kotlinc -- the erased-shape `<init>` is private, and it is paired with a public
     * `DefaultConstructorMarker`-suffixed twin of the same leading parameters. [BackingResult.Backed] holds
     * the widened bytes (null when nothing needed widening, i.e. already public); [BackingResult.Skipped]
     * fires only for the "private but no measured twin" case -- "already public" is silently a no-op, not
     * a skip reason (nothing went wrong, nothing to do).
     */
    private fun widenErasedCtor(spec: RuntimeBackingSpec, bytes: ByteArray): BackingResult<ByteArray?> {
        val ctorDesc = spec.erasedCtorDescriptor ?: return BackingResult.Backed(null)
        val ctorKey = "<init>$ctorDesc"
        val twinDescriptor = "(" +
            Type.getArgumentTypes(ctorDesc).joinToString("") { it.descriptor } +
            "Lkotlin/jvm/internal/DefaultConstructorMarker;)V"
        val twinKey = "<init>$twinDescriptor"
        val flags = methodAccessFlags(bytes, setOf(ctorKey, twinKey))
        val ctorAccess = flags[ctorKey]
        if (ctorAccess != null && ctorAccess and Opcodes.ACC_PUBLIC != 0) {
            return BackingResult.Backed(null)
        }
        val twinAccess = flags[twinKey]
        val measuredShape = ctorAccess != null && ctorAccess and Opcodes.ACC_PRIVATE != 0 &&
            twinAccess != null && twinAccess and Opcodes.ACC_PUBLIC != 0
        return if (measuredShape) {
            BackingResult.Backed(ClassFileEditor.widenToPublic(bytes, ctorKey))
        } else {
            BackingResult.Skipped(
                "kettle: ${spec.rootInternalName}.$ctorKey: expected kotlinc's private value-class-erased " +
                    "constructor with a public DefaultConstructorMarker twin; not widened",
            )
        }
    }

    /**
     * [RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE] only: augments [rootClassBytes] directly with one
     * new instance method per resolvable [RuntimeBackingSpec.valueClassErasureForwarders] entry, and widens
     * [RuntimeBackingSpec.erasedCtorDescriptor]'s constructor to PUBLIC when the real bytes show the
     * measured kotlinc pattern (see [widenErasedCtor]). A forwarder whose name+descriptor the root already
     * declares is dropped SILENTLY (not a skip reason) -- kotlinc itself already gave it a real
     * dispatchable form, so patching one in would be redundant, not wrong. Every other entry is [resolve]d
     * against the SAME real class bytes; a failing one is skipped with a reason, never emitted as bytecode
     * that lies, and never aborts the others. Backed when either the widening or at least one forwarder
     * actually happened -- a spec carrying only a ctor descriptor must not fall into the "no forwarders"
     * skip below.
     */
    fun apply(spec: RuntimeBackingSpec, rootClassBytes: ByteArray): BackingResult<Applied> {
        require(spec.kind == RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE) {
            "ValueClassErasureBridgeRuntimeBacking.apply called with kind=${spec.kind} -- not a VALUE_CLASS_ERASURE_BRIDGE spec"
        }
        val skipped = mutableListOf<String>()
        var ctorWidened = false
        var bytes = rootClassBytes
        when (val widenResult = widenErasedCtor(spec, bytes)) {
            is BackingResult.Backed -> {
                widenResult.value?.let {
                    bytes = it
                    ctorWidened = true
                }
            }

            is BackingResult.Skipped -> {
                skipped += widenResult.reason
            }
        }
        val table = ClassMemberTable.read(bytes)
        val ready = spec.valueClassErasureForwarders
            .asSequence()
            .filterNot { "${it.name}${it.descriptor}" in table.methods }
            .mapNotNull { forwarder ->
                when (val result = resolve(forwarder, table)) {
                    is BackingResult.Backed -> {
                        forwarder to result.value
                    }

                    is BackingResult.Skipped -> {
                        skipped += result.reason
                        null
                    }
                }
            }.toList()
        if (ready.isEmpty() && !ctorWidened) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable value-class erasure forwarders; skipped",
            )
        }
        val augmentedRoot = if (ready.isEmpty()) {
            bytes
        } else {
            ClassFileEditor.augment(bytes) {
                for ((forwarder, target) in ready) {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(this, forwarder, target)
                    }
                }
            }
        }
        return BackingResult.Backed(Applied(augmentedRoot, skipped))
    }
}
