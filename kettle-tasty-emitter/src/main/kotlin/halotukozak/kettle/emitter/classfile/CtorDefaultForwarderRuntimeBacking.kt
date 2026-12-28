package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.CtorDefaultForwarder]: a
 * reduced-arity constructor overload's runtime backing patches a real, kotlinc-compiled root class
 * DIRECTLY with a brand-new, ordinary INSTANCE `<init>`. Measured ABI ([ConstructorDefaultGroundTruthTest][
 * halotukozak.kettle.plugin.ConstructorDefaultGroundTruthTest]): kotlinc compiles a defaulted PRIMARY-constructor
 * parameter exactly the way it compiles a defaulted function — a synthetic SECOND `<init>` carrying a
 * trailing `int` mask + `kotlin.jvm.internal.DefaultConstructorMarker` — EXCEPT that overload is reached by
 * `INVOKESPECIAL` constructor chaining, never `INVOKESTATIC` (a JVM `<init>` can never be `INVOKESTATIC`d,
 * so no `<init>$default` static method ever exists). This is [DefaultForwarderRuntimeBacking]'s constructor
 * sibling: same `verify` posture (never trust a computed descriptor over the real class file; return a
 * human-readable skip reason, never crash), same `pushDummy` table, same mask-driven interleaving loop,
 * different final invoke.
 */
internal object CtorDefaultForwarderRuntimeBacking {
    /* [apply]'s payload (patches a real root class directly, exactly like [DefaultForwarderRuntimeBacking]).
     *  `rootBytes` is the augmented root class. */

    /** `<init>` descriptor -> true when declared NON-static (an `<init>` is never static; kept for symmetry
     *  with `DefaultForwarderRuntimeBacking.readStaticMembers`'s own shape), built via the shared
     *  `readDeclaredMembers` walker. */
    private fun readInstanceInitDescriptors(classBytes: ByteArray): Map<Descriptor, Boolean> = buildMap {
        ClassReader(classBytes).visit(
            onMethod = { access, name, descriptor ->
                if (name.isConstructor) this[descriptor] = !access.isStatic
            },
        )
    }

    /**
     * Verifies [forwarder]'s real marker+mask `<init>` genuinely exists on [rootClassBytes] as a NON-static
     * constructor with the expected descriptor — the DESCRIPTOR SAFETY RULE every runtime-backing file in
     * this package follows: never trust a computed descriptor over the real class file. Returns a
     * human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(forwarder: RuntimeBackingSpec.CtorDefaultForwarder, rootClassBytes: ByteArray?): String? = reason {
        assume(rootClassBytes != null) {
            "kettle: a ctor-default forwarder targets a class with no compiled class file; skipped"
        }
        when (readInstanceInitDescriptors(rootClassBytes)[forwarder.defaultCtorDescriptor]) {
            null -> {
                abort {
                    "kettle: expected a real <init>${forwarder.defaultCtorDescriptor}, but the root class " +
                        "declares no such member (the real marker+mask constructor genuinely does not " +
                        "exist); skipped"
                }
            }

            false -> {
                abort {
                    "kettle: expected <init>${forwarder.defaultCtorDescriptor} to be a non-static " +
                        "constructor (a JVM <init> can never be static); skipped"
                }
            }

            true -> {}
        }
    }

    /**
     * Emits [forwarder]'s whole `<init>` body into [this@emitBody]: `ALOAD 0` (this new constructor's own receiver,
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
    fun MethodVisitor.emitBody(forwarder: RuntimeBackingSpec.CtorDefaultForwarder, rootInternalName: JvmInternalName) {
        visitVarInsn(Opcode.ALOAD, 0)
        invokeMarkerMaskConstructor(forwarder, rootInternalName)
        visitInsn(Opcode.RETURN)
    }

    /**
     * Emits a companion `apply` body for [forwarder]: allocates [rootInternalName], then initializes it through
     * the same marker+mask `<init>` call [emitBody] makes, and returns the new instance. The supplied arguments
     * start at slot 1 because slot 0 is the companion module, exactly as slot 0 is `this` in [emitBody].
     */
    fun MethodVisitor.emitApplyBody(
        forwarder: RuntimeBackingSpec.CtorDefaultForwarder,
        rootInternalName: JvmInternalName,
    ) {
        visitTypeInsn(Opcode.NEW, rootInternalName)
        visitInsn(Opcode.DUP)
        invokeMarkerMaskConstructor(forwarder, rootInternalName)
        visitInsn(Opcode.ARETURN)
    }

    private fun MethodVisitor.invokeMarkerMaskConstructor(
        forwarder: RuntimeBackingSpec.CtorDefaultForwarder,
        rootInternalName: JvmInternalName,
    ) {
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
        val suppliedTypes = Type.getArgumentTypes(forwarder.descriptor)
        var slot = 1
        var suppliedIndex = 0
        var droppedIndex = 0
        repeat(originalParamCount) { i ->
            if (forwarder.mask and (1 shl i) != 0) {
                pushDummy(forwarder.droppedParamDescriptors[droppedIndex])
                droppedIndex++
            } else {
                val suppliedType = suppliedTypes[suppliedIndex++]
                visitVarInsn(suppliedType.getOpcode(Opcode.ILOAD), slot)
                slot += suppliedType.size
                // a generic value class arrives boxed; kotlinc's constructor takes its erased underlying type
                if (suppliedType != originalArgTypes[i]) {
                    visitMethodInsn(
                        Opcode.INVOKEVIRTUAL,
                        suppliedType.internalName,
                        NES("unbox-impl"),
                        Descriptor("()${originalArgTypes[i].descriptor}"),
                        false,
                    )
                }
            }
        }
        visitLdcInsn(if (forwarder.leadingOuter) forwarder.mask ushr 1 else forwarder.mask)
        visitInsn(Opcode.ACONST_NULL)
        visitMethodInsn(
            Opcode.INVOKESPECIAL,
            rootInternalName,
            CONSTRUCTOR_NAME,
            forwarder.defaultCtorDescriptor,
            false,
        )
    }

    /**
     * [RuntimeBackingSpec.CtorDefaultForward] only: augments [rootClassBytes] (kotlinc's real,
     * already-compiled root class) directly with one new INSTANCE `<init>` per
     * [RuntimeBackingSpec.CtorDefaultForward.ctorDefaultForwarders] entry. Each entry is independently [verify]d against
     * [rootClassBytes] itself (the marker+mask `<init>` it targets lives on the very class being patched)
     * before being emitted; a failing one is SKIPPED with a reason, never emitted as bytecode that lies,
     * and never aborts the others.
     */
    fun apply(
        spec: RuntimeBackingSpec.CtorDefaultForward,
        rootClassBytes: ByteArray,
    ): BackingResult<RootBytesWithSkips> {
        val skipped = mutableListOf<String>()
        val ok = spec.ctorDefaultForwarders.filter { forwarder ->
            verify(forwarder, rootClassBytes)?.also { skipped += it } == null
        }
        return when {
            ok.isEmpty() -> {
                BackingResult.Skipped(
                    skipped.firstOrNull()
                        ?: "kettle: ${spec.rootInternalName} has no representable ctor-default forwarders; skipped",
                )
            }

            else -> {
                val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
                    for (forwarder in ok) {
                        method(CONSTRUCTOR_NAME, forwarder.descriptor) {
                            emitBody(forwarder, spec.rootInternalName)
                        }
                    }
                }
                BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped))
            }
        }
    }
}
