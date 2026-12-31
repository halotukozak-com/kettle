package halotukozak.kettle.emitter.coroutines

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.AnnotationVisitor
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus
import org.objectweb.asm.Attribute

/**
 * The evidence-taking variant of a reified suspend host whose suspension points are not all tail calls, made by kotlinc's
 * own coroutine transformer instead of a state machine built by hand. The host body, with its reified operations turned
 * into `calls on the evidence, is transformed into a method [helper] of the class that holds the
 * variant, and the variant is a forwarder to it. The continuation the transformer builds is [extraClasses].
 */
internal class ReifiedSuspendStateMachine(
    val helper: Method,
    val variantBody: (MethodVisitor) -> Unit,
    val extraClasses: Map<JvmInternalName, ByteArray>,
) {
    class Method(
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val access: AccessFlag,
        val body: (MethodVisitor) -> Unit,
    )

    /** The host and the variant to make of it. [variantOwner] is the class that gets the variant, [hostOwner] declares the host. */
    class Request(
        val hostBytes: ByteArray,
        val hostOwner: JvmInternalName,
        val hostName: NonEmptyString,
        val hostDescriptor: Descriptor,
        val variantOwner: JvmInternalName,
        val variantName: NonEmptyString,
        val variantDescriptor: Descriptor,
        val reifiedParameters: List<NonEmptyString>,
        val access: ClassAccess,
    )

    sealed interface Outcome {
        class Built(val machine: ReifiedSuspendStateMachine) : Outcome

        /** The coroutine transformer does not apply; [reason] is null when the host simply needs no state machine. */
        class Declined(val reason: String?) : Outcome
    }

    companion {
        private const val HELPER_SUFFIX = "\$kettleState"
        private const val CONTINUATION_INFIX = "\$kettleState\$"
        private const val HEX_RADIX = 16

        fun build(request: Request, source: CoroutineTransformerSource): Outcome {
            val scan = HostScan.of(request.hostBytes, request.hostName, request.hostDescriptor)
            val movesToAnotherClass = request.variantOwner != request.hostOwner
            val evidence = evidenceTypesOf(request)
            return when {
                scan == null || !scan.hasStatefulSuspension -> Outcome.Declined(null)

                evidence == null || !keepsHostParameters(request) ->
                    Outcome.Declined(
                        "the variant is not the host with a ClassTag or a KType for each reified parameter",
                    )

                movesToAnotherClass && !scan.isStatic ->
                    Outcome.Declined("the host is an instance method of another class")

                movesToAnotherClass && scan.inaccessibleReason(request.access) != null ->
                    Outcome.Declined(scan.inaccessibleReason(request.access))

                else -> transform(request, scan, evidence, source)
            }
        }

        /** The `ClassTag` or `KType` the variant takes for each reified parameter, or null when it takes anything else. */
        private fun evidenceTypesOf(request: Request): List<JvmInternalName>? {
            val known = mapOf(
                JvmTypes.SCALA_CLASS_TAG_DESCRIPTOR to JvmTypes.SCALA_CLASS_TAG,
                JvmTypes.KTYPE_DESCRIPTOR to JvmTypes.KTYPE,
            )
            val types = Type
                .getArgumentTypes(request.variantDescriptor)
                .takeLast(request.reifiedParameters.size)
                .map { known[it.descriptor] }
            return if (null in types) null else types.filterNotNull()
        }

        private fun keepsHostParameters(request: Request): Boolean {
            val variant = Type.getArgumentTypes(request.variantDescriptor).dropLast(request.reifiedParameters.size)
            return variant.map { it.descriptor } ==
                Type.getArgumentTypes(request.hostDescriptor).map { it.descriptor }
        }

        private fun transform(
            request: Request,
            scan: HostScan,
            evidence: List<JvmInternalName>,
            source: CoroutineTransformerSource
        ): Outcome = when (val availability = source.transformer()) {
            is CoroutineTransformerSource.Availability.Unavailable -> Outcome.Declined(availability.reason)

            is CoroutineTransformerSource.Availability.Available -> {
                val helperName = request.variantName + HELPER_SUFFIX
                val continuation = continuationName(request)
                val outcome = availability.transformer.transform(
                    KotlincCoroutineTransformer.Request(
                        request.hostBytes,
                        request.hostName.toString(),
                        request.hostDescriptor.toString(),
                        request.variantOwner,
                        helperName.toString(),
                        continuation,
                        request.reifiedParameters.map(NonEmptyString::toString),
                        evidence,
                    ),
                )
                when (outcome) {
                    is KotlincCoroutineTransformer.Outcome.Refused -> Outcome.Declined(outcome.reason)

                    is KotlincCoroutineTransformer.Outcome.Built ->
                        Outcome.Built(assemble(request, scan, helperName, continuation, outcome))
                }
            }
        }

        private fun continuationName(request: Request): JvmInternalName =
            request.variantOwner + "$CONTINUATION_INFIX${request.variantName}$" +
                request.variantDescriptor
                    .toString()
                    .hashCode()
                    .toUInt()
                    .toString(HEX_RADIX)

        private fun assemble(
            request: Request,
            scan: HostScan,
            helperName: NonEmptyString,
            continuation: JvmInternalName,
            built: KotlincCoroutineTransformer.Outcome.Built,
        ): ReifiedSuspendStateMachine {
            val access = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC
            val helper = Method(
                helperName,
                request.variantDescriptor,
                if (scan.isStatic) access or AccessFlag.STATIC else access,
                replayOf(built.helperClass, helperName),
            )
            return ReifiedSuspendStateMachine(
                helper,
                { visitor -> forward(visitor, request, scan.isStatic, helperName) },
                mapOf(continuation to built.continuationClass),
            )
        }

        private fun forward(
            visitor: MethodVisitor,
            request: Request,
            isStatic: Boolean,
            helperName: NonEmptyString
        ) {
            val signature = Type.getMethodType(request.variantDescriptor)
            if (!isStatic) visitor.visitVarInsn(Opcode.ALOAD, 0)
            var slot = 1
            for (argument in signature.argumentTypes) {
                visitor.visitVarInsn(argument.getOpcode(Opcode.ILOAD), slot)
                slot += argument.size
            }
            visitor.visitMethodInsn(
                if (isStatic) Opcode.INVOKESTATIC else Opcode.INVOKEVIRTUAL,
                request.variantOwner,
                helperName,
                request.variantDescriptor,
                false,
            )
            visitor.visitInsn(signature.returnType.getOpcode(Opcode.IRETURN))
        }

        /** Replays the body of the method [methodName] of [holder] into whatever method visitor it is given. */
        private fun replayOf(holder: ByteArray, methodName: NonEmptyString): (MethodVisitor) -> Unit = { target ->
            ClassReader(holder).accept(
                object : ClassVisitor(APIVersion.ASM9) {
                    override fun visitMethod(
                        access: AccessFlag,
                        name: NonEmptyString,
                        descriptor: Descriptor,
                        signature: String?,
                        exceptions: List<NonEmptyString>,
                    ): MethodVisitor? = if (name == methodName) BodyOnly(target) else null
                },
                ParsingOptions.SKIP_FRAMES or ParsingOptions.SKIP_DEBUG,
            )
        }
    }

    /** Passes the instructions and the exception table on, and nothing that belongs to the method's declaration. */
    private class BodyOnly(target: MethodVisitor) : MethodVisitor(APIVersion.ASM9, target) {
        override fun visitCode() = Unit

        override fun visitMaxs(maxStack: Int, maxLocals: Int) = Unit

        override fun visitEnd() = Unit

        override fun visitAttribute(attribute: Attribute) = Unit

        override fun visitAnnotation(descriptor: Descriptor, visible: Boolean): AnnotationVisitor? = null

        override fun visitParameter(name: NonEmptyString, access: AccessFlag) = Unit
    }
}

/** What a refusal of the hand-built path says when the coroutine transformer was the other way to make the variant. */
internal fun String?.asReasonSuffix(): String =
    this?.let { " (kotlinc's coroutine transformer was not used: $it)" }.orEmpty()
