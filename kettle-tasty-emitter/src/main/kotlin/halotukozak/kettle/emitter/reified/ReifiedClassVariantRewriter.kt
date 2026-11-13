package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.util.NonEmptyString

internal object ReifiedClassVariantRewriter {
    sealed interface Result {
        data class Ok(val ops: List<(MethodVisitor) -> Unit>) : Result

        data class Skip(val reason: String) : Result
    }

    @Suppress("UNUSED_PARAMETER")
    fun rewrite(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        hostDescriptor: NonEmptyString,
        reifiedParameterNames: List<NonEmptyString>,
        hostClassBytes: (NonEmptyString) -> ByteArray?,
    ): Result = Result.Skip("not implemented")
}
