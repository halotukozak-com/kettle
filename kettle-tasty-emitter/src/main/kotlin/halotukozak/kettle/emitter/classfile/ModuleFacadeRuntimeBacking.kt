@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.NewArrayType
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitSuspendCheckedBoxReturn
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitTransplantedBody
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitUnboxImpl
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Ok
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Skip
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.castNothingArg
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgs
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgsBridgingNothing
import halotukozak.kettle.emitter.classfile.SuspendRuntimeBacking.emitBoxedValueClassReturn
import halotukozak.kettle.emitter.coroutines.CoroutineTransformerSource
import halotukozak.kettle.emitter.coroutines.HostScan
import halotukozak.kettle.emitter.coroutines.ReifiedSuspendStateMachine
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter
import halotukozak.kettle.emitter.reified.ReifiedDelegationRewriter
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.removeSuffix
import halotukozak.kettle.util.removeSurrounding
import org.objectweb.asm.Label

/**
 * Generates real, executable JVM bytecode for a `$package` facade or a plain Kotlin `object`'s module
 * class: `MODULE$` (from [ClassFileEditor.moduleClass]) plus one thin forwarding method per member.
 *
 * Following [CaseClassRuntimeBacking], a forwarder is emitted ONLY when the real, kotlinc-emitted host `.class`
 * declares the exact `name + descriptor` it targets, with the expected `STATIC`-ness — anything else is SKIPPED with a
 * reason rather than emitted as bytecode that lies (a wrong forwarder is a `NoSuchMethodError` at the
 * consumer's runtime, which no typecheck catches).
 *
 * Forwarding shapes, grounded in measured facts:
 * ```
 * // static host (a file facade): ALOAD 1..N; INVOKESTATIC host.name descriptor; <return>
 * // instance host (a plain object): GETSTATIC host.INSTANCE Lhost;; ALOAD 1..N; INVOKEVIRTUAL host.name descriptor; <return>
 * ```
 */
internal object ModuleFacadeRuntimeBacking {
    /** [apply]'s payload. [moduleBytes] is the freshly built module class; [skippedMembers] names every
     *  forwarder that was NOT emitted, and [refusedReifiedHosts] the reified hosts among them whose variant the
     *  bytecode rewrite refused; [extraClasses] are the classes the emitted forwarders instantiate, by
     *  internal name, that the caller must write next to the module class. */
    class Applied(
        val moduleBytes: ByteArray,
        val skippedMembers: List<String>,
        val extraClasses: Map<JvmInternalName, ByteArray> = emptyMap(),
        val refusedReifiedHosts: List<RuntimeBackingPass.RefusedReifiedHost> = [],
    )

    /**
     * A refusal reason when the parameters the rewriter found reaching a `typeOf` marker differ from the ones the
     * signature promised a `KType` for, else `null`. The two are computed from the same bytecode by different code,
     * so a mismatch is a bug that must not reach a consumer as a wrongly-typed forwarder.
     */
    internal fun kTypeMismatch(
        result: ReifiedClassVariantRewriter.Result.Ok,
        promised: List<NonEmptyString>,
        name: NonEmptyString,
    ): String? = ifOrNull(result.kTypeParameters.toSet() != promised.toSet()) {
        "kettle: $name was signed with KTypeOf evidence for $promised but its body reaches typeOf for " +
            "${result.kTypeParameters}; skipped"
    }

    /** The host body of a reified [bridge] rewritten to take one evidence parameter per reified type parameter. */
    internal fun rewriteReifiedBridgeHost(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        hostBytes: ByteArray?,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
    ): ReifiedClassVariantRewriter.Result = if (hostBytes == null) {
        ReifiedClassVariantRewriter.Result
            .Skip("kettle: ${bridge.name}: no bytes for ${bridge.hostInternalName}; skipped")
    } else {
        // The bridge descriptor ends in the evidence parameters, which the real host does not declare yet.
        ReifiedClassVariantRewriter.rewrite(
            hostBytes,
            bridge.hostName,
            bridge.hostDescriptor,
            bridge.reifiedClassParams,
            hostClassBytes,
            externalClassBytes,
            bridge.reifiedKTypeParams.toSet(),
            instanceLoader(
                bridge.receiverSource,
                bridge.hostInternalName,
                bridge.companionOuterInternalName,
                bridge.companionFieldName,
            ),
        )
    }

    /**
     * Writes the rewritten host body as a synthetic method of the facade and returns [bridge] retargeted at it, so the
     * ordinary bridge unboxes the value class arguments, passes the evidence on and boxes the result.
     */
    internal fun ClassFileEditor.Emitter.reifiedVariant(
        bridge: RuntimeBackingSpec.DirectBoxBridge,
        moduleInternalName: JvmInternalName,
        ops: List<(MethodVisitor) -> Unit>,
    ): RuntimeBackingSpec.DirectBoxBridge {
        val host = Type.getMethodType(bridge.hostDescriptor)
        val evidence = Type.getArgumentTypes(bridge.descriptor).takeLast(bridge.reifiedClassParams.size)
        val variantDescriptor = Type.getMethodDescriptor(host.returnType, host.argumentTypes.toList() + evidence)
        val variantName = NES("$" + "${bridge.hostName}$" + "reified")
        method(variantName, variantDescriptor, AccessFlag.PUBLIC or AccessFlag.SYNTHETIC) {
            for (op in ops) op(this)
            emitReturn(host.returnType)
        }
        return bridge.copy(
            hostInternalName = moduleInternalName,
            hostName = variantName,
            hostDescriptor = variantDescriptor,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            reifiedClassParams = [],
            reifiedKTypeParams = [],
        )
    }

    /**
     * How a rewritten instance host reaches the object whose method it replays: through the companion's static field
     * on its outer class, or through the object's `INSTANCE`. `null` for a static host, which has none.
     */
    private fun hostInstanceLoader(forwarder: RuntimeBackingSpec.Forwarder): ((MethodVisitor) -> Unit)? {
        val source = when {
            forwarder.hostIsStatic -> DefaultReceiverSource.NONE

            forwarder.companionOuterInternalName != null && forwarder.companionFieldName != null ->
                DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

            else -> DefaultReceiverSource.GETSTATIC_INSTANCE
        }
        return instanceLoader(
            source,
            forwarder.hostInternalName,
            forwarder.companionOuterInternalName,
            forwarder.companionFieldName,
        )
    }

    private fun instanceLoader(
        source: DefaultReceiverSource,
        host: JvmInternalName,
        companionOuter: JvmInternalName?,
        companionField: NonEmptyString?,
    ): ((MethodVisitor) -> Unit)? = ifOrNull(source != DefaultReceiverSource.NONE) {
        { visitor ->
            when (source) {
                DefaultReceiverSource.ALOAD_THIS -> visitor.visitVarInsn(Opcode.ALOAD, 0)

                DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> visitor.visitFieldInsn(
                    Opcode.GETSTATIC,
                    checkNotNull(companionOuter) { "no companion owner for $host" },
                    checkNotNull(companionField) { "no companion field for $host" },
                    host.asDescriptor(),
                )

                else -> visitor.visitFieldInsn(Opcode.GETSTATIC, host, JvmNames.INSTANCE, host.asDescriptor())
            }
        }
    }

    private fun MethodVisitor.loadArgs(args: List<Type>, firstSlot: Int) = args.fold(firstSlot) { slot, arg ->
        visitVarInsn(arg.getOpcode(Opcode.ILOAD), slot)
        slot + arg.size
    }

