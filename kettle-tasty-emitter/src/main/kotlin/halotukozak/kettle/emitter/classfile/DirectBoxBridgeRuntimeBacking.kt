@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.BOX_IMPL_DESCRIPTOR
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.emitSeqToArray
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.reifiedVariant
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.rewriteReifiedBridgeHost
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason
import halotukozak.kettle.util.toDescriptor
import org.objectweb.asm.Label

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.DirectBoxBridge]: a
 * direct-position `kotlin.Result<T>` box/unbox bridge is the IDENTICAL bytecode shape whether it lands on
 * a Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s own
 * [RuntimeBackingSpec.FacadeForwarders.directBoxBridges]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingSpec.DirectBoxBridgeRoot], this file's own [apply]) -- only the TARGET class differs,
 * never the body shape. Same shared-body/direct-root-patch pattern as [OperatorAliasRuntimeBacking], plus an
 * `unbox-impl` INVOKEVIRTUAL before the real call on each bridged parameter and a `box-impl` INVOKESTATIC
 * after it when the return position is bridged.
 *
 * Real kotlinc never boxes a DIRECT, non-nullable `kotlin.Result<T>` position itself (a bare
 * `java.lang.Object` descriptor, no `box-impl`/`unbox-impl` call anywhere in its compiled body) -- this new
 * method's OWN descriptor is the TASTY-declared one (real `kotlin.Result[T]`), but it calls the real host
 * under [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor] (bare `Object` at every bridged position).
 *
 * DESCRIPTOR SAFETY RULE: NEVER trust a computed descriptor over the real class file --
 * always read the real host class bytes and verify the target method genuinely exists with the exact
 * expected descriptor before emitting a call to it; skip with a human-readable reason otherwise, never
 * crash, never emit a call to a method that doesn't exist.
 */
internal object DirectBoxBridgeRuntimeBacking {
    /** [apply]'s payload, for [RuntimeBackingSpec.DirectBoxBridgeRoot] (patches a real root class
     *  directly). `rootBytes` is the augmented root class. */

    private const val KETTLE_BODY_SUFFIX = "\$kettleBody"
    private val BOX_IMPL_DESCRIPTOR = Descriptor("(Ljava/lang/Object;)Lkotlin/Result;")
    private val UNBOX_IMPL_DESCRIPTOR = JvmNames.NO_ARG_OBJECT_DESCRIPTOR
    private val GET_COROUTINE_SUSPENDED_DESCRIPTOR = JvmNames.NO_ARG_OBJECT_DESCRIPTOR

    /**
     * Substitutes `Ljava/lang/Object;` at [paramIndices] -- 0-based positions in [descriptor]'s own
     * parameter list -- the same Object erasure kotlinc applies to a direct, non-nullable
     * `kotlin.Result<T>` position at an ORDINARY function's own bridge ([emitBody]'s own bare-`Object`
     * [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor]). Used by a suspend forwarder's own
     * host-descriptor computation (`RuntimeBackingSpec.facadeForwarders`'s `suspendForwarders` builder):
     * unlike the ordinary case, a suspend forwarder's real RETURN position never diverges (both facade and
     * host are already bare `Object` -- see [RuntimeBackingSpec.SuspendForward]'s own KDoc) -- only a
     * bridged PARAMETER position ever needs this substitution there. Returns [descriptor] unchanged when
     * [paramIndices] is empty.
     */
    fun substituteObjectAt(descriptor: Descriptor, paramIndices: Set<Int>): Descriptor {
        if (paramIndices.isEmpty()) return descriptor
        val methodType = Type.getMethodType(descriptor)
        val params = methodType.argumentTypes.mapIndexed { index, type ->
            if (index in paramIndices) JvmTypes.OBJECT_DESCRIPTOR else type.descriptor
        }
        return Descriptor("(${params.joinToString("")})${methodType.returnType.descriptor}")
    }

    /**
     * `INVOKEVIRTUAL <box>.unbox-impl` on the current top-of-stack box, where `<box>` is the class at [index] of
     * [bridge]'s own descriptor and the unboxed type is the host descriptor's type at that index (`Object` for
     * `kotlin.Result` and an unbounded generic value class, the bound's erasure for a bounded one).
     */
    private fun MethodVisitor.emitUnboxAt(bridge: RuntimeBackingSpec.DirectBoxBridge, index: Int) {
        val box = Type.getArgumentTypes(bridge.descriptor)[index].internalName
        val unboxed = Type.getArgumentTypes(bridge.hostDescriptor)[index]
        val unboxImpl = Descriptor("()${unboxed.descriptor}")
        if (index !in bridge.paramNullableIndices) {
            visitMethodInsn(Opcode.INVOKEVIRTUAL, box, JvmNames.UNBOX_IMPL, unboxImpl, false)
            return
        }
        // A nullable generic value class arrives as null and the host takes null itself, so only a box is unboxed.
        val isNull = Label()
        val done = Label()
        visitInsn(Opcode.DUP)
        visitJumpInsn(Opcode.IFNULL, isNull)
        visitMethodInsn(Opcode.INVOKEVIRTUAL, box, JvmNames.UNBOX_IMPL, unboxImpl, false)
        visitJumpInsn(Opcode.GOTO, done)
        visitLabel(isNull)
        visitInsn(Opcode.POP)
        visitInsn(Opcode.ACONST_NULL)
        visitLabel(done)
    }

