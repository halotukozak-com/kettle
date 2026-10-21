package dev.kettle.emitter.classfile

import dev.kettle.util.abort
import dev.kettle.util.assume
import dev.kettle.util.reason
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.DefaultForwarder]: a
 * trailing-default-suffix overload's runtime backing is the IDENTICAL bytecode shape whether it lands on a
 * Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s
 * own [RuntimeBackingSpec.defaultForwarders]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingKind.DEFAULT_FORWARD], this file's own [apply]) — only the TARGET class differs, never
 * the body shape. [DefaultArgumentGroundTruthTest][dev.kettle.plugin.DefaultArgumentGroundTruthTest]
 * measures the `$default` ABI this body relies on: kotlinc always compiles a synthetic STATIC
 * `<name>$default(<receiver?>, <all original value-parameter types>, int mask, java.lang.Object marker)`
 * alongside the real method, and the dummy value passed for a dropped (mask-bit-set) parameter is ignored.
 */
internal object DefaultForwarderRuntimeBacking {
    /** [apply]'s payload, for [RuntimeBackingKind.DEFAULT_FORWARD] (patches a real root class directly).
     *  [rootBytes] is the augmented root class. */
    data class Applied(val rootBytes: ByteArray, val skipped: List<String>)

    /** name+descriptor -> true when declared `ACC_STATIC`, read without visiting any code — the same idiom
     *  [ModuleFacadeRuntimeBacking]/[ClassFileEditor] already use. A deliberate, documented duplicate (like
     *  [CaseClassRuntimeBacking]/[EnumRuntimeBacking]'s own `pushInt`), not a visibility widening. */
    private fun readStaticMembers(classBytes: ByteArray): Map<String, Boolean> {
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
                    members["$name$descriptor"] = access and Opcodes.ACC_STATIC != 0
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
     * Verifies [forwarder]'s real `<name>$default` genuinely exists on [hostClassBytes] as a STATIC method
     * with the expected descriptor — the DESCRIPTOR SAFETY RULE every other runtime-backing file in this
     * package follows: never trust a computed descriptor over the real class file. Returns a human-readable
     * skip reason, or null when it is safe to emit. A missing `$default` on the given host is a defensive
     * backstop, never a crash — [apply] retries against `$DefaultImpls` before finally skipping.
     */
    fun verify(forwarder: RuntimeBackingSpec.DefaultForwarder, hostClassBytes: ByteArray?): String? = reason {
        assume(hostClassBytes != null) {
            $$"kettle: $${forwarder.hostName}$default forwarder targets $${forwarder.hostInternalName}, " +
                "which has no compiled class file; skipped"
        }
        val key = $$"$${forwarder.hostName}$default$${forwarder.defaultMethodDescriptor}"
        when (readStaticMembers(hostClassBytes)[key]) {
            null -> {
                abort {
                    "kettle: expected ${forwarder.hostInternalName}.$key, but that host declares no such " +
                        $$"member (the real $default method genuinely does not exist -- most likely an " +
                        "abstract member); skipped"
                }
            }

            false -> {
                abort {
                    "kettle: expected ${forwarder.hostInternalName}.$key to be static (kotlinc's own " +
                        $$"$default convention); skipped"
                }
            }

            true -> {}
        }
    }

    /** The JVM-correct zero/null dummy for a DROPPED parameter's [descriptor] — the real value is never read
     *  (measured by `DefaultArgumentGroundTruthTest`), so any same-shaped value is safe to push. */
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
     * Emits [forwarder]'s whole method body into [this@emitBody]: obtain the `$default` receiver argument (if any, per
     * [RuntimeBackingSpec.DefaultForwarder.receiverSource]), then reconstruct the real `$default` argument
     * list by walking the ORIGINAL value-parameter positions — at each dropped (mask-bit-set) position push
     * a correctly-shaped dummy, at each kept position load the next supplied local slot (advancing the slot
     * counter by the real JVM argument size) — then push the mask, push a `null` marker, `INVOKESTATIC` the
     * real `$default`, and return its result directly (same return type, no conversion). Slot 0 is always
     * this NEW method's own `this` (every default-forwarder method is an INSTANCE method, whether it lands
     * on a facade/module/companion class or directly on a real root class); the supplied params start at
     * slot 1, UNLESS [DefaultReceiverSource.LOAD_LEADING_PARAM] itself occupies slot 1 as this NEW method's
     * own leading declared parameter — every other [RuntimeBackingSpec.DefaultReceiverSource] pushes its
     * receiver argument onto the operand stack instead, never consuming a local slot.
     *
     * Dummies MUST be interleaved at each dropped parameter's ORIGINAL declaration position, not appended
     * at the end. For a strict TRAILING drop the "walk original positions" order and an "all supplied, then
     * all dropped-at-the-end" order coincide, so the emitted bytecode is identical either way (see
     * `DefaultForwarderRuntimeBackingTest`'s `TRAILING_DROP_INSTRUCTIONS`). For a NON-trailing drop the two
     * orders differ, and appending dummies at the end would call `$default` with permuted arguments — a
     * silently wrong result whenever the permuted parameters share a JVM type, a `VerifyError` otherwise.
     */
    fun MethodVisitor.emitBody(forwarder: RuntimeBackingSpec.DefaultForwarder, hostIsInterface: Boolean = false) {
        val defaultArgTypes = Type.getArgumentTypes(forwarder.defaultMethodDescriptor)

        when (forwarder.receiverSource) {
            DefaultReceiverSource.NONE -> {}

            DefaultReceiverSource.ALOAD_THIS -> {
                visitVarInsn(Opcodes.ALOAD, 0)
            }

            DefaultReceiverSource.GETSTATIC_INSTANCE -> {
                visitFieldInsn(
                    Opcodes.GETSTATIC,
                    forwarder.hostInternalName,
                    "INSTANCE",
                    "L${forwarder.hostInternalName};",
                )
            }

            DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> {
                visitFieldInsn(
                    Opcodes.GETSTATIC,
                    requireNotNull(forwarder.companionOuterInternalName) {
                        "${forwarder.name}: GETSTATIC_COMPANION_FIELD needs a companionOuterInternalName"
                    },
                    requireNotNull(forwarder.companionFieldName) {
                        "${forwarder.name}: GETSTATIC_COMPANION_FIELD needs a companionFieldName"
                    },
                    "L${forwarder.hostInternalName};",
                )
            }

            // This new method's OWN first declared parameter (local slot 1, exactly where a receiver
            // parameter lands on an instance method whose slot 0 is `this`) IS the receiver -- never
            // `this`/`GETSTATIC`, the only shapes every other case above reads from.
            DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                visitVarInsn(defaultArgTypes[0].getOpcode(Opcodes.ILOAD), 1)
            }
        }

        val receiverCount = if (forwarder.receiverSource == DefaultReceiverSource.NONE) 0 else 1
        // `$default`'s trailing two arguments are always (int mask, java.lang.Object marker).
        val originalParamCount = defaultArgTypes.size - receiverCount - 2
        require(
            originalParamCount >= 0 &&
                Integer.bitCount(forwarder.mask) == forwarder.droppedParamDescriptors.size,
        ) {
            "${forwarder.name}: mask ${forwarder.mask} sets ${Integer.bitCount(forwarder.mask)} bits but " +
                "droppedParamDescriptors has ${forwarder.droppedParamDescriptors.size} entries"
        }
        var slot = 1 +
            (if (forwarder.receiverSource == DefaultReceiverSource.LOAD_LEADING_PARAM) defaultArgTypes[0].size else 0)
        var droppedIndex = 0
        for (i in 0 until originalParamCount) {
            if (forwarder.mask and (1 shl i) != 0) {
                pushDummy(forwarder.droppedParamDescriptors[droppedIndex])
                droppedIndex++
            } else {
                val argType = defaultArgTypes[receiverCount + i]
                visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
                slot += argType.size
            }
        }
        visitLdcInsn(forwarder.mask)
        visitInsn(Opcodes.ACONST_NULL)
        visitMethodInsn(
            Opcodes.INVOKESTATIC,
            forwarder.hostInternalName,
            $$"$${forwarder.hostName}$default",
            forwarder.defaultMethodDescriptor,
            hostIsInterface,
        )
        visitInsn(Type.getReturnType(forwarder.defaultMethodDescriptor).getOpcode(Opcodes.IRETURN))
    }

    /**
     * [RuntimeBackingKind.DEFAULT_FORWARD] only: augments [rootClassBytes] (kotlinc's real, already-compiled
     * root class) directly with one new INSTANCE method per [RuntimeBackingSpec.defaultForwarders] entry —
     * for an ordinary Kotlin class/interface member's trailing-default-suffix overload, which is called
     * straight through TASTY onto its own real root class with no facade indirection at all. Each entry is
     * first [verify]d against [rootClassBytes] itself (the `$default` it targets normally lives on the very
     * class/interface being patched); when that fails, it is retried against
     * `<rootInternalName>$DefaultImpls` via [hostClassBytes] — kotlinc's own `-Xjvm-default=disable` legacy
     * shape moves an interface's static `$default` bridge there instead (measured: `AbstractMemberDefault
     * GroundTruthTest`). A forwarder failing BOTH still emitted as bytecode that lies, and never aborts the
     * others.
     *
     * The augmented method's `INVOKESTATIC` is interface-flagged exactly when its FINAL host (after any
     * `$DefaultImpls` retry) is an interface — always `false` for the `$DefaultImpls` fallback itself,
     * which is an ordinary final class, never an interface.
     */
    fun apply(
        spec: RuntimeBackingSpec,
        rootClassBytes: ByteArray,
        hostClassBytes: (String) -> ByteArray? = { null },
    ): BackingResult<Applied> {
        require(spec.kind == RuntimeBackingKind.DEFAULT_FORWARD) {
            "DefaultForwarderRuntimeBacking.apply called with kind=${spec.kind} -- not a DEFAULT_FORWARD spec"
        }
        val rootIsInterface = ClassReader(rootClassBytes).access and Opcodes.ACC_INTERFACE != 0
        val skipped = mutableListOf<String>()
        val ok = spec.defaultForwarders.mapNotNull { forwarder ->
            val rootReason = verify(forwarder, rootClassBytes)
                ?: return@mapNotNull forwarder to
                    (rootIsInterface && forwarder.hostInternalName == spec.rootInternalName)
            val defaultImplsHost = $$"$${spec.rootInternalName}$DefaultImpls"
            val fallback = forwarder.copy(hostInternalName = defaultImplsHost)
            val fallbackReason = verify(fallback, hostClassBytes(defaultImplsHost))
            if (fallbackReason == null) {
                fallback to false
            } else {
                skipped += rootReason
                null
            }
        }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable default forwarders; skipped",
            )
        }

        val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
            for ((forwarder, hostIsInterface) in ok) {
                method(forwarder.name, forwarder.descriptor) {
                    this.emitBody(forwarder, hostIsInterface = hostIsInterface)
                }
            }
        }
        return BackingResult.Backed(Applied(augmentedRoot, skipped))
    }
}
