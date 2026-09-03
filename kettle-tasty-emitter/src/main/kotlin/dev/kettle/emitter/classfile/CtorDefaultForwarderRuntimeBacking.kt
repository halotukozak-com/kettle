package dev.kettle.emitter.classfile

// DEFARG-03, ctor default abi: marker-mask (14-DEFARG-VERDICT.md)

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.CtorDefaultForwarder] (DEFARG-03,
 * Phase 14): a reduced-arity constructor overload's runtime backing patches a real, kotlinc-compiled root
 * class DIRECTLY with a brand-new, ordinary INSTANCE `<init>` — [ConstructorDefaultGroundTruthTest][
 * dev.kettle.plugin.ConstructorDefaultGroundTruthTest] measures the ABI this body relies on
 * (`14-DEFARG-VERDICT.md`, `ctor default abi: marker-mask`): kotlinc compiles a defaulted PRIMARY-
 * constructor parameter exactly the way it compiles a defaulted function — a synthetic SECOND `<init>`
 * carrying a trailing `int` mask + `kotlin.jvm.internal.DefaultConstructorMarker` — EXCEPT that overload is
 * reached by `INVOKESPECIAL` constructor chaining, never `INVOKESTATIC` (a JVM `<init>` can never be
 * `INVOKESTATIC`d, so no `<init>$default` static method ever exists). This is [DefaultForwarderRuntimeBacking]'s
 * constructor sibling: same `verify` posture (never trust a computed descriptor over the real class file;
 * return a human-readable skip reason, never crash), same `pushDummy` table, same mask-driven interleaving
 * loop, different final invoke.
 */
internal object CtorDefaultForwarderRuntimeBacking {
    /** What [apply] produced (patches a real root class directly, exactly like [DefaultForwarderRuntimeBacking]). */
    sealed interface BackingResult {
        /** [rootBytes] is the augmented root class. */
        data class Backed(
            val rootBytes: ByteArray,
            val skipped: List<String>,
        ) : BackingResult

        /** [reason] is a human-readable explanation, safe to print in a build log. */
        data class Skipped(
            val reason: String,
        ) : BackingResult
    }