    /**
     * `INVOKESTATIC <box>.box-impl` on the raw return of the real host, `<box>` being [bridge]'s own return class.
     * A nullable return leaves a null host result as null instead, since `box-impl` would wrap it.
     */
    private fun MethodVisitor.emitBoxReturn(bridge: RuntimeBackingSpec.DirectBoxBridge) {
        val box = Type.getReturnType(bridge.descriptor).internalName
        val raw = Type.getReturnType(bridge.hostDescriptor).descriptor
        val boxImpl = Descriptor("($raw)L$box;")
        if (!bridge.returnNullable) {
            visitMethodInsn(Opcode.INVOKESTATIC, box, JvmNames.BOX_IMPL, boxImpl, false)
            return
        }
        val isNull = Label()
        val done = Label()
        visitInsn(Opcode.DUP)
        visitJumpInsn(Opcode.IFNULL, isNull)
        visitMethodInsn(Opcode.INVOKESTATIC, box, JvmNames.BOX_IMPL, boxImpl, false)
        visitJumpInsn(Opcode.GOTO, done)
        visitLabel(isNull)
        visitInsn(Opcode.POP)
        visitInsn(Opcode.ACONST_NULL)
        visitLabel(done)
    }

    /** `INVOKEVIRTUAL kotlin/Result.unbox-impl` on the current top-of-stack value -- the unboxing step
     *  [emitBody] performs, also used by a suspend forwarder's parameter-loading loop ([ModuleFacadeRuntimeBacking]). */
    fun MethodVisitor.emitUnboxImpl() {
        visitMethodInsn(Opcode.INVOKEVIRTUAL, JvmTypes.KOTLIN_RESULT, JvmNames.UNBOX_IMPL, UNBOX_IMPL_DESCRIPTOR, false)
    }

    /** `INVOKESTATIC kotlin/Result.box-impl` on the current top-of-stack raw value. */
    fun MethodVisitor.emitBoxImpl() {
        visitMethodInsn(Opcode.INVOKESTATIC, JvmTypes.KOTLIN_RESULT, JvmNames.BOX_IMPL, BOX_IMPL_DESCRIPTOR, false)
    }