    /** Emits `CHECKCAST java/lang/Void` exactly when [facadeParam] is scalac's own `Nothing$` shape and
     *  [hostParam] is kotlinc's real `Void` shape -- the verifier rejects passing a `scala.runtime.Nothing$`
     *  -typed reference where `java.lang.Void` is declared, even though a value of either type can only
     *  ever be `null`, so the cast never fails at runtime. */
    private fun MethodVisitor.castNothingArg(facadeParam: Type, hostParam: Type) {
        if (facadeParam.descriptor in JvmTypes.SCALA_NOTHING_DESCRIPTORS &&
            hostParam.descriptor == JvmTypes.VOID_DESCRIPTOR
        ) {
            visitTypeInsn(Opcode.CHECKCAST, JvmTypes.VOID)
        }
    }

    /** The return-position mirror of [castNothingArg]: emits `CHECKCAST scala/runtime/Nothing$` exactly
     *  when the real host method just returned a `Void` and the facade declares scalac's `Nothing$` shape. */
    private fun MethodVisitor.castNothingReturn(facadeReturn: Descriptor, hostReturn: Descriptor) {
        if (hostReturn == JvmTypes.VOID_DESCRIPTOR && facadeReturn in JvmTypes.SCALA_NOTHING_DESCRIPTORS) {
            visitTypeInsn(Opcode.CHECKCAST, Type.getType(facadeReturn).internalName)
        }
    }

    /** Replaces the argument on the stack with `kotlin.Unit.INSTANCE` and returns true exactly when [facadeParam]
     *  is the `BoxedUnit` scalac erases `Unit` to and [hostParam] is kotlinc's `kotlin.Unit`. */
    private fun MethodVisitor.replaceBoxedUnitArg(facadeParam: Type, hostParam: Type): Boolean {
        val replaced = facadeParam.descriptor == JvmTypes.SCALA_BOXED_UNIT_DESCRIPTOR &&
            hostParam.descriptor == JvmTypes.KOTLIN_UNIT_DESCRIPTOR
        if (replaced) {
            visitInsn(Opcode.POP)
            visitFieldInsn(
                Opcode.GETSTATIC,
                JvmTypes.KOTLIN_UNIT,
                JvmNames.INSTANCE,
                JvmTypes.KOTLIN_UNIT_DESCRIPTOR,
            )
        }
        return replaced
    }

    /** Emits `CHECKCAST` to [hostParam] when the facade declares a different class for the argument than the
     *  host: a type parameter with several interface bounds erases to the interface dotc picks on the facade
     *  and to the first bound on the host. */
    private fun MethodVisitor.castBoundArg(facadeParam: Type, hostParam: Type) {
        if (isBoundErasureDivergence(facadeParam, hostParam)) {
            visitTypeInsn(Opcode.CHECKCAST, hostParam.internalName)
        }
    }

    /** The return-position mirror of [castBoundArg]: casts the host's result to the facade's declared class. */
    private fun MethodVisitor.castBoundReturn(facadeReturn: Type, hostReturn: Type) {
        if (isBoundErasureDivergence(facadeReturn, hostReturn)) {
            visitTypeInsn(Opcode.CHECKCAST, facadeReturn.internalName)
        }
    }

    private fun isBoundErasureDivergence(facade: Type, host: Type): Boolean =
        facade.descriptor != host.descriptor && facade.descriptor.startsWith("L") &&
            host.descriptor.isReferenceDescriptor &&
            host.descriptor != JvmTypes.VOID_DESCRIPTOR && facade.descriptor !in JvmTypes.SCALA_NOTHING_DESCRIPTORS

    /** [loadArgs], but casts each loaded argument from its facade-declared shape to its host-declared shape
     *  via [castNothingArg] -- a true no-op (zero extra bytecode) whenever [facadeParams] and
     *  [hostParam] agree position for position, which is every def without a Nothing component. */
    private fun MethodVisitor.loadArgsBridgingNothing(
        facadeParams: List<Type>,
        hostParam: List<Type>,
        firstSlot: Int,
    ) {
        var slot = firstSlot
        for ([index, type] in facadeParams.withIndex()) {
            visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
            if (!replaceBoxedUnitArg(type, hostParam[index])) {
                castNothingArg(type, hostParam[index])
                castBoundArg(type, hostParam[index])
            }
            slot += type.size
        }
    }

    /** [loadArgs], but `INVOKEVIRTUAL`s `kotlin/Result.unbox-impl` immediately after loading any argument
     *  whose facade-descriptor-level index is in [bridgedIndices] -- a suspend forwarder's own
     *  direct-position `kotlin.Result` parameter, reusing [DirectBoxBridgeRuntimeBacking.emitUnboxImpl]
     *  verbatim. An empty [bridgedIndices] behaves identically to plain [loadArgs]. When [hostArgs]
     *  is supplied, also applies [castNothingArg] per position, the same Nothing/Void bridge
     *  [loadArgsBridgingNothing] applies to an ordinary forwarder -- null (the default) skips it, since a
     *  suspend forwarder's return is already bare `Object` on both sides and needs no such bridge. */
    private fun MethodVisitor.loadArgsBridgingDirect(
        types: List<Type>,
        firstSlot: Int,
        bridgedIndices: Set<Int>,
        hostArgs: List<Type>? = null,
    ) {
        var slot = firstSlot
        for ([index, type] in types.withIndex()) {
            val host = hostArgs?.get(index)
            if (host != null && isSeqOverArray(type, host)) {
                emitSeqToArray(slot, host)
            } else {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
                if (index in bridgedIndices) {
                    emitUnboxImpl()
                }
                host?.let {
                    castNothingArg(type, it)
                    castObjectToBoxedAnyVal(type, it)
                }
            }
            slot += type.size
        }
    }

    /** Emits `CHECKCAST` to [hostParam] when the facade passes `Object` for a nullable `AnyVal` class the host takes boxed. */
    private fun MethodVisitor.castObjectToBoxedAnyVal(facadeParam: Type, hostParam: Type) {
        if (facadeParam.descriptor == JvmTypes.OBJECT_DESCRIPTOR &&
            hostParam.descriptor != JvmTypes.OBJECT_DESCRIPTOR &&
            hostParam.descriptor.isReferenceDescriptor
        ) {
            visitTypeInsn(Opcode.CHECKCAST, hostParam.internalName)
        }
    }

    /** True when the facade takes a repeated parameter, a `Seq`, where the host declares the vararg array. */
    internal fun isSeqOverArray(facade: Type, host: Type): Boolean =
        host.descriptor.toString().startsWith("[") && facade.descriptor == SCALA_SEQ_INTERNAL_NAME.asDescriptor()

    /** [emitSeqToArray] for the host array type [host]. */
    internal fun MethodVisitor.emitSeqToArray(seqSlot: Int, host: Type) {
        val array = host.descriptor.toString()
        emitSeqToArray(
            seqSlot,
            JvmInternalName(if (array.startsWith("[L")) array.removePrefix("[L").removeSuffix(";") else array),
        )
    }

    private val SCALA_SEQ_INTERNAL_NAME = JvmInternalName("scala/collection/immutable/Seq")

    /**
     * Loads the args, converting the `scala.collection.immutable.Seq` argument that stands where [hostParams] declares
     * an array (the last argument when [hostParams] is null) into the real `[L<element>;` array kotlinc's method
     * expects. Branch-free -- javap-measured against real
     * `scala-library-2.13.x`, `size()I`/`copyToArray(Ljava/lang/Object;)I` both resolve through ordinary
     * superinterface lookup (`scala.collection.IterableOnceOps`'s own `default` methods). A primitive array
     * ([elementInternalName] is its `[B`-style descriptor) is built with `NEWARRAY`; `copyToArray` stores the
     * boxed elements into it through `ScalaRunTime.array_update`, which unboxes. An array of arrays
     * ([elementInternalName] is its `[[I`-style descriptor) is built with `ANEWARRAY` of its component.
     */
    internal fun MethodVisitor.loadArgsBridgingTrailingSeq(
        facadeParams: List<Type>,
        elementInternalName: JvmInternalName,
        firstSlot: Int,
        hostParams: List<Type>? = null,
    ) {
        val seqIndex = seqParameterIndex(facadeParams, hostParams)
        var slot = firstSlot
        for ([index, type] in facadeParams.withIndex()) {
            if (index == seqIndex) {
                emitSeqToArray(slot, elementInternalName)
            } else {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
            }
            slot += type.size
        }
    }

