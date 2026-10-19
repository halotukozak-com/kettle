package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.BOX_IMPL_DESCRIPTOR
import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.RESULT_INTERNAL_NAME
import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.readStaticMembers
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.DirectBoxBridge]: a
 * direct-position `kotlin.Result<T>` box/unbox bridge is the IDENTICAL bytecode shape whether it lands on
 * a Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s own
 * [RuntimeBackingSpec.directBoxBridges]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingKind.DIRECT_BOX_BRIDGE], this file's own [apply]) -- only the TARGET class differs,
 * never the body shape. [OperatorAliasRuntimeBacking] is this file's own template -- structurally the SAME
 * shared-body/direct-root-patch pattern, with two extra bytecode steps: an `unbox-impl` INVOKEVIRTUAL
 * before the real call on each bridged parameter, and a `box-impl` INVOKESTATIC after it when the return
 * position is bridged.
 *
 * Real kotlinc never boxes a DIRECT, non-nullable `kotlin.Result<T>` position itself (a bare
 * `java.lang.Object` descriptor, no `box-impl`/`unbox-impl` call anywhere in its compiled body) -- this new
 * method's OWN descriptor is the TASTY-declared one (real `kotlin.Result[T]`), but it calls the real host
 * under [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor] (bare `Object` at every bridged position).
 *
 * DESCRIPTOR SAFETY RULE (this whole file set's own standing discipline, restated here verbatim from
 * [OperatorAliasRuntimeBacking]'s own KDoc): NEVER trust a computed descriptor over the real class file --
 * always read the real host class bytes and verify the target method genuinely exists with the exact
 * expected descriptor before emitting a call to it; skip with a human-readable reason otherwise, never
 * crash, never emit a call to a method that doesn't exist.
 */
internal object DirectBoxBridgeRuntimeBacking {
    /** [apply]'s payload, for [RuntimeBackingKind.DIRECT_BOX_BRIDGE] (patches a real root class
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
     * [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor]). Used by a suspend forwarder's own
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
    fun MethodVisitor.emitUnboxImpl() {
        visitMethodInsn(Opcodes.INVOKEVIRTUAL, RESULT_INTERNAL_NAME, "unbox-impl", UNBOX_IMPL_DESCRIPTOR, false)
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
     * plain `emitReturn` exactly when [RuntimeBackingSpec.Forwarder.directBridgeReturn] is set.
     */
    fun MethodVisitor.emitSuspendCheckedBoxReturn() {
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
     * [RuntimeBackingSpec.DirectBoxBridge.hostName]/[RuntimeBackingSpec.DirectBoxBridge.hostDescriptor]
     * with the expected staticness (the DESCRIPTOR SAFETY RULE -- see the object KDoc). Returns a
     * human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(bridge: RuntimeBackingSpec.DirectBoxBridge, hostClassBytes: ByteArray?): String? {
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

    /** True when [bridge]'s own real target ([RuntimeBackingSpec.DirectBoxBridge.hostName]/
     *  [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor] on [hostClassBytes]) is declared `ACC_PUBLIC` --
     *  read fresh, no code visited. See [InlineBodyTransplantRuntimeBacking]'s own KDoc for why this
     *  matters: a real, measured `IllegalAccessError` (`kotlin.Result.Companion.success`/`.failure`, both
     *  `public inline fun` whose compiled JVM method is `private`) happens exactly when a bridge's target is
     *  NOT public and [emitBody] is used anyway. */
    fun isPublicTarget(bridge: RuntimeBackingSpec.DirectBoxBridge, hostClassBytes: ByteArray): Boolean {
        val key = "${bridge.hostName}${bridge.hostDescriptor}"
        var found = false
        ClassReader(hostClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    n: String,
                    d: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if ("$n$d" == key && access and Opcodes.ACC_PUBLIC != 0) found = true
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    /**
     * Emits [bridge]'s body from an already-[InlineBodyTransplantRuntimeBacking]-captured instruction list
     * (the real target was NOT public -- [isPublicTarget] false -- so [emitBody]'s own
     * `GETSTATIC`/`INVOKEVIRTUAL` call is replaced by replaying the target's own real, compiled
     * instructions directly) plus the SAME trailing `box-impl`/return steps [emitBody] itself uses when
     * [RuntimeBackingSpec.DirectBoxBridge.returnBridged] -- shared so a caller building a transplanted
     * bridge never needs this file's own private box-impl constants.
     */
    fun MethodVisitor.emitTransplantedBody(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        ops: List<MethodVisitor.() -> Unit>,
    ) {
        ops.forEach { it() }
        if (bridge.returnBridged) {
            visitMethodInsn(Opcodes.INVOKESTATIC, RESULT_INTERNAL_NAME, "box-impl", BOX_IMPL_DESCRIPTOR, false)
        }
        visitInsn(Type.getReturnType(bridge.descriptor).getOpcode(Opcodes.IRETURN))
    }

    /**
     * Emits [bridge]'s whole method body into [this@emitBody]: obtain the real receiver (per
     * [RuntimeBackingSpec.DirectBoxBridge.receiverSource]), load every parameter from local slots --
     * `INVOKEVIRTUAL kotlin/Result.unbox-impl` on each one whose index is in
     * [RuntimeBackingSpec.DirectBoxBridge.paramBridgedIndices] first -- call the real host method under
     * [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor] (bare `Object` at every bridged position),
     * `INVOKESTATIC kotlin/Result.box-impl` on the raw result when
     * [RuntimeBackingSpec.DirectBoxBridge.returnBridged], and return -- [descriptor]'s own return type
     * (never [hostDescriptor]'s, which is bare `Object` exactly where [descriptor]'s is `Lkotlin/Result;`).
     */
    fun MethodVisitor.emitBody(bridge: RuntimeBackingSpec.DirectBoxBridge, hostIsInterface: Boolean = false) {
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

            // A DirectBoxBridge never actually carries LOAD_LEADING_PARAM in practice -- the real
            // receiver and any context parameters are ordinary LEADING entries of this bridge's own
            // descriptor (RuntimeBackingSpec.buildDirectBoxBridge builds the full context+receiver+params+
            // trailing list), loaded by the parameter loop below exactly like any other position, never a
            // separate receiver clause here. This branch exists only so the shared DefaultReceiverSource
            // `when` stays exhaustive.
            DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                error("${bridge.name}: DirectBoxBridge never carries LOAD_LEADING_PARAM")
            }
        }

        var slot = 1
        Type.getArgumentTypes(bridge.descriptor).forEachIndexed { index, argType ->
            visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
            if (index in bridge.paramBridgedIndices) {
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    RESULT_INTERNAL_NAME,
                    "unbox-impl",
                    UNBOX_IMPL_DESCRIPTOR,
                    false,
                )
            }
            slot += argType.size
        }

        // ALOAD_THIS means the real target lives on THIS SAME class -- for RuntimeBackingKind
        // .DIRECT_BOX_BRIDGE's own root-direct patch, that class can itself be an INTERFACE (e.g.
        // kotlin.coroutines.Continuation), where the target is one of the interface's own (possibly
        // still abstract) methods. invokevirtual may never reference a method declared on an
        // interface -- only invokeinterface may; GETSTATIC_*-sourced receivers (a companion/module
        // facade) are always a real, concrete, non-interface class, so they keep invokevirtual.
        val targetIsInterfaceMethod = bridge.receiverSource == DefaultReceiverSource.ALOAD_THIS && hostIsInterface
        val invokeOpcode = when {
            bridge.receiverSource == DefaultReceiverSource.NONE -> Opcodes.INVOKESTATIC
            targetIsInterfaceMethod -> Opcodes.INVOKEINTERFACE
            else -> Opcodes.INVOKEVIRTUAL
        }
        visitMethodInsn(
            invokeOpcode,
            bridge.hostInternalName,
            bridge.hostName,
            bridge.hostDescriptor,
            targetIsInterfaceMethod,
        )

        if (bridge.returnBridged) {
            visitMethodInsn(Opcodes.INVOKESTATIC, RESULT_INTERNAL_NAME, "box-impl", BOX_IMPL_DESCRIPTOR, false)
        }
        visitInsn(Type.getReturnType(bridge.descriptor).getOpcode(Opcodes.IRETURN))
    }

    /**
     * The REVERSE of [emitBody]: emitted under the ORIGINAL, always-erased `hostName`/`hostDescriptor` key
     * when that real method was abstract before this pass touched it (an interface member like
     * `Continuation.resumeWith(Object)`) -- see [apply]'s own KDoc for why a plain forward-only bridge
     * leaves such a member permanently unsatisfiable by a Scala subclass that only overrides the new typed
     * method. Boxes the raw, erased argument(s) the OPPOSITE way [emitBody] unboxes them, then calls back
     * into [bridge]'s own NEW typed method (`bridge.name`/`bridge.descriptor`) via `ALOAD 0` + a virtual
     * call on [ownerInternalName] -- `INVOKEINTERFACE` for an interface owner, `INVOKEVIRTUAL` for an
     * abstract class (the JVM rejects either opcode against the other owner kind with an
     * `IncompatibleClassChangeError`). Real dynamic dispatch, so it reaches whatever concrete override the
     * ACTUAL runtime receiver provides.
     */
    fun MethodVisitor.emitReverseBody(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        ownerInternalName: String,
        ownerIsInterface: Boolean,
    ) {
        visitVarInsn(Opcodes.ALOAD, 0)
        var slot = 1
        Type.getArgumentTypes(bridge.hostDescriptor).forEachIndexed { index, argType ->
            visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
            if (index in bridge.paramBridgedIndices) {
                visitMethodInsn(Opcodes.INVOKESTATIC, RESULT_INTERNAL_NAME, "box-impl", BOX_IMPL_DESCRIPTOR, false)
            }
            slot += argType.size
        }
        visitMethodInsn(
            if (ownerIsInterface) Opcodes.INVOKEINTERFACE else Opcodes.INVOKEVIRTUAL,
            ownerInternalName,
            bridge.name,
            bridge.descriptor,
            ownerIsInterface,
        )
        if (bridge.returnBridged) {
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, RESULT_INTERNAL_NAME, "unbox-impl", UNBOX_IMPL_DESCRIPTOR, false)
        }
        visitInsn(Type.getReturnType(bridge.hostDescriptor).getOpcode(Opcodes.IRETURN))
    }

    /** True when [name]+[descriptor] is declared `ACC_ABSTRACT` on [classBytes], read without visiting any
     *  code -- the same deliberate duplicate idiom this file's own [readStaticMembers] already uses. */
    private fun isAbstractMember(
        classBytes: ByteArray,
        name: String,
        descriptor: String,
    ): Boolean {
        var found = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    n: String,
                    d: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (n == name && d == descriptor && access and Opcodes.ACC_ABSTRACT != 0) found = true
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
        return found
    }

    /**
     * [RuntimeBackingKind.DIRECT_BOX_BRIDGE] only: augments [rootClassBytes] (kotlinc's real,
     * already-compiled root class) directly with one new INSTANCE method per
     * [RuntimeBackingSpec.directBoxBridges] entry -- for an ordinary Kotlin class member method, which is
     * called straight through TASTY onto its own real root class with no facade indirection at all. Each
     * entry is independently [verify]d against [rootClassBytes] itself before being emitted; a failing one
     * is SKIPPED with a reason, never emitted as bytecode that lies, and never aborts the others.
     *
     * Real, measured gap (`AbstractMethodError` on `kotlin.coroutines.Continuation.resumeWith`): when a
     * bridged member's ORIGINAL real method (`bridge.hostName`/`bridge.hostDescriptor`) is still ABSTRACT
     * on [rootClassBytes] -- an interface member a Scala subclass is meant to implement, not a concrete
     * method merely being given a nicer-typed sibling -- adding ONLY the new typed forwarder leaves that
     * original abstract member permanently unsatisfiable by a subclass that overrides just the new typed
     * one (the two are unrelated JVM methods; overriding one never satisfies the other). The ORIGINAL
     * method is additionally turned from abstract into a DEFAULT method whose body is the exact REVERSE
     * bridge ([emitReverseBody]), under its OWN unchanged `name+descriptor` key -- the same key every
     * already-compiled `invokeinterface` call site in the wild already resolves against, so every existing
     * real Kotlin implementor (which already concretely overrides the erased method directly) is
     * unaffected, while a NEW subclass overriding only the typed method now inherits a working
     * implementation of the erased one too.
     */
    fun apply(spec: RuntimeBackingSpec, rootClassBytes: ByteArray): BackingResult<Applied> {
        require(spec.kind == RuntimeBackingKind.DIRECT_BOX_BRIDGE) {
            "DirectBoxBridgeRuntimeBacking.apply called with kind=${spec.kind} -- not a DIRECT_BOX_BRIDGE spec"
        }
        val skipped = mutableListOf<String>()
        val ok = spec.directBoxBridges.filter { bridge ->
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

        val hostIsInterface = ClassReader(rootClassBytes).access and Opcodes.ACC_INTERFACE != 0
        val reverseTargets = ok.filter { bridge ->
            bridge.receiverSource == DefaultReceiverSource.ALOAD_THIS &&
                isAbstractMember(rootClassBytes, bridge.hostName, bridge.hostDescriptor)
        }
        val strippedRoot = ClassFileEditor.stripMethods(
            rootClassBytes,
            reverseTargets.map { "${it.hostName}${it.hostDescriptor}" }.toSet(),
        )

        val augmentedRoot = ClassFileEditor.augment(strippedRoot, addInterfaces = emptyList()) {
            ok.forEach { bridge ->
                method(bridge.name, bridge.descriptor) {
                    this.emitBody(bridge, hostIsInterface)
                }
            }
            reverseTargets.forEach { bridge ->
                method(bridge.hostName, bridge.hostDescriptor) {
                    this.emitReverseBody(bridge, spec.rootInternalName, hostIsInterface)
                }
            }
        }
        return BackingResult.Backed(Applied(augmentedRoot, skipped))
    }
}
