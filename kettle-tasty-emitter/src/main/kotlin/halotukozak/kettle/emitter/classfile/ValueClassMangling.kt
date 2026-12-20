package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.Type
import java.security.MessageDigest
import java.util.Base64

/**
 * The hash kotlinc appends to the name of a member whose signature names a value class (`minus-9H9ifzQ`): the first
 * five bytes of the MD5 of a signature string, in URL-safe Base64 without padding. The string is the value class
 * parameters, a value class as `L<fq name>;` and every other parameter as `_`, concatenated with no separator; a
 * function that returns a value class appends `:` and the return type in the same form. It was measured against the real `kotlin.time.Duration.plus-LRDsOJo` and
 * `kotlin.text.unicode.CodePoint.minus-9H9ifzQ` and `minus-0ZsbHTE`.
 *
 * The hash is only used to tell apart members that share a name prefix and a descriptor, and the choice is still
 * verified against the real class file, so a signature this does not model leaves the members ambiguous rather than
 * wrong.
 */
internal object ValueClassMangling {
    private const val HASH_BYTES = 5

    /**
     * The suffixes [bridge]'s real member may carry: the hash of its parameters, and the hash with its value class
     * return appended. A parameter that is not a value class counts as `_` in the first form; the second form skips
     * it, which is how the real `CodePoint.minus(Int)` was hashed. Empty when the bridge names no value class.
     */
    fun suffixesOf(bridge: RuntimeBackingSpec.ValueClassMemberBridge): Set<String> {
        val type = Type.getMethodType(bridge.descriptor)
        val returned = type.returnType.takeIf { bridge.returnBridged }?.let(::signatureOf)
        val parameterForms = listOf(
            type.argumentTypes.mapIndexed { index, argType ->
                if (index in bridge.paramBridgedIndices) signatureOf(argType) else "_"
            },
            type.argumentTypes.filterIndexed { index, _ -> index in bridge.paramBridgedIndices }.map(::signatureOf),
        ).map { it.joinToString("") }
        return parameterForms
            .flatMap { paramsPart ->
                listOfNotNull(
                    paramsPart.takeIf { bridge.paramBridgedIndices.isNotEmpty() },
                    returned?.let { "$paramsPart:$it" },
                )
            }.mapTo(mutableSetOf(), ::hash)
    }

    private fun signatureOf(type: Type): String =
        "L${type.internalName.toString().replace('/', '.').replace('$', '.')};"

    private fun hash(signature: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(signature.toByteArray()).copyOf(HASH_BYTES)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}