    /** The index of the repeated parameter of a facade method: where the host takes an array, else the last one. */
    private fun seqParameterIndex(facadeParams: List<Type>, hostParams: List<Type>?): Int = hostParams?.let { host ->
        facadeParams.indices.firstOrNull { it < host.size && isSeqOverArray(facadeParams[it], host[it]) }
    }
        ?: facadeParams.lastIndex

    /**
     * The variant of this reified suspend forwarder made by kotlinc's coroutine transformer, when the forwarder is the
     * plain shape that [hasOwnMethod] describes; null when it is some other shape.
     */
    private fun RuntimeBackingSpec.Forwarder.stateMachineOf(
        facade: JvmInternalName,
        hostName: NonEmptyString,
        hostBytes: ByteArray?,
        transformers: CoroutineTransformerSource,
        access: ClassAccess,
        inputClassBytes: (JvmInternalName) -> ByteArray?,
    ): ReifiedSuspendStateMachine.Outcome? {
        val isPlain = reifiedClassParams.isNotEmpty() && hostBytes != null && hasOwnMethod()
        if (!isPlain) return null
        return ReifiedSuspendStateMachine.build(
            ReifiedSuspendStateMachine.Request(
                hostBytes = hostBytes,
                hostOwner = hostInternalName,
                hostName = hostName,
                hostDescriptor = hostDescriptor,
                variantOwner = facade,
                variantName = name,
                variantDescriptor = descriptor,
                reifiedParameters = reifiedClassParams,
                access = access,
                receiver = hostReceiver(),
                inputClassBytes = inputClassBytes,
            ),
            transformers,
        )
    }

    /** Whether the compiled host of this forwarder is a suspend function, which ends in its `Continuation`. */
    private fun RuntimeBackingSpec.Forwarder.takesContinuation(): Boolean =
        ReifiedClassVariantRewriter.endsInContinuation(hostName, hostDescriptor)

    /** Whether the host body can be replayed as it is: no bridged parameter or result needs adapting around it. */
    private fun RuntimeBackingSpec.Forwarder.replaysPlainly(): Boolean =
        !directBridgeReturn && directBridgeParamIndices.isEmpty() && boxedReturn == null

    /**
     * Whether the compiled body of [hostName] suspends at all. A suspend host that never suspends is an ordinary body
     * that merely takes a continuation, which the plain rewrite replays whatever the shape of its forwarder.
     */
    private fun RuntimeBackingSpec.Forwarder.suspends(hostBytes: ByteArray, hostName: NonEmptyString): Boolean =
        HostScan.of(hostBytes, hostName, hostDescriptor)?.hasSuspension != false

    private fun RuntimeBackingSpec.DefaultForwarder.bridgeStateMachineOf(
        facade: JvmInternalName,
        bridge: NonEmptyString,
        bridgeDescriptor: Descriptor,
        hostBytes: ByteArray,
        transformers: CoroutineTransformerSource,
        access: ClassAccess,
        inputClassBytes: (JvmInternalName) -> ByteArray?,
    ): ReifiedSuspendStateMachine.Outcome = ReifiedSuspendStateMachine.build(
        ReifiedSuspendStateMachine.Request(
            hostBytes = hostBytes,
            hostOwner = hostInternalName,
            hostName = bridge,
            hostDescriptor = defaultMethodDescriptor,
            variantOwner = facade,
            variantName = bridge,
            variantDescriptor = bridgeDescriptor,
            reifiedParameters = reifiedClassParams,
            access = access,
            inputClassBytes = inputClassBytes,
        ),
        transformers,
    )

    /** What loads the singleton an instance host runs on, or null for a static host. */
    private fun RuntimeBackingSpec.Forwarder.hostReceiver(): ((MethodVisitor) -> Unit)? = ifOrNull(!hostIsStatic) {
        { visitor ->
            if (companionOuterInternalName != null && companionFieldName != null) {
                visitor.visitFieldInsn(
                    Opcode.GETSTATIC,
                    companionOuterInternalName,
                    companionFieldName,
                    hostInternalName.asDescriptor(),
                )
            } else {
                visitor.visitFieldInsn(
                    Opcode.GETSTATIC,
                    hostInternalName,
                    JvmNames.INSTANCE,
                    hostInternalName.asDescriptor(),
                )
            }
        }
    }

    /**
     * Whether a suspend forwarder is a method of its own that a state machine can resume into. A forwarder that
     * rewrites its arguments or its result around the host call (a vararg `Seq`, a bridged value class) is not.
     */
    private fun RuntimeBackingSpec.Forwarder.hasOwnMethod(): Boolean =
        takesContinuation() && varargElementInternalName == null && !directBridgeReturn &&
            directBridgeParamIndices.isEmpty() && boxedReturn == null

    /**
     * The op that turns the repeated `Seq` parameter of a facade method into the array the replayed host
     * body reads from that same local; empty when [forwarder] has no repeated parameter. The `Seq` takes the
     * slot of the host's array parameter (local 0 is the facade's own `this`).
     */
    private fun seqToArrayPrologue(forwarder: RuntimeBackingSpec.Forwarder): List<(MethodVisitor) -> Unit> {
        val element = forwarder.varargElementInternalName ?: return []
        val hostParams = Type.getMethodType(forwarder.hostDescriptor).argumentTypes
        val facadeParams = Type.getMethodType(forwarder.descriptor).argumentTypes
        val seqIndex = seqParameterIndex(facadeParams.take(hostParams.size), hostParams)
        val seqSlot = 1 + hostParams.take(seqIndex).sumOf { it.size }
        return listOf { visitor ->
            visitor.emitSeqToArray(seqSlot, element)
            visitor.visitVarInsn(Opcode.ASTORE, seqSlot)
        }
    }

    /** Loads the `Seq` at [seqSlot] and leaves the host-shaped array copy of it on the stack. */
    internal fun MethodVisitor.emitSeqToArray(seqSlot: Int, elementInternalName: JvmInternalName) {
        visitVarInsn(Opcode.ALOAD, seqSlot) // seq
        visitInsn(Opcode.DUP) // seq, seq
        visitMethodInsn(
            Opcode.INVOKEINTERFACE,
            SCALA_SEQ_INTERNAL_NAME,
            NES("size"),
            JvmNames.NO_ARG_INT_DESCRIPTOR,
            true,
        )
        visitNewArray(elementInternalName) // seq, arr
        visitInsn(Opcode.DUP_X1) // arr, seq, arr
        visitMethodInsn(
            Opcode.INVOKEINTERFACE,
            SCALA_SEQ_INTERNAL_NAME,
            NES("copyToArray"),
            JvmNames.OBJECT_TO_INT_DESCRIPTOR,
            true,
        ) // arr, count
        visitInsn(Opcode.POP) // arr
    }

    /** Pushes a new array of length 0 of the type [arrayDescriptor], the host array of a vararg that is left out. */
    internal fun MethodVisitor.emitEmptyArray(arrayDescriptor: Descriptor) {
        val array = arrayDescriptor.toString()
        val element = if (array.startsWith("[L")) array.removePrefix("[L").removeSuffix(";") else array
        visitInsn(Opcode.ICONST_0)
        visitNewArray(JvmInternalName(element))
    }

