package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString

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
        val hostArguments = Type.getMethodType(hostDescriptor).argumentTypes
        val overloadArguments = Type.getMethodType(overloadDescriptor).argumentTypes
        val extraIndex = overloadArguments.indices.singleOrNull { skipped ->
            overloadArguments.filterIndexed { index, _ -> index != skipped } == hostArguments
        } ?: return ReifiedClassVariantRewriter.Result.Skip(
            "kettle: $hostName$overloadDescriptor does not take exactly one parameter more than " +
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
        val ops = listOf<(MethodVisitor) -> Unit>({ it.load(before, firstSlot = 1) }) + prologue.ops + listOf(
            { visitor ->
                visitor.load(hostArguments.drop(extraIndex), firstSlot = 1 + beforeSlots)
                visitor.visitMethodInsn(Opcode.INVOKESTATIC, hostInternalName, hostName, overloadDescriptor, false)
            },
        )
        return prologue.copy(ops = ops)
    }

    private fun MethodVisitor.load(types: List<Type>, firstSlot: Int) {
        var slot = firstSlot
        for (type in types) {
            visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
            slot += type.size
        }
    }
}
