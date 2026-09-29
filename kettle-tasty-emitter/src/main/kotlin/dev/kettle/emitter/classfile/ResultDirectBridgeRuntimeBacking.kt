package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.ResultDirectBridge]: a
 * direct-position `kotlin.Result<T>` box/unbox bridge is the IDENTICAL bytecode shape whether it lands on
 * a Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s own
 * [RuntimeBackingSpec.resultDirectBridges]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingKind.RESULT_DIRECT_BRIDGE], this file's own [apply]) -- only the TARGET class differs,
 * never the body shape. [OperatorAliasRuntimeBacking] is this file's own template -- structurally the SAME
 * shared-body/direct-root-patch pattern, with two extra bytecode steps: an `unbox-impl` INVOKEVIRTUAL
 * before the real call on each bridged parameter, and a `box-impl` INVOKESTATIC after it when the return
 * position is bridged.
 *
 * Real kotlinc never boxes a DIRECT, non-nullable `kotlin.Result<T>` position itself (a bare
 * `java.lang.Object` descriptor, no `box-impl`/`unbox-impl` call anywhere in its compiled body) -- this new
 * method's OWN descriptor is the TASTY-declared one (real `kotlin.Result[T]`), but it calls the real host
 * under [RuntimeBackingSpec.ResultDirectBridge.hostDescriptor] (bare `Object` at every bridged position).
 *
 * DESCRIPTOR SAFETY RULE (this whole file set's own standing discipline, restated here verbatim from
 * [OperatorAliasRuntimeBacking]'s own KDoc): NEVER trust a computed descriptor over the real class file --
 * always read the real host class bytes and verify the target method genuinely exists with the exact
 * expected descriptor before emitting a call to it; skip with a human-readable reason otherwise, never
 * crash, never emit a call to a method that doesn't exist.
 */
internal object ResultDirectBridgeRuntimeBacking {
    /** [apply]'s payload, for [RuntimeBackingKind.RESULT_DIRECT_BRIDGE] (patches a real root class
     *  directly). [rootBytes] is the augmented root class. */
    class Applied(val rootBytes: ByteArray, val skipped: List<String>)

    private const val RESULT_INTERNAL_NAME = "kotlin/Result"
    private const val BOX_IMPL_DESCRIPTOR = "(Ljava/lang/Object;)Lkotlin/Result;"
    private const val UNBOX_IMPL_DESCRIPTOR = "()Ljava/lang/Object;"
    private const val COROUTINE_SUSPENDED_OWNER = "kotlin/coroutines/intrinsics/IntrinsicsKt"
    private const val GET_COROUTINE_SUSPENDED_DESCRIPTOR = "()Ljava/lang/Object;"

    /**
     * Substitutes `Ljava/lang/Object;` at [paramIndices] -- 0-based positions in [descriptor]'s own
     * parameter list -- the same Object erasure kotlinc applies to a direct, non-nullable
     * `kotlin.Result<T>` position at an ORDINARY function's own bridge ([emitBody]'s own bare-`Object`
     * [RuntimeBackingSpec.ResultDirectBridge.hostDescriptor]). Used by a suspend forwarder's own
     * host-descriptor computation (`RuntimeBackingSpec.facadeForwarders`'s `suspendForwarders` builder):
     * unlike the ordinary case, a suspend forwarder's real RETURN position never diverges (both facade and
     * host are already bare `Object` -- see [RuntimeBackingKind.SUSPEND_FORWARD]'s own KDoc) -- only a
     * bridged PARAMETER position ever needs this substitution there. Returns [descriptor] unchanged when
     * [paramIndices] is empty, so every non-bridged forwarder's `hostDescriptor` stays byte-identical to
     * before.
     */
    fun substituteObjectAt(descriptor: String, paramIndices: Set<Int>): String {
        if (paramIndices.isEmpty()) return descriptor
        val methodType = Type.getMethodType(descriptor)
        val params = methodType.argumentTypes.mapIndexed { index, type ->
            if (index in paramIndices) "Ljava/lang/Object;" else type.descriptor
        }
        return "(${params.joinToString("")})${methodType.returnType.descriptor}"
    }

    /** `INVOKEVIRTUAL kotlin/Result.unbox-impl` on the current top-of-stack value -- the identical
     *  unboxing step [emitBody] performs for an ordinary function's own bridged parameter, reused verbatim
     *  by a suspend forwarder's own parameter-loading loop ([ModuleFacadeRuntimeBacking]). */
    fun emitUnboxImpl(mv: MethodVisitor) {
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, RESULT_INTERNAL_NAME, "unbox-impl", UNBOX_IMPL_DESCRIPTOR, false)
    }

    /**
     * Emits a suspend forwarder's own synchronous fast-path return sequence -- the exact shape kotlinc's
     * own compiled `invokeSuspend` already uses for a suspend function whose declared return is a direct,
     * non-nullable `kotlin.Result<T>` (evidence/62.2-01, `SpikeKt$resultOk$1.invokeSuspend`): `DUP` the raw
     * returned value, compare it against `COROUTINE_SUSPENDED` -- `ARETURN` unchanged when it genuinely IS
     * that sentinel (the function suspended), else `box-impl` it into a real `kotlin.Result` first. Reuses
     * this file's own `box-impl` step ([RESULT_INTERNAL_NAME]/[BOX_IMPL_DESCRIPTOR], the same [emitBody]
     * uses), just wrapped in the suspend-specific conditional an ordinary function's return-position bridge
     * never needs -- [ModuleFacadeRuntimeBacking]'s own suspendForwarders loop calls this instead of its
     * plain `emitReturn` exactly when [RuntimeBackingSpec.Forwarder.resultBridgeReturn] is set.
     */
    fun emitSuspendCheckedBoxReturn(mv: MethodVisitor) {
        with(mv) {
            visitInsn(Opcodes.DUP)
            visitMethodInsn(
                Opcodes.INVOKESTATIC,
                COROUTINE_SUSPENDED_OWNER,
                "getCOROUTINE_SUSPENDED",
                GET_COROUTINE_SUSPENDED_DESCRIPTOR,
                false,
            )
            val notSuspended = Label()
            visitJumpInsn(Opcodes.IF_ACMPNE, notSuspended)
            visitInsn(Opcodes.ARETURN)
            visitLabel(notSuspended)
            visitMethodInsn(Opcodes.INVOKESTATIC, RESULT_INTERNAL_NAME, "box-impl", BOX_IMPL_DESCRIPTOR, false)
            visitInsn(Opcodes.ARETURN)
        }
    }

    /** name+descriptor -> true when declared `ACC_STATIC`, read without visiting any code -- the same
     *  deliberate duplicate idiom [OperatorAliasRuntimeBacking]/[ModuleFacadeRuntimeBacking] already use. */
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
     * Verifies [bridge]'s real host method genuinely exists on [hostClassBytes] under
     * [RuntimeBackingSpec.ResultDirectBridge.hostName]/[RuntimeBackingSpec.ResultDirectBridge.hostDescriptor]
     * with the expected staticness (the DESCRIPTOR SAFETY RULE -- see the object KDoc). Returns a
     * human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(bridge: RuntimeBackingSpec.ResultDirectBridge, hostClassBytes: ByteArray?): String? {
        if (hostClassBytes == null) {
            return "kettle: ${bridge.name} Result direct-position bridge for '${bridge.hostName}' targets " +
                "${bridge.hostInternalName}, which has no compiled class file; skipped"
        }
        val expectStatic = bridge.receiverSource == DefaultReceiverSource.NONE
        val key = "${bridge.hostName}${bridge.hostDescriptor}"
        return when (val actualStatic = readStaticMembers(hostClassBytes)[key]) {
            null -> {
                "kettle: expected ${bridge.hostInternalName}.$key, but that host declares no such member " +
                    "(the real, bare-Object-descriptor method genuinely does not exist); skipped"
            }

            else -> {
                if (actualStatic != expectStatic) {
                    "kettle: expected ${bridge.hostInternalName}.$key to be " +
                        "${if (expectStatic) "static" else "an instance method"}, but it is " +
                        "${if (actualStatic) "static" else "an instance method"}; skipped"
                } else {
                    null
                }
            }
        }
    }

    /**
     * Emits [bridge]'s whole method body into [mv]: obtain the real receiver (per
     * [RuntimeBackingSpec.ResultDirectBridge.receiverSource]), load every parameter from local slots --
     * `INVOKEVIRTUAL kotlin/Result.unbox-impl` on each one whose index is in
     * [RuntimeBackingSpec.ResultDirectBridge.paramBridgedIndices] first -- call the real host method under
     * [RuntimeBackingSpec.ResultDirectBridge.hostDescriptor] (bare `Object` at every bridged position),
     * `INVOKESTATIC kotlin/Result.box-impl` on the raw result when
     * [RuntimeBackingSpec.ResultDirectBridge.returnBridged], and return -- [descriptor]'s own return type
     * (never [hostDescriptor]'s, which is bare `Object` exactly where [descriptor]'s is `Lkotlin/Result;`).
     */
    fun emitBody(mv: MethodVisitor, bridge: RuntimeBackingSpec.ResultDirectBridge) {
        with(mv) {
            when (bridge.receiverSource) {
                DefaultReceiverSource.NONE -> {}

                DefaultReceiverSource.ALOAD_THIS -> {
                    visitVarInsn(Opcodes.ALOAD, 0)
                }

                DefaultReceiverSource.GETSTATIC_INSTANCE -> {
                    visitFieldInsn(
                        Opcodes.GETSTATIC,
                        bridge.hostInternalName,
                        "INSTANCE",
                        "L${bridge.hostInternalName};",
                    )
                }

                DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> {
                    visitFieldInsn(
                        Opcodes.GETSTATIC,
                        requireNotNull(bridge.companionOuterInternalName) {
                            "${bridge.name}: GETSTATIC_COMPANION_FIELD needs a companionOuterInternalName"
                        },
                        requireNotNull(bridge.companionFieldName) {
                            "${bridge.name}: GETSTATIC_COMPANION_FIELD needs a companionFieldName"
                        },
                        "L${bridge.hostInternalName};",
                    )
                }

                // A ResultDirectBridge never actually carries LOAD_LEADING_PARAM in practice -- an
                // extension function's own receiver is threaded as an ordinary leading parameter already
                // covered by def.params/resultBridgeParamIndices, never a separate receiver clause here.
                // This branch exists only so the shared DefaultReceiverSource `when` stays exhaustive.
                DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                    error("${bridge.name}: ResultDirectBridge never carries LOAD_LEADING_PARAM")
                }
            }

            var slot = 1
            Type.getArgumentTypes(bridge.descriptor).forEachIndexed { index, argType ->
                visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
                if (index in bridge.paramBridgedIndices) {
                    visitMethodInsn(Opcodes.INVOKEVIRTUAL, RESULT_INTERNAL_NAME, "unbox-impl", UNBOX_IMPL_DESCRIPTOR, false)
                }
                slot += argType.size
            }

            val invokeOpcode = if (bridge.receiverSource == DefaultReceiverSource.NONE) {
                Opcodes.INVOKESTATIC
            } else {
                Opcodes.INVOKEVIRTUAL
            }
            visitMethodInsn(invokeOpcode, bridge.hostInternalName, bridge.hostName, bridge.hostDescriptor, false)

            if (bridge.returnBridged) {
                visitMethodInsn(Opcodes.INVOKESTATIC, RESULT_INTERNAL_NAME, "box-impl", BOX_IMPL_DESCRIPTOR, false)
            }
            visitInsn(Type.getReturnType(bridge.descriptor).getOpcode(Opcodes.IRETURN))
        }
    }

    /**
     * [RuntimeBackingKind.RESULT_DIRECT_BRIDGE] only: augments [rootClassBytes] (kotlinc's real,
     * already-compiled root class) directly with one new INSTANCE method per
     * [RuntimeBackingSpec.resultDirectBridges] entry -- for an ordinary Kotlin class member method, which is
     * called straight through TASTY onto its own real root class with no facade indirection at all. Each
     * entry is independently [verify]d against [rootClassBytes] itself before being emitted; a failing one
     * is SKIPPED with a reason, never emitted as bytecode that lies, and never aborts the others.
     */
    fun apply(spec: RuntimeBackingSpec, rootClassBytes: ByteArray): BackingResult<Applied> {
        require(spec.kind == RuntimeBackingKind.RESULT_DIRECT_BRIDGE) {
            "ResultDirectBridgeRuntimeBacking.apply called with kind=${spec.kind} -- not a RESULT_DIRECT_BRIDGE spec"
        }
        val skipped = mutableListOf<String>()
        val ok = spec.resultDirectBridges.filter { bridge ->
            val reason = verify(bridge, rootClassBytes)
            if (reason != null) skipped += reason
            reason == null
        }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable Result direct-position bridges; skipped",
            )
        }

        val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
            ok.forEach { bridge ->
                method(bridge.name, bridge.descriptor) {
                    emitBody(this, bridge)
                }
            }
        }
        return BackingResult.Backed(Applied(augmentedRoot, skipped))
    }
}
