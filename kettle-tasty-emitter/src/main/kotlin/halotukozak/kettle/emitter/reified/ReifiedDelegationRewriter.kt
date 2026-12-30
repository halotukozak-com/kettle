package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.metadata.ReifiedDelegation
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.removeSuffix

/**
 * The variant of a reified `suspend` host that only calls an overload of its own name taking one more parameter
 * (`f(a) = f(a, Info(R::class, typeOf<R>()))`). The body is the host's own prologue, which builds that parameter from
 * its reified markers and is replayed with the evidence in their place, between the loads of the host's parameters:
 *
 * ```
 * load a; <build Info from the evidence>; load the rest, the continuation included; invokestatic f(a, Info, ...)
 * ```
 *
 * The overload is compiled normally, so the variant passes its own continuation on and returns the overload's result,
 * `COROUTINE_SUSPENDED` included, and needs no state machine. That the host is nothing but this call is established
 * where the host is read, which hands over the overload's descriptor.
 */
internal object ReifiedDelegationRewriter {
    /**
     * The overload that the host [hostName]`[hostDescriptor]` is a pure delegation to, read from [hostBytes], for a
     * host whose pairing was not recorded when it was extracted (the compiler plugin runs before any host bytes exist).
     */
    fun pairedOverload(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        hostDescriptor: Descriptor,
    ): Descriptor? = ReifiedDelegation.overloadOf(hostBytes, hostName, hostDescriptor)

    /** [pairedOverload] for the host that the `$default` bridge with [bridgeDescriptor] stands in for. */
    fun pairedOverloadOfBridge(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        bridgeDescriptor: Descriptor,
    ): Descriptor? {
        val bridge = Type.getMethodType(bridgeDescriptor)
        val host = Type.getMethodDescriptor(bridge.returnType, bridge.argumentTypes.dropLast(DEFAULT_TAIL_ARGUMENTS))
        return pairedOverload(hostBytes, hostName, host)
    }

    fun rewrite(
        hostBytes: ByteArray,
        hostInternalName: JvmInternalName,
        hostName: NonEmptyString,
        hostDescriptor: Descriptor,
        overloadDescriptor: Descriptor,
        reifiedParameterNames: List<NonEmptyString>,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        kTypeParameters: Set<NonEmptyString>,
    ): ReifiedClassVariantRewriter.Result {
        val isDefaultBridge = hostName.endsWith(DEFAULT_SUFFIX)
        val hostArguments = Type.getMethodType(hostDescriptor).argumentTypes.let {
            if (isDefaultBridge) it.dropLast(DEFAULT_TAIL_ARGUMENTS) else it
        }
        val overloadName = if (isDefaultBridge) hostName.removeSuffix(DEFAULT_SUFFIX) else hostName
        val overloadArguments = Type.getMethodType(overloadDescriptor).argumentTypes
        val extraIndex = overloadArguments.indices.singleOrNull { skipped ->
            overloadArguments.filterIndexed { index, _ -> index != skipped } == hostArguments
        } ?: return ReifiedClassVariantRewriter.Result.Skip(
            "kettle: $overloadName$overloadDescriptor does not take exactly one parameter more than " +
                "$hostName$hostDescriptor, so it is not the overload the host delegates to; skipped",
        )
        val prologue = ReifiedClassVariantRewriter.rewrite(
            hostBytes,
            hostName,
            hostDescriptor,
            reifiedParameterNames,
            hostClassBytes,
            externalClassBytes,
            kTypeParameters,
            prologueOnly = true,
        )
        if (prologue !is ReifiedClassVariantRewriter.Result.Ok) return prologue
        val before = hostArguments.take(extraIndex)
        val beforeSlots = before.sumOf { it.size }
        val call: (MethodVisitor) -> Unit = { visitor ->
            visitor.load(hostArguments.drop(extraIndex), firstSlot = 1 + beforeSlots)
            visitor.visitMethodInsn(Opcode.INVOKESTATIC, hostInternalName, overloadName, overloadDescriptor, false)
        }
        if (!isDefaultBridge) {
            return prologue
                .copy(ops = listOf<(MethodVisitor) -> Unit>({ it.load(before, firstSlot = 1) }) + prologue.ops + call)
        }
        // The replayed prologue first fills the omitted arguments in their own locals, so the arguments are loaded
        // only after it. The built object waits in the local of the marker parameter, which nothing reads.
        val builtSlot = hostArguments.sumOf { it.size } + 1 + reifiedParameterNames.size + 1
        val ops = prologue.ops + listOf<(MethodVisitor) -> Unit>(
            { it.visitVarInsn(Opcode.ASTORE, builtSlot) },
            { it.load(before, firstSlot = 1) },
            { it.visitVarInsn(Opcode.ALOAD, builtSlot) },
            call,
        )
        return prologue.copy(ops = ops)
    }

    private const val DEFAULT_SUFFIX = "\$default"
    private const val DEFAULT_TAIL_ARGUMENTS = 2

    private fun MethodVisitor.load(types: List<Type>, firstSlot: Int) {
        var slot = firstSlot
        for (type in types) {
            visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
            slot += type.size
        }
    }
}