    /** `<init>` descriptor -> true when declared NON-static (an `<init>` is never static; kept for symmetry
     *  with [DefaultForwarderRuntimeBacking.readStaticMembers]'s own idiom), read without visiting any code.
     *  A deliberate, documented duplicate, not a visibility widening. */
    private fun readInstanceInitDescriptors(classBytes: ByteArray): Map<String, Boolean> {
        val members = mutableMapOf<String, Boolean>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name == "<init>") members[descriptor] = access and Opcodes.ACC_STATIC == 0
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? = null
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return members
    }

    /**
     * Verifies [forwarder]'s real marker+mask `<init>` genuinely exists on [rootClassBytes] as a NON-static
     * constructor with the expected descriptor — the DESCRIPTOR SAFETY RULE every runtime-backing file in
     * this package follows: never trust a computed descriptor over the real class file. Returns a
     * human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(
        forwarder: RuntimeBackingSpec.CtorDefaultForwarder,
        rootClassBytes: ByteArray?,
    ): String? {
        if (rootClassBytes == null) {
            return "kettle: a ctor-default forwarder targets a class with no compiled class file; skipped"
        }
        return when (readInstanceInitDescriptors(rootClassBytes)[forwarder.defaultCtorDescriptor]) {
            null ->
                "kettle: expected a real <init>${forwarder.defaultCtorDescriptor}, but the root class " +
                    "declares no such member (the real marker+mask constructor genuinely does not exist); skipped"
            false ->
                "kettle: expected <init>${forwarder.defaultCtorDescriptor} to be a non-static constructor " +
                    "(a JVM <init> can never be static); skipped"
            true -> null
        }
    }

    /** The JVM-correct zero/null dummy for a DROPPED parameter's [descriptor] — the real value is never read
     *  (measured by `ConstructorDefaultGroundTruthTest`), so any same-shaped value is safe to push. A
     *  deliberate, documented duplicate of [DefaultForwarderRuntimeBacking.pushDummy]. */
    private fun MethodVisitor.pushDummy(descriptor: String) {
        when (descriptor) {
            "J" -> visitInsn(Opcodes.LCONST_0)
            "F" -> visitInsn(Opcodes.FCONST_0)
            "D" -> visitInsn(Opcodes.DCONST_0)
            "I", "Z", "B", "S", "C" -> visitInsn(Opcodes.ICONST_0)
            else -> visitInsn(Opcodes.ACONST_NULL)
        }
    }

    /**
     * Emits [forwarder]'s whole `<init>` body into [mv]: `ALOAD 0` (this new constructor's own receiver,
     * being built), then reconstruct kotlinc's real marker+mask argument list by walking the ORIGINAL
     * constructor-parameter positions — at each dropped (mask-bit-set) position push a correctly-shaped
     * dummy, at each kept position load the next supplied local slot (advancing the slot counter by the
     * real JVM argument size) — then push [RuntimeBackingSpec.CtorDefaultForwarder.mask], push a `null`
     * `DefaultConstructorMarker`, `INVOKESPECIAL` [rootInternalName]'s own real marker+mask `<init>`, and
     * `RETURN` (a constructor never returns a value). Slot 0 is always `this`; supplied params start at
     * slot 1, exactly mirroring [DefaultForwarderRuntimeBacking.emitBody]'s own interleaving loop (copied
     * structurally, only the final invoke differs: `INVOKESPECIAL` into a real second `<init>`, never
     * `INVOKESTATIC` into a static `$default` — no such method ever exists for a constructor).
     */
    fun emitBody(
        mv: MethodVisitor,
        forwarder: RuntimeBackingSpec.CtorDefaultForwarder,
        rootInternalName: String,
    ) {
        with(mv) {
            visitVarInsn(Opcodes.ALOAD, 0)

            val originalArgTypes = Type.getArgumentTypes(forwarder.defaultCtorDescriptor)
            // The real marker+mask <init>'s trailing two arguments are always (int mask, DefaultConstructorMarker).
            val originalParamCount = originalArgTypes.size - 2
            require(
                originalParamCount >= 0 &&
                    Integer.bitCount(forwarder.mask) == forwarder.droppedParamDescriptors.size,
            ) {
                "ctor-default forwarder: mask ${forwarder.mask} sets ${Integer.bitCount(forwarder.mask)} bits but " +
                    "droppedParamDescriptors has ${forwarder.droppedParamDescriptors.size} entries"
            }
            var slot = 1
            var droppedIndex = 0
            for (i in 0 until originalParamCount) {
                if (forwarder.mask and (1 shl i) != 0) {
                    pushDummy(forwarder.droppedParamDescriptors[droppedIndex])
                    droppedIndex++
                } else {
                    val argType = originalArgTypes[i]
                    visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
                    slot += argType.size
                }
            }
            visitLdcInsn(forwarder.mask)
            visitInsn(Opcodes.ACONST_NULL)
            visitMethodInsn(
                Opcodes.INVOKESPECIAL,
                rootInternalName,
                "<init>",
                forwarder.defaultCtorDescriptor,
                false,
            )
            visitInsn(Opcodes.RETURN)
        }
    }

    /**
     * [RuntimeBackingKind.CTOR_DEFAULT_FORWARD] only: augments [rootClassBytes] (kotlinc's real,
     * already-compiled root class) directly with one new INSTANCE `<init>` per
     * [RuntimeBackingSpec.ctorDefaultForwarders] entry. Each entry is independently [verify]d against
     * [rootClassBytes] itself (the marker+mask `<init>` it targets lives on the very class being patched)
     * before being emitted; a failing one is SKIPPED with a reason, never emitted as bytecode that lies,
     * and never aborts the others.
     */
    fun apply(
        spec: RuntimeBackingSpec,
        rootClassBytes: ByteArray,
    ): BackingResult {
        require(spec.kind == RuntimeBackingKind.CTOR_DEFAULT_FORWARD) {
            "CtorDefaultForwarderRuntimeBacking.apply called with kind=${spec.kind} -- not a CTOR_DEFAULT_FORWARD spec"
        }
        val skipped = mutableListOf<String>()
        val ok =
            spec.ctorDefaultForwarders.filter { forwarder ->
                val reason = verify(forwarder, rootClassBytes)
                if (reason != null) skipped += reason
                reason == null
            }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull() ?: "kettle: ${spec.rootInternalName} has no representable ctor-default forwarders; skipped",
            )
        }

        val augmentedRoot =
            ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
                ok.forEach { forwarder ->
                    method("<init>", forwarder.descriptor) {
                        emitBody(this, forwarder, spec.rootInternalName)
                    }
                }
            }
        return BackingResult.Backed(augmentedRoot, skipped)
    }
}