    private val NEW_ARRAY_TYPES = mapOf(
        'Z' to NewArrayType.BOOLEAN,
        'B' to NewArrayType.BYTE,
        'C' to NewArrayType.CHAR,
        'S' to NewArrayType.SHORT,
        'I' to NewArrayType.INT,
        'J' to NewArrayType.LONG,
        'F' to NewArrayType.FLOAT,
        'D' to NewArrayType.DOUBLE,
    )

    /** `ANEWARRAY` takes the component's own descriptor when the component is itself an array (`[I` for `[[I`). */
    private fun MethodVisitor.visitNewArray(elementInternalName: JvmInternalName) {
        when {
            elementInternalName.isPrimitiveArrayDescriptor ->
                visitIntInsn(Opcode.NEWARRAY, NEW_ARRAY_TYPES.getValue(elementInternalName.toString()[1]).underlying)

            elementInternalName.isNestedArrayDescriptor ->
                visitTypeInsn(Opcode.ANEWARRAY, JvmInternalName(elementInternalName.toString().drop(1)))

            else -> visitTypeInsn(Opcode.ANEWARRAY, elementInternalName)
        }
    }

    private const val MAX_SUPERCLASS_CHAIN_HOPS = 16

    private fun readHostAccess(hostClassBytes: ByteArray) = buildMap {
        ClassReader(hostClassBytes).visit(
            onMethod = { access, name, descriptor ->
                this[NES("$name$descriptor")] = access
            },
        )
    }

    /**
     * [readHostAccess] of [hostClassBytes], extended with the static methods the host inherits from its
     * superclass chain. kotlinc compiles a `@file:JvmMultifileClass` facade (`SequencesKt`) as an empty public
     * class extending the chain of its parts (`SequencesKt___SequencesKt`, ...), each holding the real static
     * methods, so a member's recorded host is the facade although every method is declared higher up. JVM
     * `invokestatic` resolves such an inherited static through the facade, so the facade stays the call
     * target; only the verification must look at the parents. A member the host declares itself wins over an
     * inherited one with the same name and descriptor.
     */
    private fun readHostAccessWithInheritedStatics(
        hostBytes: ByteArray,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): Map<NonEmptyString, AccessFlag> {
        val access = readHostAccess(hostBytes).toMutableMap()
        for (parentBytes in superclassChainBytes(hostBytes, classBytes)) {
            for ((key, flags) in readHostAccess(parentBytes)) {
                if (flags.isStatic && !key.startsWith("<")) access.putIfAbsent(key, flags)
            }
        }
        return access
    }

    /** The class files of [hostBytes]'s superclass chain, nearest parent first, up to `java.lang.Object`. */
    internal fun superclassChainBytes(
        hostBytes: ByteArray,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): List<ByteArray> = generateSequence(hostBytes) { bytes ->
        val superName = ClassReader(bytes).superName
        ifOrNull(superName != JvmTypes.OBJECT) { classBytes(superName) }
    }.drop(1).take(MAX_SUPERCLASS_CHAIN_HOPS).toList()

    /** A [RuntimeBackingSpec.Forwarder] that passed every verify-or-skip check: [effectiveHostName] is the
     *  real host method name to invoke (may diverge from [RuntimeBackingSpec.Forwarder.hostName] under
     *  [RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED]), and [transplantOps] is non-null
     *  exactly when the real target is a non-public instance method reached via instruction transplant
     *  instead of a plain `INVOKESTATIC`/`INVOKEVIRTUAL`. */
    private data class ResolvedForwarder(
        val forwarder: RuntimeBackingSpec.Forwarder,
        val effectiveHostName: NonEmptyString,
        val transplantOps: List<(MethodVisitor) -> Unit>?,
        /** The facade's own copy of a private static host, called instead of it. */
        val copy: PrivateStaticCopyRuntimeBacking.Result.Ok? = null,
    )

    private class PackageAccessor(val host: JvmInternalName) {
        val methods = linkedSetOf<Pair<NonEmptyString, Descriptor>>()
    }