    /**
     * Emits a suspend forwarder's own synchronous fast-path return sequence -- the exact shape kotlinc's
     * own compiled `invokeSuspend` already uses for a suspend function whose declared return is a direct,
     * non-nullable `kotlin.Result<T>` (measured directly against `SpikeKt$resultOk$1.invokeSuspend`): `DUP` the raw
     * returned value, compare it against `COROUTINE_SUSPENDED` -- `ARETURN` unchanged when it genuinely IS
     * that sentinel (the function suspended), else `box-impl` it into a real `kotlin.Result` first.
     * [ModuleFacadeRuntimeBacking]'s suspendForwarders loop calls this instead of its plain `emitReturn`
     * exactly when [RuntimeBackingSpec.Forwarder.directBridgeReturn] is set.
     */
    fun MethodVisitor.emitSuspendCheckedBoxReturn() {
        visitInsn(Opcode.DUP)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            JvmTypes.COROUTINE_INTRINSICS,
            NES("getCOROUTINE_SUSPENDED"),
            GET_COROUTINE_SUSPENDED_DESCRIPTOR,
            false,
        )
        val notSuspended = Label()
        visitJumpInsn(Opcode.IF_ACMPNE, notSuspended)
        visitInsn(Opcode.ARETURN)
        visitLabel(notSuspended)
        visitMethodInsn(Opcode.INVOKESTATIC, JvmTypes.KOTLIN_RESULT, JvmNames.BOX_IMPL, BOX_IMPL_DESCRIPTOR, false)
        visitInsn(Opcode.ARETURN)
    }

    /**
     * Resolves [bridge] against the real host class: the bridge itself when its exact `hostName`/`hostDescriptor`
     * exists with the expected staticness, else -- for a bridge over a generic value class -- the one method named
     * `hostName` or `hostName-<hash>` whose bridged positions are any reference type (the erased underlying, which
     * is `Object` for an unbounded type parameter and the bound for a bounded one) and whose other positions equal
     * the bridge's. The result carries the real name and descriptor, so a derived jar resolves the same way.
     */
    fun resolve(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        hostClassBytes: ByteArray?,
        inheritedHosts: List<ByteArray> = [],
    ): BackingResult<RuntimeBackingSpec.DirectBoxBridge> {
        if (bridge.hostMangled) return resolveMangledHost(bridge, hostClassBytes, inheritedHosts)
        val exact = verify(bridge, hostClassBytes, inheritedHosts)
        val shadowed = exact == null && isShadowedByPlainOverload(bridge)
        val mangledByReturn = isMangledByResultReturn(bridge, exact != null)
        if (hostClassBytes == null || !needsScan(bridge, mangledByReturn, exact != null, shadowed)) {
            return exact?.let { BackingResult.Skipped(it) } ?: BackingResult.Backed(bridge)
        }
        val candidates = scanCandidates(bridge, hostClassBytes, inheritedHosts)
        val preferred =
            candidates.filter { it.first.contains('-') }.takeIf {
                (mangledByReturn || bridge.paramBridgedIndices.isNotEmpty()) && it.isNotEmpty()
            }
                ?: candidates
        return when (preferred.size) {
            1 -> BackingResult.Backed(
                bridge
                    .copy(
                        hostName = NES(preferred.single().first),
                        hostDescriptor = preferred.single().second.toDescriptor(),
                    ),
            )

            0 -> BackingResult.Skipped(
                exact
                    ?: (
                        "kettle: ${bridge.hostInternalName}.${bridge.hostName} has no name-mangled real member " +
                            "for its bridged parameter; skipped"
                    ),
            )

            else -> BackingResult.Skipped(
                "kettle: ${bridge.hostInternalName}.${bridge.hostName} matches several real members " +
                    "(${preferred.joinToString { it.first }}); skipped",
            )
        }
    }

    /**
     * The host of a member over a value class derived as `AnyVal`, which kotlinc names `<hostName>-<hash>`: the only
     * non-static method of that prefix with the bridge's own descriptor. Several of them are overloads over different
     * value classes that this cannot tell apart, so the member is skipped.
     */
    private fun resolveMangledHost(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        hostClassBytes: ByteArray?,
        inheritedHosts: List<ByteArray>,
    ): BackingResult<RuntimeBackingSpec.DirectBoxBridge> {
        val location = "${bridge.hostInternalName}.${bridge.hostName}"
        if (hostClassBytes == null) {
            return BackingResult.Skipped("kettle: $location has no compiled class file; skipped")
        }
        val candidates = scanCandidates(bridge, hostClassBytes, inheritedHosts).filter { it.first.contains('-') }
        return when (candidates.size) {
            1 -> BackingResult.Backed(
                bridge.copy(
                    hostName = NES(candidates.single().first),
                    hostDescriptor = candidates.single().second.toDescriptor(),
                ),
            )

            0 -> BackingResult.Skipped(
                "kettle: $location has no name-mangled real member for its value class parameter; skipped",
            )

            else -> BackingResult.Skipped(
                "kettle: $location matches several name-mangled real members " +
                    "(${candidates.joinToString { it.first }}) that differ only by value class; skipped",
            )
        }
    }

    /** True when the exact name of [bridge] may not be its real host, so the class is searched for it. */
    private fun needsScan(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        mangledByReturn: Boolean,
        missingPlainName: Boolean,
        shadowed: Boolean,
    ): Boolean = mangledByReturn || (bridgesGenericValueClass(bridge) && (missingPlainName || shadowed)) ||
        (missingPlainName && isMangledAccessorNameBridge(bridge))

    /**
     * An instance getter or setter whose plain name is absent: kotlinc compiles the accessors of a value-class-typed
     * property as `getX-<hash>` and `setX-<hash>`, the only members the scan can then land on.
     */
    private fun isMangledAccessorNameBridge(bridge: RuntimeBackingSpec.DirectBoxBridge): Boolean {
        val parameters = Type.getArgumentTypes(bridge.hostDescriptor).size
        val isSetter = parameters == 1 && "${bridge.hostDescriptor}".endsWith(")V") &&
            "${bridge.hostName}".startsWith("set")
        return !bridge.returnBridged && bridge.paramBridgedIndices.isEmpty() &&
            bridge.receiverSource == DefaultReceiverSource.ALOAD_THIS &&
            (parameters == 0 || isSetter) && '-' !in "${bridge.hostName}"
    }

    /**
     * A member returning `kotlin.Result` is compiled as `<name>-<hash>`; a plain `<name>` beside it is kotlinc's
     * generic bridge, which already returns the box. A static host is a top-level function, which keeps the plain
     * name, unless that name does not exist (`@JvmStatic`).
     */
    private fun isMangledByResultReturn(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        missingPlainName: Boolean,
    ): Boolean = bridge.returnBridged && '-' !in "${bridge.hostName}" &&
        (missingPlainName || bridge.receiverSource != DefaultReceiverSource.NONE) &&
        Type.getReturnType(bridge.descriptor).internalName == JvmTypes.KOTLIN_RESULT

    /**
     * A bridged parameter always name-mangles the real host, so a plain name that exists with the same descriptor
     * is another overload (`f(Long)` beside `f(Duration)`), never this bridge's host.
     */
    private fun isShadowedByPlainOverload(bridge: RuntimeBackingSpec.DirectBoxBridge): Boolean =
        bridge.paramBridgedIndices.isNotEmpty() && '-' !in "${bridge.hostName}"

    private fun scanCandidates(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        hostClassBytes: ByteArray,
        inheritedHosts: List<ByteArray>,
    ): List<Pair<String, String>> {
        val expectStatic = bridge.receiverSource == DefaultReceiverSource.NONE
        val wanted = Type.getMethodType(bridge.hostDescriptor)
        return hostMethods(hostClassBytes, inheritedHosts).entries.mapNotNull { [key, isStatic] ->
            val text = key.toString()
            val name = text.substringBefore('(')
            val descriptor = text.substring(name.length).toDescriptor()
            ifOrNull(
                isStatic == expectStatic &&
                    (name == "${bridge.hostName}" || name.startsWith("${bridge.hostName}-")) &&
                    erasedShapeMatches(wanted, Type.getMethodType(descriptor), bridge),
            ) { name to descriptor.toString() }
        }
    }

    private fun bridgesGenericValueClass(bridge: RuntimeBackingSpec.DirectBoxBridge): Boolean {
        val params = Type.getArgumentTypes(bridge.descriptor)
        val owners = bridge.paramBridgedIndices.map { params[it].internalName } +
            listOfNotNull(ifOrNull(bridge.returnBridged) { Type.getReturnType(bridge.descriptor).internalName })
        return owners.any { it != JvmTypes.KOTLIN_RESULT }
    }

    private fun erasedShapeMatches(
        wanted: Type,
        actual: Type,
        bridge: RuntimeBackingSpec.DirectBoxBridge,
    ): Boolean {
        val wantedParams = wanted.argumentTypes
        val actualParams = actual.argumentTypes
        if (wantedParams.size != actualParams.size) return false
        val paramsMatch = wantedParams.indices.all { index ->
            if (index in bridge.paramBridgedIndices) {
                wantedParams[index].erasesTo(actualParams[index])
            } else {
                wantedParams[index].erasesTo(actualParams[index])
            }
        }
        val returnMatches = if (bridge.returnBridged) {
            wanted.returnType.erasesTo(actual.returnType)
        } else {
            wanted.returnType.erasesTo(actual.returnType)
        }
        return paramsMatch && returnMatches
    }

    /** Equal, or an `Object` position that the real host erased to a bound (a bounded type parameter). */
    private fun Type.erasesTo(actual: Type): Boolean =
        this == actual || (descriptor == JvmTypes.OBJECT_DESCRIPTOR && actual.isReference())

    private fun Type.isReference(): Boolean = sort == Type.Sort.OBJECT || sort == Type.Sort.ARRAY

    /**
     * Verifies [bridge]'s real host method genuinely exists on [hostClassBytes] under
     * [RuntimeBackingSpec.DirectBoxBridge.hostName]/[RuntimeBackingSpec.DirectBoxBridge.hostDescriptor]
     * with the expected staticness (the DESCRIPTOR SAFETY RULE -- see the object KDoc). Returns a
     * human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        hostClassBytes: ByteArray?,
        inheritedHosts: List<ByteArray> = [],
    ): String? = reason {
        assume(hostClassBytes != null) {
            "kettle: ${bridge.name} Result direct-position bridge for '${bridge.hostName}' targets " +
                "${bridge.hostInternalName}, which has no compiled class file; skipped"
        }
        val expectStatic = bridge.receiverSource == DefaultReceiverSource.NONE
        val key = NES("${bridge.hostName}${bridge.hostDescriptor}")
        val actualStatic = hostMethods(hostClassBytes, inheritedHosts)[key]

        assume(actualStatic != null) {
            "kettle: expected ${bridge.hostInternalName}.$key, but that host declares no such member " +
                "(the real, bare-Object-descriptor method genuinely does not exist); skipped"
        }
        assume(actualStatic == expectStatic) {
            "kettle: expected ${bridge.hostInternalName}.$key to be " +
                "${if (expectStatic) "static" else "an instance method"}, but it is " +
                "${if (actualStatic) "static" else "an instance method"}; skipped"
        }
    }

    /** True when [bridge]'s own real target ([RuntimeBackingSpec.DirectBoxBridge.hostName]/
     *  [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor] on [hostClassBytes]) is declared `ACC_PUBLIC` --
     *  read fresh, no code visited. See [InlineBodyTransplantRuntimeBacking]'s own KDoc for why this
     *  matters: a real, measured `IllegalAccessError` (`kotlin.Result.Companion.success`/`.failure`, both
     *  `public inline fun` whose compiled JVM method is `private`) happens exactly when a bridge's target is
     *  NOT public and [emitBody] is used anyway. */
    fun isPublicTarget(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        hostClassBytes: ByteArray,
        inheritedHosts: List<ByteArray> = [],
    ): Boolean {
        val key = "${bridge.hostName}${bridge.hostDescriptor}"
        var found = false
        for (bytes in listOf(hostClassBytes) + inheritedHosts) {
            ClassReader(bytes).visit(
                onMethod = { access, name, descriptor ->
                    if ("$name$descriptor" == key && access.isPublic) {
                        found = true
                        abort()
                    }
                },
            )
            if (found) return true
        }
        return false
    }

    /**
     * The host's declared methods plus the static methods it inherits from [inheritedHosts], its superclass chain:
     * kotlinc compiles a multifile facade as an empty class extending its parts, each holding the real statics, and
     * `invokestatic` resolves them through the facade. A member the host declares itself wins.
     */
    private fun hostMethods(hostClassBytes: ByteArray, inheritedHosts: List<ByteArray>): Map<NonEmptyString, Boolean> {
        val methods = ClassMemberTable.read(hostClassBytes).methods.toMutableMap()
        for (parent in inheritedHosts) {
            for ((key, isStatic) in ClassMemberTable.read(parent).methods) {
                if (isStatic && !key.startsWith("<")) methods.putIfAbsent(key, true)
            }
        }
        return methods
    }

    /**
     * Emits [bridge]'s body from an already-[InlineBodyTransplantRuntimeBacking]-captured instruction list
     * (the real target was NOT public -- [isPublicTarget] false -- so [emitBody]'s own
     * `GETSTATIC`/`INVOKEVIRTUAL` call is replaced by replaying the target's own real, compiled
     * instructions directly) plus the SAME trailing `box-impl`/return steps [emitBody] itself uses when
     * [RuntimeBackingSpec.DirectBoxBridge.returnBridged].
     */
    fun MethodVisitor.emitTransplantedBody(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        ops: List<MethodVisitor.() -> Unit>,
    ) {
        for (op in ops) {
            op()
        }
        emitReturnBoxed(bridge)
    }

    /** Boxes the host result on the stack where [bridge] needs it, then returns it. */
    private fun MethodVisitor.emitReturnBoxed(bridge: RuntimeBackingSpec.DirectBoxBridge) {
        val boxedReturn = bridge.boxedReturn
        if (bridge.returnBridged) {
            emitBoxReturn(bridge)
        } else if (boxedReturn != null) {
            with(SuspendRuntimeBacking) { emitBoxedValueClassReturn(boxedReturn) }
        }
        visitInsn(Type.getReturnType(bridge.descriptor).getOpcode(Opcode.IRETURN))
    }

    /**
     * Loads every parameter of [bridge]'s own descriptor from its local slots: the trailing repeated `Seq` is
     * copied into the host array, and each bridged position is unboxed.
     */
    private fun MethodVisitor.emitLoadParams(bridge: RuntimeBackingSpec.DirectBoxBridge) {
        val varargElement = bridge.varargElementInternalName
        val argTypes = Type.getArgumentTypes(bridge.descriptor)
        val hostArgs = Type.getArgumentTypes(bridge.hostDescriptor)
        var slot = 1
        for ([index, argType] in argTypes.withIndex()) {
            if (varargElement != null && index == argTypes.lastIndex) {
                emitSeqToArray(slot, varargElement)
            } else {
                visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            }
            if (index in bridge.paramBridgedIndices) {
                emitUnboxAt(bridge, index)
            } else {
                emitCastToHostType(argType, hostArgs[index])
            }
            slot += argType.size
        }
    }

    /**
     * Emits [bridge]'s whole method body into [this@emitBody]: obtain the real receiver (per
     * [RuntimeBackingSpec.DirectBoxBridge.receiverSource]), load every parameter from local slots --
     * `INVOKEVIRTUAL kotlin/Result.unbox-impl` on each one whose index is in
     * [RuntimeBackingSpec.DirectBoxBridge.paramBridgedIndices] first -- call the real host method under
     * [RuntimeBackingSpec.DirectBoxBridge.hostDescriptor] (bare `Object` at every bridged position),
     * `INVOKESTATIC kotlin/Result.box-impl` on the raw result when
     * [RuntimeBackingSpec.DirectBoxBridge.returnBridged], and return -- `descriptor`'s own return type
     * (never `hostDescriptor`'s, which is bare `Object` exactly where `descriptor`'s is `Lkotlin/Result;`).
     */
    fun MethodVisitor.emitBody(bridge: RuntimeBackingSpec.DirectBoxBridge, hostIsInterface: Boolean = false) {
        when (bridge.receiverSource) {
            DefaultReceiverSource.NONE -> {}

            DefaultReceiverSource.ALOAD_THIS -> visitVarInsn(Opcode.ALOAD, 0)

            DefaultReceiverSource.GETSTATIC_INSTANCE -> {
                visitFieldInsn(
                    Opcode.GETSTATIC,
                    bridge.hostInternalName,
                    NES("INSTANCE"),
                    bridge.hostInternalName.asDescriptor(),
                )
            }

            DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> {
                visitCompanionFieldGetStatic(
                    bridge.name,
                    bridge.companionOuterInternalName,
                    bridge.companionFieldName,
                    bridge.hostInternalName.asDescriptor(),
                )
            }

            // A DirectBoxBridge never actually carries LOAD_LEADING_PARAM in practice -- the real
            // receiver and any context parameters are ordinary LEADING entries of this bridge's own
            // descriptor (RuntimeBackingSpec.buildDirectBoxBridge builds the full context+receiver+params+
            // trailing list), loaded by the parameter loop below exactly like any other position, never a
            // separate receiver clause here. This branch exists only so the shared DefaultReceiverSource
            // `when` stays exhaustive.
            DefaultReceiverSource.LOAD_LEADING_PARAM -> error(
                "${bridge.name}: DirectBoxBridge never carries LOAD_LEADING_PARAM",
            )
        }

        emitLoadParams(bridge)

        // ALOAD_THIS means the real target lives on THIS SAME class -- for RuntimeBackingSpec
        // .DirectBoxBridgeRoot's own root-direct patch, that class can itself be an INTERFACE (e.g.
        // kotlin.coroutines.Continuation), where the target is one of the interface's own (possibly
        // still abstract) methods. invokevirtual may never reference a method declared on an
        // interface -- only invokeinterface may; GETSTATIC_*-sourced receivers (a companion/module
        // facade) are always a real, concrete, non-interface class, so they keep invokevirtual.
        val targetIsInterfaceMethod = bridge.receiverSource == DefaultReceiverSource.ALOAD_THIS && hostIsInterface
        val invokeOpcode = when {
            bridge.receiverSource == DefaultReceiverSource.NONE -> Opcode.INVOKESTATIC
            targetIsInterfaceMethod -> Opcode.INVOKEINTERFACE
            else -> Opcode.INVOKEVIRTUAL
        }
        visitMethodInsn(
            invokeOpcode,
            bridge.hostInternalName,
            bridge.hostName,
            bridge.hostDescriptor,
            targetIsInterfaceMethod,
        )

        emitReturnBoxed(bridge)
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
        ownerInternalName: JvmInternalName,
        ownerIsInterface: Boolean,
    ) {
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for ([index, argType] in Type.getArgumentTypes(bridge.hostDescriptor).withIndex()) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            if (index in bridge.paramBridgedIndices) {
                val box = Type.getArgumentTypes(bridge.descriptor)[index].internalName
                val raw = argType.descriptor
                visitMethodInsn(Opcode.INVOKESTATIC, box, JvmNames.BOX_IMPL, Descriptor("($raw)L$box;"), false)
            }
            slot += argType.size
        }
        visitMethodInsn(
            if (ownerIsInterface) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
            ownerInternalName,
            bridge.name,
            bridge.descriptor,
            ownerIsInterface,
        )
        if (bridge.returnBridged) {
            emitUnboxReturn(bridge)
        } else {
            emitCastToHostType(Type.getReturnType(bridge.descriptor), Type.getReturnType(bridge.hostDescriptor))
        }
        visitInsn(Type.getReturnType(bridge.hostDescriptor).getOpcode(Opcode.IRETURN))
    }

    /** A nullable `AnyVal` class is `Object` on the Scala side and the box class on the real host. */
    private fun MethodVisitor.emitCastToHostType(scalaType: Type, hostType: Type) {
        if (scalaType.descriptor == JvmTypes.OBJECT_DESCRIPTOR && hostType.descriptor.isReferenceDescriptor &&
            hostType.descriptor != JvmTypes.OBJECT_DESCRIPTOR
        ) {
            visitTypeInsn(Opcode.CHECKCAST, hostType)
        }
    }

    /** Unboxes the typed method's result on the stack; a nullable return leaves null as null. */
    private fun MethodVisitor.emitUnboxReturn(bridge: RuntimeBackingSpec.DirectBoxBridge) {
        val box = Type.getReturnType(bridge.descriptor).internalName
        val raw = Type.getReturnType(bridge.hostDescriptor).descriptor
        val done = Label()
        if (bridge.returnNullable) {
            val present = Label()
            visitInsn(Opcode.DUP)
            visitJumpInsn(Opcode.IFNONNULL, present)
            visitInsn(Opcode.POP)
            visitInsn(Opcode.ACONST_NULL)
            visitJumpInsn(Opcode.GOTO, done)
            visitLabel(present)
        }
        visitMethodInsn(Opcode.INVOKEVIRTUAL, box, JvmNames.UNBOX_IMPL, Descriptor("()$raw"), false)
        visitLabel(done)
    }

    private fun MethodVisitor.emitReceiverClass() {
        visitVarInsn(Opcode.ALOAD, 0)
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmTypes.OBJECT,
            NES("getClass"),
            JvmNames.NO_ARG_CLASS_DESCRIPTOR,
            false,
        )
    }

    /** Jumps to [target] when the receiver's class is [root] itself, which skips the reflective lookups. */
    private fun MethodVisitor.emitJumpIfExactly(root: JvmInternalName, target: Label) {
        emitReceiverClass()
        visitLdcInsn(Type.getObjectType(root))
        visitJumpInsn(Opcode.IF_ACMPEQ, target)
    }

    /**
     * The typed method of a member whose Kotlin body is not reached through the host method, which calls back into
     * the typed one: it is either abstract with the body on `<Interface>$DefaultImpls`, or relocated to a private
     * method. A receiver whose class overrides the host method (a Kotlin subclass or implementor) is still called
     * through it; otherwise [callBody] runs the Kotlin body on the loaded receiver and arguments, so the two
     * directions never loop.
     */
    private fun MethodVisitor.emitTypedOverBody(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        root: JvmInternalName,
        hostIsInterface: Boolean,
        checks: OverrideChecks,
        callBody: MethodVisitor.() -> Unit,
    ) {
        val hostOverridden = Label()
        val body = Label()
        if (!hostIsInterface) emitJumpIfExactly(root, body)
        with(checks) { emitJumpIfOverridden(bridge.hostName, bridge.hostDescriptor, hostOverridden) }

        visitLabel(body)
        visitVarInsn(Opcode.ALOAD, 0)
        emitLoadParams(bridge)
        callBody()
        emitReturnBoxed(bridge)

        visitLabel(hostOverridden)
        emitBody(bridge, hostIsInterface)
    }

    /**
     * The new host method of a member with a relocated Kotlin [body]. It calls the typed method only when a virtual
     * call resolves to this very method and a subclass overrides the typed one (a Scala override). Otherwise it runs
     * the Kotlin body, which also covers a `super` call from an override of the host method.
     */
    private fun MethodVisitor.emitDispatchingHost(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        root: JvmInternalName,
        hostIsInterface: Boolean,
        body: NonEmptyString,
        checks: OverrideChecks,
    ) {
        val original = Label()
        if (!hostIsInterface) emitJumpIfExactly(root, original)
        val typedOverridden = Label()
        with(checks) {
            emitJumpIfOverridden(bridge.hostName, bridge.hostDescriptor, original)
            emitJumpIfOverridden(bridge.name, bridge.descriptor, typedOverridden)
        }
        visitJumpInsn(Opcode.GOTO, original)

        visitLabel(typedOverridden)
        emitReverseBody(bridge, root, hostIsInterface)

        visitLabel(original)
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for (argType in Type.getArgumentTypes(bridge.hostDescriptor)) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
        }
        visitMethodInsn(Opcode.INVOKESPECIAL, root, body, bridge.hostDescriptor, hostIsInterface)
        visitInsn(Type.getReturnType(bridge.hostDescriptor).getOpcode(Opcode.IRETURN))
    }

    private fun defaultImplsDescriptor(root: JvmInternalName, bridge: RuntimeBackingSpec.DirectBoxBridge): Descriptor =
        Descriptor("(L$root;" + bridge.hostDescriptor.toString().removePrefix("("))

    /** True when [defaultImplsBytes] declares the `<Interface>$DefaultImpls` static holding [bridge]'s host body. */
    private fun hasDefaultImplsBody(
        root: JvmInternalName,
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        defaultImplsBytes: ByteArray?,
    ): Boolean {
        var found = false
        defaultImplsBytes?.let {
            ClassReader(it).visit(
                onMethod = { access, name, descriptor ->
                    if (access.isStatic && name == bridge.hostName &&
                        descriptor == defaultImplsDescriptor(root, bridge)
                    ) {
                        found = true
                        abort()
                    }
                },
            )
        }
        return found
    }

    /** True when [name]+[descriptor] is declared `ACC_ABSTRACT` on [classBytes], built via the shared
     *  `readDeclaredMembers` walker. */
    private fun isAbstractMember(
        classBytes: ByteArray,
        name: NonEmptyString,
        descriptor: Descriptor,
    ): Boolean {
        var found = false
        ClassReader(classBytes).visit(
            onMethod = { access, n, d ->
                if (name == n && descriptor == d && access.isAbstract) {
                    found = true
                    abort()
                }
            },
        )

        return found
    }

    /**
     * True when [bridge]'s concrete host method on [rootClassBytes] can have its body relocated and be replaced by
     * [emitDispatchingHost]: the shape is one [emitReverseBody] can rebuild, the class can be subclassed, the host is
     * a public, non-final instance method and the typed method is not declared yet.
     */
    private fun isOverridableMember(rootClassBytes: ByteArray, bridge: RuntimeBackingSpec.DirectBoxBridge): Boolean {
        if (!hasReversibleShape(bridge)) return false
        val reader = ClassReader(rootClassBytes)
        if (reader.access.isFinal) return false
        var hostIsOpen = false
        var typedDeclared = false
        reader.visit(
            onMethod = { access, name, descriptor ->
                if (name == bridge.hostName && descriptor == bridge.hostDescriptor) {
                    hostIsOpen = access.isOverridableInstance()
                }
                if (name == bridge.name && descriptor == bridge.descriptor) typedDeclared = true
            },
        )
        return hostIsOpen && !typedDeclared
    }

    private fun AccessFlag.isOverridableInstance(): Boolean = isPublic && !isStatic && !isFinal && !isAbstract

    /** An instance bridge over a value class, with neither `vararg` nor `suspend`, to a distinct method. */
    private fun hasReversibleShape(bridge: RuntimeBackingSpec.DirectBoxBridge): Boolean {
        val overValueClass = bridge.returnBridged || bridge.paramBridgedIndices.isNotEmpty() || bridge.hostMangled
        val onReceiver = bridge.receiverSource == DefaultReceiverSource.ALOAD_THIS
        val plain = bridge.varargElementInternalName == null && bridge.boxedReturn == null
        if (!overValueClass || !onReceiver || !plain) return false
        val hostParams = Type.getArgumentTypes(bridge.hostDescriptor)
        val suspends = hostParams.lastOrNull()?.descriptor == JvmTypes.CONTINUATION_DESCRIPTOR
        val sameMethod = bridge.name == bridge.hostName && Type.getArgumentTypes(bridge.descriptor) == hostParams
        return !suspends && !sameMethod
    }

    /**
     * The typed method of [bridge]: over the `DefaultImpls` body, over the relocated Kotlin [body], or a plain call
     * of the host method.
     */
    private fun MethodVisitor.emitTypedMethod(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        root: JvmInternalName,
        hostIsInterface: Boolean,
        checks: OverrideChecks,
        viaDefaultImpls: Boolean,
        body: NonEmptyString?,
    ) {
        when {
            viaDefaultImpls -> emitTypedOverBody(bridge, root, hostIsInterface, checks) {
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    root.child("DefaultImpls"),
                    bridge.hostName,
                    defaultImplsDescriptor(root, bridge),
                    false,
                )
            }

            body != null -> emitTypedOverBody(bridge, root, hostIsInterface, checks) {
                visitMethodInsn(Opcode.INVOKESPECIAL, root, body, bridge.hostDescriptor, hostIsInterface)
            }

            else -> emitBody(bridge, hostIsInterface)
        }
    }

    private fun List<RuntimeBackingSpec.DirectBoxBridge>.resolveAll(
        rootBytes: ByteArray,
        skipped: MutableList<String>,
    ): List<RuntimeBackingSpec.DirectBoxBridge> = mapNotNull { bridge ->
        when (val resolved = resolve(bridge, rootBytes)) {
            is BackingResult.Backed -> resolved.value

            is BackingResult.Skipped -> {
                skipped += resolved.reason
                null
            }
        }
    }

    private class ReplayedReified(
        val rootBytes: ByteArray,
        val bridges: List<RuntimeBackingSpec.DirectBoxBridge>,
        val extraClasses: Map<JvmInternalName, ByteArray>,
    )

    /**
     * Adds to [rootBytes] a copy of each reified bridge's host body that takes the evidence parameters, and returns
     * those bridges retargeted at the copies. A body that cannot be rewritten is recorded in [skipped].
     */
    private fun replayReifiedBridges(
        declared: List<RuntimeBackingSpec.DirectBoxBridge>,
        rootBytes: ByteArray,
        root: JvmInternalName,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        skipped: MutableList<String>,
    ): ReplayedReified {
        val extraClasses = mutableMapOf<JvmInternalName, ByteArray>()
        val variants = declared
            .filter { it.reifiedClassParams.isNotEmpty() }
            .mapNotNull { bridge ->
                when (val variant = rewriteReifiedBridgeHost(bridge, rootBytes, hostClassBytes, externalClassBytes)) {
                    is ReifiedClassVariantRewriter.Result.Skip -> {
                        skipped += variant.reason
                        null
                    }

                    is ReifiedClassVariantRewriter.Result.Ok -> {
                        val mismatch =
                            ModuleFacadeRuntimeBacking.kTypeMismatch(variant, bridge.reifiedKTypeParams, bridge.name)
                        mismatch?.let { skipped += it }
                        ifOrNull(mismatch == null) {
                            extraClasses.putAll(variant.extraClasses)
                            bridge to variant.ops
                        }
                    }
                }
            }
        val retargeted = mutableListOf<RuntimeBackingSpec.DirectBoxBridge>()
        val augmented = if (variants.isEmpty()) {
            rootBytes
        } else {
            ClassFileEditor.augment(rootBytes) {
                for ([bridge, ops] in variants) retargeted += reifiedVariant(bridge, root, ops)
            }
        }
        return ReplayedReified(augmented, retargeted, extraClasses)
    }

    /**
     * [RuntimeBackingSpec.DirectBoxBridgeRoot] only: augments [rootClassBytes] (kotlinc's real,
     * already-compiled root class) directly with one new INSTANCE method per
     * [RuntimeBackingSpec.DirectBoxBridgeRoot.directBoxBridges] entry -- for an ordinary Kotlin class member method, which is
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
     *
     * A CONCRETE overridable member ([isOverridableMember]) gets the same effect with its Kotlin body moved to a
     * private method under [KETTLE_BODY_SUFFIX], so a Scala override of the typed method is reached by Kotlin
     * callers of the host method, see [emitDispatchingHost].
     */
    fun apply(
        spec: RuntimeBackingSpec.DirectBoxBridgeRoot,
        declaredRootBytes: ByteArray,
        defaultImplsBytes: ByteArray? = null,
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): BackingResult<RootBytesWithSkips> {
        val skipped = mutableListOf<String>()
        val extraClasses = mutableMapOf<JvmInternalName, ByteArray>()
        val declared = spec.directBoxBridges.resolveAll(declaredRootBytes, skipped)
        val replayed = replayReifiedBridges(
            declared,
            declaredRootBytes,
            spec.rootInternalName,
            hostClassBytes,
            externalClassBytes,
            skipped,
        )
        val rootClassBytes = replayed.rootBytes
        extraClasses += replayed.extraClasses
        val ok = declared.filter { it.reifiedClassParams.isEmpty() } + replayed.bridges
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable Result direct-position bridges; skipped",
            )
        }

        val hostIsInterface = ClassReader(rootClassBytes).access.isInterface
        val reverseTargets = ok.filter { bridge ->
            bridge.receiverSource == DefaultReceiverSource.ALOAD_THIS &&
                isAbstractMember(rootClassBytes, bridge.hostName, bridge.hostDescriptor)
        }
        val viaDefaultImpls = reverseTargets.filter {
            hasDefaultImplsBody(spec.rootInternalName, it, defaultImplsBytes)
        }
        val overridable = ok.filter { isOverridableMember(rootClassBytes, it) }
        // Several typed methods can share one host; the first of them is the one the host dispatches to.
        val dispatchers = overridable.distinctBy { "${it.hostName}${it.hostDescriptor}" }
        val relocated = dispatchers.associate {
            "${it.hostName}${it.hostDescriptor}" to NES("${it.hostName}$KETTLE_BODY_SUFFIX")
        }
        val strippedRoot = ClassFileEditor.stripMethods(
            ClassFileEditor.relocateMethods(rootClassBytes, relocated),
            reverseTargets.map { "${it.hostName}${it.hostDescriptor}" }.toSet(),
        )

        val checks = OverrideChecks(spec.rootInternalName)
        val augmentedRoot = ClassFileEditor.augment(strippedRoot, addInterfaces = []) {
            for (bridge in ok) {
                method(bridge.name, bridge.descriptor) {
                    emitTypedMethod(
                        bridge,
                        spec.rootInternalName,
                        hostIsInterface,
                        checks,
                        viaDefaultImpls = bridge in viaDefaultImpls,
                        body = relocated["${bridge.hostName}${bridge.hostDescriptor}"].takeIf { bridge in overridable },
                    )
                }
            }
            for (bridge in reverseTargets) {
                method(bridge.hostName, bridge.hostDescriptor) {
                    emitReverseBody(bridge, spec.rootInternalName, hostIsInterface)
                }
            }
            for (bridge in dispatchers) {
                val body = NES("${bridge.hostName}$KETTLE_BODY_SUFFIX")
                method(bridge.hostName, bridge.hostDescriptor) {
                    emitDispatchingHost(
                        bridge,
                        spec.rootInternalName,
                        hostIsInterface,
                        body,
                        checks,
                    )
                }
            }
        }
        val companions = if (checks.isEmpty()) {
            extraClasses
        } else {
            extraClasses + (checks.holderInternalName to checks.holderClassBytes())
        }
        return BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped, companions))
    }
}

internal fun <T> Iterable<T>.filterVerified(skipped: MutableList<String>, verify: (T) -> String?): List<T> =
    filter { item ->
        val reason = verify(item)
        if (reason != null) {
            skipped += reason
        }
        reason == null
    }
