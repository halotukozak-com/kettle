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
import halotukozak.kettle.emitter.reified.AnonymousClassCloner
import halotukozak.kettle.emitter.reified.CapturedSuperclass
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.plus
import org.objectweb.asm.Attribute

/**
 * The evidence-taking variant of a reified suspend host, made by kotlinc's own coroutine transformer. The host body, with
 * its reified operations turned into calls on the evidence, is transformed into a method [helper] of the class that
 * holds the variant, and the variant is a forwarder to it. The continuation the transformer builds, and the clones of
 * the classes the host instantiates, are [extraClasses]. A host whose suspensions are all tail calls needs no state
 * machine and gets no continuation.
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

    /**
     * The host and the variant to make of it. [variantOwner] is the class that gets the variant, [hostOwner] declares the
     * host. An instance host of another class takes its instance from [receiver], which pushes it. [inputClassBytes]
     * reads the classes of the input, which are the ones that can be cloned.
     */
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
        val receiver: ((MethodVisitor) -> Unit)? = null,
        val inputClassBytes: (JvmInternalName) -> ByteArray? = { null },
    )

    sealed interface Outcome {
        class Built(val machine: ReifiedSuspendStateMachine) : Outcome

        /** The coroutine transformer does not apply to the host, which has no other way to be made. */
        class Declined(val reason: String) : Outcome {
            fun refusal(host: NonEmptyString, descriptor: Descriptor): String =
                "kettle: cannot rewrite reified suspend $host$descriptor -- $reason; skipped"
        }
    }

    companion {
        private const val HELPER_SUFFIX = "\$kettleState"
        private const val CONTINUATION_INFIX = "\$kettleState\$"
        private const val HEX_RADIX = 16
        private const val DEFAULT_SUFFIX = "\$default"

        fun build(request: Request, source: CoroutineTransformerSource): Outcome {
            val scan = HostScan.of(request.hostBytes, request.hostName, request.hostDescriptor)
            val movesToAnotherClass = request.variantOwner != request.hostOwner
            val captured = scan?.let { capturedOf(request, it) }.orEmpty()
            val evidence = evidenceTypesOf(request, captured)
            return when {
                scan == null -> Outcome.Declined("the host class declares no method ${request.hostName}")

                evidence == null || !keepsHostParameters(request) ->
                    Outcome.Declined(
                        "the variant is not the host with a ClassTag or a KType for each reified parameter, or with the superclass object a type is captured in",
                    )

                movesToAnotherClass && !scan.isStatic && request.receiver == null ->
                    Outcome.Declined("the host is an instance method of another class")

                movesToAnotherClass && !scan.isStatic && !request.access.isPublicClass(request.hostOwner) ->
                    Outcome
                        .Declined(
                            "the host is an instance method of the class ${request.hostOwner}, which is not public",
                        )

                else -> inaccessible(request, scan, movesToAnotherClass)
                    ?: transform(request, scan, evidence, captured, source)
            }
        }

        private fun inaccessible(
            request: Request,
            scan: HostScan,
            movesToAnotherClass: Boolean
        ): Outcome.Declined? =
            if (movesToAnotherClass) scan.inaccessibleReason(request.access)?.let(Outcome::Declined) else null

        /** The clones of the classes the host instantiates that kotlinc left marker-bearing, or the reason one cannot be made. */
        private fun clonesOf(
            request: Request,
            scan: HostScan,
            evidence: List<JvmInternalName>,
        ): Pair<AnonymousClassCloner, String?> {
            val kTypes = request.reifiedParameters
                .zip(evidence)
                .filter { it.second == JvmTypes.KTYPE }
                .map { it.first }
            val cloner =
                AnonymousClassCloner(request.reifiedParameters, kTypes.toSet(), request.inputClassBytes, request.access)
            val own = "${request.hostOwner}\$"
            val reason = scan.singletonReads
                .firstOrNull { it.startsWith(own) && cloner.needsClone(it) }
                ?.let { "the host reads the singleton $it, which carries reified markers" }
                ?: scan.instantiated
                    .filter { it.startsWith(own) && cloner.needsClone(it) }
                    .firstOrNull { !cloner.clone(it) }
                    ?.let { cloner.rejected ?: "the class $it cannot be cloned" }
            return cloner to reason
        }

        /** The parameters a `$default` bridge takes after its continuation: the mask and the marker. */
        private fun trailingOf(request: Request): Int = if (request.hostName.endsWith(DEFAULT_SUFFIX)) 2 else 0

        /**
         * The classes the host instantiates that capture a reified type in their generic superclass, with the index of
         * that type among the reified parameters.
         */
        private fun capturedOf(request: Request, scan: HostScan): List<KotlincCoroutineTransformer.CapturedClass> {
            val own = "${request.hostOwner}\$"
            return scan.instantiated.filter { it.startsWith(own) }.mapNotNull { name ->
                val found = request.inputClassBytes(name)?.let(CapturedSuperclass::of) ?: return@mapNotNull null
                val index = request.reifiedParameters.indexOf(found.typeVariable)
                if (index < 0) null else KotlincCoroutineTransformer.CapturedClass(name, index, found.superclass)
            }
        }

        /**
         * The `ClassTag` or `KType` the variant takes for each reified parameter, or, for a parameter a class of [captured]
         * reads back from its generic superclass, the object type it takes instead; null when it takes anything else.
         */
        private fun evidenceTypesOf(
            request: Request,
            captured: List<KotlincCoroutineTransformer.CapturedClass>,
        ): List<JvmInternalName>? {
            val known = mapOf(
                JvmTypes.SCALA_CLASS_TAG_DESCRIPTOR to JvmTypes.SCALA_CLASS_TAG,
                JvmTypes.KTYPE_DESCRIPTOR to JvmTypes.KTYPE,
            )
            val superclasses = captured.groupBy({ it.evidenceIndex }, { it.superclass }).mapValues { it.value.toSet() }
            val types = Type
                .getArgumentTypes(request.variantDescriptor)
                .dropLast(trailingOf(request))
                .takeLast(request.reifiedParameters.size)
                .mapIndexed { index, type ->
                    val capturedBy = superclasses[index]
                    when {
                        capturedBy == null -> known[type.descriptor]

                        capturedBy.size == 1 && type.sort == Type.Sort.OBJECT &&
                            type.internalName == capturedBy.single() ->
                            type.internalName

                        else -> null
                    }
                }
            return if (null in types) null else types.filterNotNull()
        }

        private fun keepsHostParameters(request: Request): Boolean {
            val arguments = Type.getArgumentTypes(request.variantDescriptor)
            val trailing = arguments.takeLast(trailingOf(request))
            val variant = arguments.dropLast(trailing.size).dropLast(request.reifiedParameters.size) + trailing
            return variant.map { it.descriptor } ==
                Type.getArgumentTypes(request.hostDescriptor).map { it.descriptor }
        }

        private fun transform(
            request: Request,
            scan: HostScan,
            evidence: List<JvmInternalName>,
            captured: List<KotlincCoroutineTransformer.CapturedClass>,
            source: CoroutineTransformerSource,
        ): Outcome = when (val availability = source.transformer()) {
            is CoroutineTransformerSource.Availability.Unavailable -> Outcome.Declined(availability.reason)

            is CoroutineTransformerSource.Availability.Available -> {
                val (cloner, refusal) = clonesOf(request, scan, evidence)
                if (refusal != null) return Outcome.Declined(refusal)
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
                        request.receiver?.let { request.hostOwner },
                        scan.hasStatefulSuspension,
                        cloner.originals.map { (clone, original) ->
                            KotlincCoroutineTransformer.ClassClone(original, clone, cloner.carriesKTypes(original))
                        },
                        trailingOf(request),
                        captured,
                    ),
                )
                when (outcome) {
                    is KotlincCoroutineTransformer.Outcome.Refused -> Outcome.Declined(outcome.reason)

                    is KotlincCoroutineTransformer.Outcome.Built ->
                        Outcome.Built(assemble(request, scan, helperName, continuation, outcome, cloner.clones))
                }
            }
        }

        /** The descriptor of the helper: the variant's own, with the instance of a host of another class first. */
        private fun helperDescriptorOf(request: Request): Descriptor = if (request.receiver == null) {
            request.variantDescriptor
        } else {
            Descriptor("(${request.hostOwner.asDescriptor()}${request.variantDescriptor.toString().removePrefix("(")}")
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
            clones: Map<JvmInternalName, ByteArray>,
        ): ReifiedSuspendStateMachine {
            val access = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC
            val isStatic = scan.isStatic || request.receiver != null
            val helper = Method(
                helperName,
                helperDescriptorOf(request),
                if (isStatic) access or AccessFlag.STATIC else access,
                replayOf(built.helperClass, helperName),
            )
            val continuations = built.continuationClass?.let { mapOf(continuation to it) }.orEmpty()
            return ReifiedSuspendStateMachine(
                helper,
                { visitor -> forward(visitor, request, isStatic, helperName, helper.descriptor) },
                continuations + clones,
            )
        }

        private fun forward(
            visitor: MethodVisitor,
            request: Request,
            isStatic: Boolean,
            helperName: NonEmptyString,
            helperDescriptor: Descriptor,
        ) {
            val signature = Type.getMethodType(request.variantDescriptor)
            val receiver = request.receiver
            if (receiver != null) {
                receiver(visitor)
            } else if (!isStatic) {
                visitor.visitVarInsn(Opcode.ALOAD, 0)
            }
            var slot = 1
            for (argument in signature.argumentTypes) {
                visitor.visitVarInsn(argument.getOpcode(Opcode.ILOAD), slot)
                slot += argument.size
            }
            visitor.visitMethodInsn(
                if (isStatic) Opcode.INVOKESTATIC else Opcode.INVOKEVIRTUAL,
                request.variantOwner,
                helperName,
                helperDescriptor,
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