    /**
     * Builds [spec]'s module class with a real `MODULE$` plus one forwarding method per member in
     * `spec.facade.forwarders`, verified against the real host class bytes [hostClassBytes] supplies.
     *
     * @param externalClassBytes reads a class outside the compiler output (the derivation classpath); the
     *   reified rewriter consults it only to decide whether a call target is public, never to find a host.
     * @param base the module class this facade is added to, when it already exists (a case class's or enum's
     *   companion module, built by its own backing); null builds a fresh module class.
     * @param hostClassBytes reads the real, kotlinc-emitted `.class` for a host internal name, or null when
     *   that class does not exist in the compiler output. A member whose host is missing, or whose exact
     *   name+descriptor is not declared on that host with the expected staticness, is SKIPPED with a
     *   reason — never forwarded blind.
     */
    fun apply(
        spec: RuntimeBackingSpec.ModuleFacade,
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        base: ByteArray? = null,
        transformers: CoroutineTransformerSource = CoroutineTransformerSource(),
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): BackingResult<Applied> {
        val moduleInternalName = spec.moduleInternalName ?: return BackingResult.Skipped(
            "kettle: ModuleFacadeRuntimeBacking.apply called with " +
                "moduleInternalName='null' -- not a usable ModuleFacade spec",
        )

        val hostShapes = mutableMapOf<JvmInternalName, Map<NonEmptyString, AccessFlag>?>()

        fun shapeOf(host: JvmInternalName): Map<NonEmptyString, AccessFlag>? = hostShapes.getOrPut(host) {
            hostClassBytes(host)?.let { readHostAccessWithInheritedStatics(it, hostClassBytes) }
        }

        val skippedMembers = mutableListOf<String>()
        val refusedReifiedHosts = mutableListOf<RuntimeBackingPass.RefusedReifiedHost>()
        val extraClasses = linkedMapOf<JvmInternalName, ByteArray>()
        val accessors = linkedMapOf<JvmInternalName, PackageAccessor>()

        // A $default of a private inline function is package-private, and @JvmPackageName puts its host in a JVM
        // package other than this module's, so the call has to go through a public class in the host's package.
        fun defaultInvokeOwner(forwarder: RuntimeBackingSpec.DefaultForwarder): JvmInternalName {
            val host = forwarder.hostInternalName
            val bridge = NES($$"$${forwarder.hostName}$default")
            val access = shapeOf(host)?.get(NES("$bridge${forwarder.defaultMethodDescriptor}"))
            if (access == null || access.isPublic || host.packagePath == moduleInternalName.packagePath) return host
            val owner = JvmInternalName("$host$$${moduleInternalName.simpleName}")
            accessors.getOrPut(owner) { PackageAccessor(host) }.methods += bridge to forwarder.defaultMethodDescriptor
            return owner
        }

        context(_: BreakContext)
        fun skip(reason: String): Nothing {
            skippedMembers += reason
            abort()
        }

        fun refuseReified(
            owner: JvmInternalName,
            hostName: NonEmptyString,
            reason: String
        ) {
            skippedMembers += reason
            refusedReifiedHosts += RuntimeBackingPass.RefusedReifiedHost(owner, hostName, reason, spec.rootInternalName)
        }

        context(_: BreakContext)
        fun skipReified(
            owner: JvmInternalName,
            hostName: NonEmptyString,
            reason: String
        ): Nothing {
            refuseReified(owner, hostName, reason)
            abort()
        }

        // A module that is its own root is a Kotlin object's real class: add the forwarders to it.
        val augmentsObjectClass = moduleInternalName == spec.rootInternalName
        val build: ClassFileEditor.Emitter.() -> Unit = {
            // hostName: the REAL Kotlin method name on the host -- equal to `name` for a Kotlin `fun`,
            // but a `get<Name>` getter for a `val` property. For a value-class-erased `fun`, the real
            // host method carries kotlinc's undocumented `-<hash>` name-mangle -- resolved by scanning
            // the compiled host `.class` for the single method named `<name>-<hash>` whose descriptor
            // matches the already-erased forwarder descriptor (0 or >1 candidates => skip).
            //
            // Resolved first, for every forwarder, before any bytecode is emitted: several real,
            // measured gaps (a missing host, a name-mangle miscount, a staticness mismatch, a private
            // inline-body target) can only be told apart by walking this same verify chain.
            val resolvedForwarders = spec.facade.forwarders.mapNotNull { forwarder ->
                nullable {
                    val [
                        name,
                        _,
                        hostInternalName,
                        hostIsStatic,
                        hostName,
                        _,
                        _,
                        hostNameResolution,
                        hostDescriptor,
                    ] = forwarder
                    val shape = shapeOf(hostInternalName) ?: skip(
                        "kettle: $moduleInternalName.$name forwards to $hostInternalName, which has no compiled class file; skipped",
                    )
                    val effectiveHostName: NonEmptyString
                    val actualAccess: AccessFlag
                    when (hostNameResolution) {
                        RuntimeBackingSpec.HostNameResolution.EXACT -> {
                            val key = NES("$hostName$hostDescriptor")
                            actualAccess = shape[key] ?: skip(
                                "kettle: $moduleInternalName.$name expected " +
                                    "$hostInternalName.$hostName$hostDescriptor, but that host declares under " +
                                    "'$hostName': " +
                                    shape.keys.filter {
                                        it.startsWith(hostName)
                                    },
                            )
                            effectiveHostName = hostName
                        }

                        RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED -> {
                            val candidates = shape.keys.filter {
                                it.startsWith("$hostName-") && it.endsWith(hostDescriptor)
                            }
                            if (candidates.size != 1) {
                                skip(
                                    "kettle: $moduleInternalName.$name -> a name-mangled " +
                                        "value-class method on $hostInternalName: expected exactly one method " +
                                        "matching '$hostName-*$hostDescriptor', found ${candidates.size}: " +
                                        "$candidates; skipped",
                                )
                            }
                            effectiveHostName = candidates.single().removeSuffix(hostDescriptor)
                            actualAccess = shape.getValue(candidates.single())
                        }
                    }
                    if (actualAccess.isStatic != hostIsStatic) {
                        skip(
                            "kettle: $moduleInternalName.$name expected $hostInternalName.$effectiveHostName$hostDescriptor to be ${if (hostIsStatic) "static" else "an instance method"}, but it is ${if (actualAccess.isStatic) "static" else "an instance method"}; skipped",
                        )
                    }

                    // Real, measured gap (IllegalAccessError on kotlin.Result.success/.failure, both
                    // `public inline fun` on Result's companion -- see InlineBodyTransplantRuntimeBacking's own
                    // KDoc): a forwarding target that genuinely exists with the right staticness can still be
                    // NOT PUBLIC -- kotlinc compiles an inline function's own body to a private method nobody
                    // ever calls directly (every real call site inlines it instead). INVOKEing it from this
                    // facade is always IllegalAccessError. A static private target has no safe transplant
                    // receiver story here (its own slot 0 may be a real, read parameter, not an unused `this`)
                    // -- skipped outright; an instance one is attempted via instruction transplant.
                    var copy: PrivateStaticCopyRuntimeBacking.Result.Ok? = null
                    val transplantOps: List<(MethodVisitor) -> Unit>? = when {
                        forwarder.reifiedClassParams.isNotEmpty() -> when (
                            val result = ReifiedClassVariantRewriter.rewrite(
                                hostClassBytes(hostInternalName).nn(),
                                effectiveHostName,
                                hostDescriptor,
                                forwarder.reifiedClassParams,
                                hostClassBytes,
                                externalClassBytes,
                                forwarder.reifiedKTypeParams.toSet(),
                                hostInstanceLoader(forwarder),
                                isSuspend = forwarder.takesContinuation(),
                            )
                        ) {
                            is ReifiedClassVariantRewriter.Result.Ok -> {
                                kTypeMismatch(result, forwarder.reifiedKTypeParams, forwarder.name)
                                    ?.let { skipReified(hostInternalName, hostName, it) }
                                extraClasses.putAll(result.extraClasses)
                                seqToArrayPrologue(forwarder) + result.ops
                            }

                            is ReifiedClassVariantRewriter.Result.Skip ->
                                skipReified(hostInternalName, hostName, result.reason)
                        }

                        actualAccess.isPublic -> null

                        actualAccess.isStatic -> when (
                            val result = PrivateStaticCopyRuntimeBacking.copy(
                                moduleInternalName,
                                hostInternalName,
                                effectiveHostName,
                                hostDescriptor,
                                hostClassBytes,
                            )
                        ) {
                            is PrivateStaticCopyRuntimeBacking.Result.Ok -> {
                                copy = result
                                null
                            }

                            is PrivateStaticCopyRuntimeBacking.Result.Skip -> skip(result.reason)
                        }

                        else -> when (
                            val result = InlineBodyTransplantRuntimeBacking.capture(
                                hostInternalName,
                                effectiveHostName,
                                hostDescriptor,
                                hostClassBytes,
                            )
                        ) {
                            is Ok -> result.ops
                            is Skip -> skip(result.reason)
                        }
                    }

                    ResolvedForwarder(forwarder, effectiveHostName, transplantOps, copy)
                }
            }

            for (copied in resolvedForwarders.flatMap { it.copy?.methods.orEmpty() }) {
                val access = AccessFlag.PRIVATE or AccessFlag.STATIC or AccessFlag.SYNTHETIC
                method(copied.name, copied.descriptor, access) { copied.replay(this) }
            }

            for ((forwarder, effectiveHostName, transplantOps, copy) in resolvedForwarders) {
                val [
                    name,
                    descriptor,
                    hostInternalName,
                    hostIsStatic,
                    _,
                    companionOuterInternalName,
                    companionFieldName,
                    _,
                    hostDescriptor,
                    varargElementInternalName,
                ] = forwarder
                val descriptorTpe = Type.getMethodType(descriptor)
                val hostParamTpe = Type.getMethodType(hostDescriptor)

                // The varargs access flag is deliberately never set here: under this Seq-shaped facade the
                // last parameter is a scala.collection.immutable.Seq, not an array, so the flag would
                // misdescribe the method's own real shape -- and dotc's own call-site erasure never reads it.
                method(name, descriptor) {
                    when {
                        transplantOps != null -> {
                            for (fn in transplantOps) {
                                fn(this)
                            }
                        }

                        hostIsStatic -> {
                            if (varargElementInternalName != null) {
                                loadArgsBridgingTrailingSeq(
                                    descriptorTpe.argumentTypes,
                                    varargElementInternalName,
                                    firstSlot = 1,
                                    hostParams = hostParamTpe.argumentTypes,
                                )
                            } else {
                                loadArgsBridgingNothing(
                                    descriptorTpe.argumentTypes,
                                    hostParamTpe.argumentTypes,
                                    firstSlot = 1,
                                )
                            }
                            visitMethodInsn(
                                Opcode.INVOKESTATIC,
                                if (copy == null) hostInternalName else moduleInternalName,
                                copy?.entryName ?: effectiveHostName,
                                hostDescriptor,
                                false,
                            )
                        }

                        else -> {
                            // Companion-facade gap: a COMPANION's singleton
                            // is a named static field on its OUTER class (`GETSTATIC outer.<CompanionName>`),
                            if (companionOuterInternalName != null && companionFieldName != null) {
                                visitFieldInsn(
                                    Opcode.GETSTATIC,
                                    companionOuterInternalName,
                                    companionFieldName,
                                    hostInternalName.asDescriptor(),
                                )
                            } else {
                                visitFieldInsn(
                                    Opcode.GETSTATIC,
                                    hostInternalName,
                                    JvmNames.INSTANCE,
                                    hostInternalName.asDescriptor(),
                                )
                            }
                            if (varargElementInternalName != null) {
                                loadArgsBridgingTrailingSeq(
                                    descriptorTpe.argumentTypes,
                                    varargElementInternalName,
                                    firstSlot = 1,
                                    hostParams = hostParamTpe.argumentTypes,
                                )
                            } else {
                                loadArgsBridgingNothing(
                                    descriptorTpe.argumentTypes,
                                    hostParamTpe.argumentTypes,
                                    firstSlot = 1,
                                )
                            }
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                hostInternalName,
                                effectiveHostName,
                                hostDescriptor,
                                false,
                            )
                        }
                    }
                    // transplantOps' own trailing return was already stripped by InlineBodyTransplantRuntimeBacking
                    // .capture (it carried the PRIVATE target's own real, erased return type, not this
                    // facade's) -- every path, transplanted or not, ends with this SAME, correctly-typed
                    // return. castNothingReturn is a no-op whenever the host didn't just return Void.
                    castNothingReturn(descriptorTpe.returnType.descriptor, hostParamTpe.returnType.descriptor)
                    castBoundReturn(descriptorTpe.returnType, hostParamTpe.returnType)
                    emitReturn(descriptorTpe.returnType)
                }
            }

            for (forwarder in spec.facade.suspendForwarders) {
                when (
                    val resolved = SuspendRuntimeBacking
                        .resolve(forwarder, hostClassBytes(forwarder.hostInternalName))
                ) {
                    is BackingResult.Skipped -> skippedMembers += resolved.reason

                    is BackingResult.Backed -> {
                        val effectiveHostName = resolved.value
                        val forwarderType = Type.getType(forwarder.descriptor)
                        val hostType = Type.getType(forwarder.hostDescriptor)
                        val hostBytes = hostClassBytes(forwarder.hostInternalName)
                        val stateMachine = forwarder.stateMachineOf(
                            moduleInternalName,
                            effectiveHostName,
                            hostBytes,
                            transformers,
                            ClassAccess { hostClassBytes(it) ?: externalClassBytes(it) },
                            hostClassBytes,
                        )
                        if (stateMachine is ReifiedSuspendStateMachine.Outcome.Built) {
                            val helper = stateMachine.machine.helper
                            method(helper.name, helper.descriptor, helper.access) { helper.body(this) }
                            method(forwarder.name, forwarder.descriptor) { stateMachine.machine.variantBody(this) }
                            extraClasses.putAll(stateMachine.machine.extraClasses)
                            continue
                        }
                        val delegatesToOverload = hostBytes != null && (
                            forwarder.reifiedDelegateDescriptor != null ||
                                ReifiedDelegationRewriter.pairedOverload(
                                    hostBytes,
                                    effectiveHostName,
                                    forwarder.hostDescriptor,
                                ) != null
                        )
                        if (stateMachine is ReifiedSuspendStateMachine.Outcome.Declined && !delegatesToOverload) {
                            refuseReified(
                                forwarder.hostInternalName,
                                forwarder.hostName,
                                stateMachine.refusal(effectiveHostName, forwarder.hostDescriptor),
                            )
                            continue
                        }
                        val reifiedOps = when {
                            forwarder.reifiedClassParams.isEmpty() -> {
                                null
                            }

                            hostBytes == null -> {
                                refuseReified(
                                    forwarder.hostInternalName,
                                    forwarder.hostName,
                                    "kettle: $moduleInternalName.${forwarder.name}: no bytes for " +
                                        "${forwarder.hostInternalName}; skipped",
                                )
                                null
                            }

                            forwarder.reifiedDelegatesToOverload && forwarder.reifiedDelegateDescriptor == null &&
                                ReifiedDelegationRewriter.pairedOverload(
                                    hostBytes,
                                    effectiveHostName,
                                    forwarder.hostDescriptor,
                                ) == null -> {
                                refuseReified(
                                    forwarder.hostInternalName,
                                    forwarder.hostName,
                                    "kettle: $moduleInternalName.${forwarder.name}: the compiled host is not a pure " +
                                        "delegation to the same-named inline overload; skipped",
                                )
                                null
                            }

                            else -> when (
                                val result = (
                                    forwarder.reifiedDelegateDescriptor ?: ReifiedDelegationRewriter.pairedOverload(
                                        hostBytes,
                                        effectiveHostName,
                                        forwarder.hostDescriptor,
                                    )
                                )?.let { overload ->
                                    ReifiedDelegationRewriter.rewrite(
                                        hostBytes,
                                        forwarder.hostInternalName,
                                        effectiveHostName,
                                        forwarder.hostDescriptor,
                                        overload,
                                        forwarder.reifiedClassParams,
                                        hostClassBytes,
                                        externalClassBytes,
                                        forwarder.reifiedKTypeParams.toSet(),
                                    )
                                } ?: ReifiedClassVariantRewriter.rewrite(
                                    hostBytes,
                                    effectiveHostName,
                                    forwarder.hostDescriptor,
                                    forwarder.reifiedClassParams,
                                    hostClassBytes,
                                    externalClassBytes,
                                    forwarder.reifiedKTypeParams.toSet(),
                                    isSuspend =
                                        forwarder.takesContinuation() &&
                                            (
                                                !forwarder.replaysPlainly() ||
                                                    forwarder.suspends(hostBytes, effectiveHostName)
                                            ),
                                )
                            ) {
                                is ReifiedClassVariantRewriter.Result.Ok -> {
                                    val mismatch = kTypeMismatch(result, forwarder.reifiedKTypeParams, forwarder.name)
                                    if (mismatch == null) {
                                        extraClasses.putAll(result.extraClasses)
                                        seqToArrayPrologue(forwarder) + result.ops
                                    } else {
                                        refuseReified(forwarder.hostInternalName, forwarder.hostName, mismatch)
                                        null
                                    }
                                }

                                is ReifiedClassVariantRewriter.Result.Skip -> {
                                    refuseReified(
                                        forwarder.hostInternalName,
                                        forwarder.hostName,
                                        result.reason,
                                    )
                                    null
                                }
                            }
                        }
                        if (forwarder.reifiedClassParams.isNotEmpty() && reifiedOps == null) continue
                        method(forwarder.name, forwarder.descriptor) {
                            when {
                                reifiedOps != null -> for (fn in reifiedOps) fn(this)

                                forwarder.hostIsStatic -> {
                                    loadArgsBridgingDirect(
                                        forwarderType.argumentTypes,
                                        firstSlot = 1,
                                        forwarder.directBridgeParamIndices,
                                        hostType.argumentTypes,
                                    )
                                    visitMethodInsn(
                                        Opcode.INVOKESTATIC,
                                        forwarder.hostInternalName,
                                        effectiveHostName,
                                        forwarder.hostDescriptor,
                                        false,
                                    )
                                }

                                else -> {
                                    if (forwarder.companionOuterInternalName != null &&
                                        forwarder.companionFieldName != null
                                    ) {
                                        visitFieldInsn(
                                            Opcode.GETSTATIC,
                                            forwarder.companionOuterInternalName,
                                            forwarder.companionFieldName,
                                            forwarder.hostInternalName.asDescriptor(),
                                        )
                                    } else {
                                        visitFieldInsn(
                                            Opcode.GETSTATIC,
                                            forwarder.hostInternalName,
                                            JvmNames.INSTANCE,
                                            forwarder.hostInternalName.asDescriptor(),
                                        )
                                    }
                                    loadArgsBridgingDirect(
                                        forwarderType.argumentTypes,
                                        firstSlot = 1,
                                        forwarder.directBridgeParamIndices,
                                        hostType.argumentTypes,
                                    )
                                    visitMethodInsn(
                                        Opcode.INVOKEVIRTUAL,
                                        forwarder.hostInternalName,
                                        effectiveHostName,
                                        forwarder.hostDescriptor,
                                        false,
                                    )
                                }
                            }
                            // A suspend function's own synchronous fast-path return -- a genuine, direct,
                            // non-nullable kotlin.Result<T> -- needs the COROUTINE_SUSPENDED-check-then-box-impl
                            // sequence kotlinc's own compiled invokeSuspend already uses at this exact position
                            // (measured directly); every OTHER suspend forwarder keeps the plain, unmodified
                            // emitReturn shape.
                            val boxedReturn = forwarder.boxedReturn
                            when {
                                forwarder.directBridgeReturn -> emitSuspendCheckedBoxReturn()
                                boxedReturn != null -> emitBoxedValueClassReturn(boxedReturn)
                                else -> emitReturn(forwarderType.returnType)
                            }
                        }
                    }
                }
            }

            val rewrittenDefaultBridges =
                mutableMapOf<Pair<NonEmptyString, Descriptor>, ReifiedClassVariantRewriter.Result>()
            for (declared in spec.facade.defaultForwarders) {
                val hostBytes = hostClassBytes(declared.hostInternalName)
                val inheritedHosts = hostBytes?.let { superclassChainBytes(it, hostClassBytes) }.orEmpty()
                val forwarder = DefaultForwarderRuntimeBacking.resolve(declared, hostBytes, inheritedHosts)
                val reason = DefaultForwarderRuntimeBacking.verify(forwarder, hostBytes, inheritedHosts)
                when {
                    reason != null -> skippedMembers += reason

                    forwarder.reifiedClassParams.isNotEmpty() -> {
                        val bridgeDescriptor = DefaultForwarderRuntimeBacking.reifiedBridgeDescriptor(forwarder)
                        val bridge = NES($$"$${forwarder.hostName}$default")
                        val bridgeMachine =
                            ifOrNull(
                                hostBytes != null &&
                                    ReifiedClassVariantRewriter.endsInContinuation(
                                        bridge,
                                        forwarder.defaultMethodDescriptor,
                                    ),
                            ) {
                                forwarder.bridgeStateMachineOf(
                                    moduleInternalName,
                                    bridge,
                                    bridgeDescriptor,
                                    hostBytes,
                                    transformers,
                                    ClassAccess { hostClassBytes(it) ?: externalClassBytes(it) },
                                    hostClassBytes,
                                )
                            }
                        if (bridgeMachine is ReifiedSuspendStateMachine.Outcome.Built) {
                            val helper = bridgeMachine.machine.helper
                            method(helper.name, helper.descriptor, helper.access) { helper.body(this) }
                            method(bridge, bridgeDescriptor, AccessFlag.PUBLIC or AccessFlag.SYNTHETIC) {
                                bridgeMachine.machine.variantBody(this)
                            }
                            method(forwarder.name, forwarder.descriptor) {
                                emitBody(forwarder, reifiedBridgeOwner = moduleInternalName)
                            }
                            extraClasses.putAll(bridgeMachine.machine.extraClasses)
                            continue
                        }
                        val bridgeDelegates = hostBytes != null && (
                            forwarder.reifiedDelegateDescriptor != null ||
                                ReifiedDelegationRewriter.pairedOverloadOfBridge(
                                    hostBytes,
                                    forwarder.hostName,
                                    forwarder.defaultMethodDescriptor,
                                ) != null
                        )
                        if (bridgeMachine is ReifiedSuspendStateMachine.Outcome.Declined && !bridgeDelegates) {
                            refuseReified(
                                forwarder.hostInternalName,
                                forwarder.hostName,
                                bridgeMachine.refusal(bridge, forwarder.defaultMethodDescriptor),
                            )
                            continue
                        }
                        val rewritten = rewrittenDefaultBridges.getOrPut(bridge to bridgeDescriptor) {
                            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                            @Suppress("ForbiddenMethodCall")
                            val bytes = requireNotNull(hostBytes)
                            val overload = forwarder.reifiedDelegateDescriptor
                                ?: ReifiedDelegationRewriter.pairedOverloadOfBridge(
                                    bytes,
                                    forwarder.hostName,
                                    forwarder.defaultMethodDescriptor,
                                )
                            when {
                                overload == null && forwarder.reifiedDelegatesToOverload ->
                                    ReifiedClassVariantRewriter.Result.Skip(
                                        "kettle: $moduleInternalName.${forwarder.name}: the compiled default bridge " +
                                            "is not a pure delegation to the same-named inline overload; skipped",
                                    )

                                overload != null -> ReifiedDelegationRewriter.rewrite(
                                    bytes,
                                    forwarder.hostInternalName,
                                    bridge,
                                    forwarder.defaultMethodDescriptor,
                                    overload,
                                    forwarder.reifiedClassParams,
                                    hostClassBytes,
                                    externalClassBytes,
                                    forwarder.reifiedKTypeParams.toSet(),
                                )

                                else -> ReifiedClassVariantRewriter.rewrite(
                                    bytes,
                                    bridge,
                                    forwarder.defaultMethodDescriptor,
                                    forwarder.reifiedClassParams,
                                    hostClassBytes,
                                    externalClassBytes,
                                    forwarder.reifiedKTypeParams.toSet(),
                                )
                            }
                        }
                        val mismatch = (rewritten as? ReifiedClassVariantRewriter.Result.Ok)
                            ?.let { kTypeMismatch(it, forwarder.reifiedKTypeParams, forwarder.name) }
                        when {
                            mismatch != null -> refuseReified(forwarder.hostInternalName, forwarder.hostName, mismatch)

                            rewritten is ReifiedClassVariantRewriter.Result.Skip ->
                                refuseReified(forwarder.hostInternalName, forwarder.hostName, rewritten.reason)

                            rewritten is ReifiedClassVariantRewriter.Result.Ok -> {
                                extraClasses.putAll(rewritten.extraClasses)
                                method(bridge, bridgeDescriptor, AccessFlag.PUBLIC or AccessFlag.SYNTHETIC) {
                                    for (op in rewritten.ops) op(this)
                                    emitReturn(Type.getReturnType(bridgeDescriptor))
                                }
                                method(forwarder.name, forwarder.descriptor) {
                                    emitBody(forwarder, reifiedBridgeOwner = moduleInternalName)
                                }
                            }
                        }
                    }

                    else -> {
                        val invokeOwner = defaultInvokeOwner(forwarder)
                        method(forwarder.name, forwarder.descriptor) {
                            emitBody(forwarder, invokeOwner = invokeOwner)
                        }
                    }
                }
            }

            for (alias in spec.facade.operatorAliases) {
                val reason = OperatorAliasRuntimeBacking.verify(alias, hostClassBytes(alias.hostInternalName))
                if (reason != null) {
                    skippedMembers += reason
                } else {
                    method(alias.name, alias.descriptor) {
                        OperatorAliasRuntimeBacking.emitBody(this, alias)
                    }
                }
            }

            // Same real, measured gap InlineBodyTransplantRuntimeBacking's own KDoc describes
            // (IllegalAccessError on kotlin.Result.Companion.success/.failure, both `public inline fun`
            // compiled to a `private` JVM method) -- `verify` below only confirms EXISTENCE and
            // staticness, never public-ness, so a bridge whose real target is private needs the exact
            // same transplant-or-skip treatment the ordinary forwarders loop above already applies.
            val bridgeCopies = mutableListOf<PrivateStaticCopyRuntimeBacking.CopiedMethod>()
            val resolvedBridges = spec.facade.directBoxBridges.mapNotNull { declared ->
                nullable {
                    val hostBytesForBridge = hostClassBytes(declared.hostInternalName)
                    val inheritedHosts = hostBytesForBridge?.let { superclassChainBytes(it, hostClassBytes) }.orEmpty()
                    val bridge = when (
                        val resolved = DirectBoxBridgeRuntimeBacking
                            .resolve(declared, hostBytesForBridge, inheritedHosts)
                    ) {
                        is BackingResult.Backed -> resolved.value
                        is BackingResult.Skipped -> skip(resolved.reason)
                    }
                    if (bridge.reifiedClassParams.isNotEmpty()) {
                        return@nullable when (
                            val variant = rewriteReifiedBridgeHost(
                                bridge,
                                hostBytesForBridge,
                                hostClassBytes,
                                externalClassBytes,
                            )
                        ) {
                            is ReifiedClassVariantRewriter.Result.Skip ->
                                skipReified(bridge.hostInternalName, bridge.hostName, variant.reason)

                            is ReifiedClassVariantRewriter.Result.Ok -> {
                                kTypeMismatch(variant, bridge.reifiedKTypeParams, bridge.name)
                                    ?.let { skipReified(bridge.hostInternalName, bridge.hostName, it) }
                                extraClasses.putAll(variant.extraClasses)
                                reifiedVariant(bridge, moduleInternalName, variant.ops) to null
                            }
                        }
                    }
                    // A private static host is called through the facade's own copy of it.
                    if (bridge.receiverSource == DefaultReceiverSource.NONE &&
                        !DirectBoxBridgeRuntimeBacking.isPublicTarget(bridge, hostBytesForBridge.nn(), inheritedHosts)
                    ) {
                        return@nullable when (
                            val result = PrivateStaticCopyRuntimeBacking.copy(
                                moduleInternalName,
                                bridge.hostInternalName,
                                bridge.hostName,
                                bridge.hostDescriptor,
                                hostClassBytes,
                            )
                        ) {
                            is PrivateStaticCopyRuntimeBacking.Result.Ok -> {
                                bridgeCopies += result.methods
                                bridge.copy(hostInternalName = moduleInternalName, hostName = result.entryName) to null
                            }

                            is PrivateStaticCopyRuntimeBacking.Result.Skip -> skip(result.reason)
                        }
                    }
                    val bridgeTransplantOps = when {
                        DirectBoxBridgeRuntimeBacking.isPublicTarget(
                            bridge,
                            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                            @Suppress("ForbiddenMethodCall") requireNotNull(hostBytesForBridge) {
                                "verify already confirmed $bridge has host bytes"
                            },
                            inheritedHosts,
                        ) -> null

                        else -> when (
                            val result = InlineBodyTransplantRuntimeBacking.capture(
                                bridge.hostInternalName,
                                bridge.hostName,
                                bridge.hostDescriptor,
                                hostClassBytes,
                            )
                        ) {
                            is Ok -> result.ops
                            is Skip -> skip(result.reason)
                        }
                    }
                    bridge to bridgeTransplantOps
                }
            }

            for (copied in bridgeCopies) {
                val access = AccessFlag.PRIVATE or AccessFlag.STATIC or AccessFlag.SYNTHETIC
                method(copied.name, copied.descriptor, access) { copied.replay(this) }
            }

            for ([bridge, bridgeTransplantOps] in resolvedBridges) {
                method(bridge.name, bridge.descriptor) {
                    if (bridgeTransplantOps != null) {
                        emitTransplantedBody(bridge, bridgeTransplantOps)
                    } else {
                        emitBody(bridge)
                    }
                }
            }

            for (forwarder in spec.facade.fieldForwarders) {
                // A `MODULE$` field belongs to a module class this pass writes itself, possibly not yet.
                val reason = if (forwarder.fieldName == JvmNames.MODULE_FIELD) {
                    null
                } else {
                    CompanionFieldRuntimeBacking.verify(forwarder, hostClassBytes(forwarder.fieldOwnerInternalName))
                }
                if (reason != null) {
                    skippedMembers += (reason)
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder)
                    }
                }
            }

            // This facade is a separate object from the real Kotlin singleton it fronts, so a value real
            // Kotlin code produced is never `eq` to this class's MODULE$. javap-verified: a Scala 3
            // stable-id pattern (`case Off =>`) compiles to `Off$.MODULE$.equals(scrutinee)`, so
            // overriding equals() here makes the match succeed regardless of which side produced the
            // value -- sound since a singleton carries no state. Skipped for a `$package` facade, whose
            // `rootInternalName` is a synthetic name kotlinc never writes.
            //
            // Doesn't fix the reverse direction: a facade instance passed into real Kotlin `is Off` is a
            // hard JVM `instanceof`, unaffected by this override. Still open.
            if (!augmentsObjectClass && base == null && hostClassBytes(spec.rootInternalName) != null) {
                method(NES("equals"), JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Opcode.ALOAD, 1)
                    val notSameRef = Label()
                    visitJumpInsn(Opcode.IF_ACMPNE, notSameRef)
                    visitInsn(Opcode.ICONST_1)
                    visitInsn(Opcode.IRETURN)
                    visitLabel(notSameRef)
                    visitVarInsn(Opcode.ALOAD, 1)
                    visitTypeInsn(Opcode.INSTANCEOF, spec.rootInternalName)
                    visitInsn(Opcode.IRETURN)
                }
            }
        }

        val moduleBytes = if (base != null) {
            ClassFileEditor.augment(base, build = build)
        } else if (augmentsObjectClass) {
            val objectBytes = hostClassBytes(spec.rootInternalName)
                ?: return BackingResult.Skipped("kettle: $moduleInternalName has no compiled class file")
            ClassFileEditor.augment(objectBytes, build = build)
        } else {
            ClassFileEditor.moduleClass(
                moduleInternalName,
                interfaces = spec.interfaceInternalNames.map { it },
                build = build,
            )
        }

        for ([owner, accessor] in accessors) {
            extraClasses[owner] = ClassFileEditor.staticBridges(owner, accessor.host, accessor.methods)
        }

        return BackingResult.Backed(
            Applied(
                moduleBytes,
                skippedMembers + spec.facade.varargCollisionDiagnostics,
                extraClasses,
                refusedReifiedHosts,
            ),
        )
    }

    /**
     * The members of [facade] that a case class's or enum's own companion backing does not emit -- suspend members
     * and direct box bridges -- added to [moduleBytes] by the same code a plain companion's facade uses. Returns the
     * module class unchanged when [facade] has none.
     */
    fun addSuspendAndBridgeMembers(
        moduleBytes: ByteArray,
        spec: RuntimeBackingSpec,
        facade: RuntimeBackingSpec.FacadeForwarders?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): Applied {
        val reified = facade?.forwarders.orEmpty().filter { it.reifiedClassParams.isNotEmpty() }
        val unhandled = facade?.takeIf {
            reified.isNotEmpty() || it.suspendForwarders.isNotEmpty() || it.directBoxBridges.isNotEmpty()
        } ?: return Applied(moduleBytes, [])
        val onlyUnhandled = RuntimeBackingSpec.FacadeForwarders(
            forwarders = reified,
            defaultForwarders = [],
            suspendForwarders = unhandled.suspendForwarders,
            directBoxBridges = unhandled.directBoxBridges,
        )
        val moduleSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = spec.rootInternalName,
            moduleInternalName = spec.moduleInternalName,
            simpleName = spec.simpleName,
            facade = onlyUnhandled,
            interfaceInternalNames = [],
        )
        return when (val result = apply(moduleSpec, externalClassBytes, moduleBytes, hostClassBytes = hostClassBytes)) {
            is BackingResult.Backed -> result.value
            is BackingResult.Skipped -> Applied(moduleBytes, [result.reason])
        }
    }
}
