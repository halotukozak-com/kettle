package halotukozak.kettle.emitter.coroutines

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Handle
import org.objectweb.asm.Label

/**
 * What the coroutine transformer needs to know about a compiled suspend host before it is given the body: whether some
 * suspension point is not a tail call (only those need a state machine), and what the body reaches, so that a body moved
 * to another class can be checked against what that class may access.
 */
internal class HostScan private constructor(
    val isStatic: Boolean,
    val hasStatefulSuspension: Boolean,
    val hasSuspension: Boolean,
    val instantiated: Set<JvmInternalName>,
    val singletonReads: Set<JvmInternalName>,
    private val members: Set<Member>,
    private val types: Set<JvmInternalName>,
    private val hasForeignDynamicCall: Boolean,
) {
    private data class Member(
        val owner: JvmInternalName,
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val isField: Boolean,
    )

    /** Why the body cannot move to another class, or null when everything it reaches is public or trusted. */
    fun inaccessibleReason(access: ClassAccess): String? {
        val type = types.firstOrNull { !access.isTrusted(it) && !access.isPublicClass(it) }
        val member = members.firstOrNull {
            !access.isTrusted(it.owner) && !access.isPublicMember(it.owner, it.name, it.descriptor, it.isField)
        }
        return when {
            hasForeignDynamicCall -> "the host body holds an invokedynamic other than a string concatenation"
            type != null -> "the host body uses the class $type, which another class cannot reach"
            member != null -> "the host body uses the member ${member.owner}.${member.name}, which is not public"
            else -> null
        }
    }

    /**
     * A suspension inside a `try` range is never a plain tail call: the callee may resume the host with an exception,
     * which only a state machine can route to the handler.
     */
    private class ProtectedRange(val start: Label, val end: Label) {
        var isOpen = false
    }

    private enum class Step { INT_ONE, MARK, RETURN, SUSPEND_CALL, OTHER }

    private class Scanner(private val isStatic: Boolean, private val onEnd: (HostScan) -> Unit) :
        MethodVisitor(APIVersion.ASM9) {
        private val members = mutableSetOf<Member>()
        private val types = mutableSetOf<JvmInternalName>()
        private val instantiated = mutableSetOf<JvmInternalName>()
        private val singletonReads = mutableSetOf<JvmInternalName>()
        private var hasStatefulSuspension = false
        private var hasSuspension = false
        private val protectedRanges = mutableListOf<ProtectedRange>()
        private var hasForeignDynamicCall = false
        private var awaiting: Step? = null
        private var markerKindPending = false
        private var beforeSuspendMarked = false

        override fun visitInsn(opcode: Opcode) {
            advance(
                when (opcode) {
                    Opcode.ICONST_1 -> Step.INT_ONE
                    Opcode.ARETURN -> Step.RETURN
                    else -> Step.OTHER
                },
            )
            markerKindPending = opcode == Opcode.ICONST_0 || opcode == Opcode.ICONST_3
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            members += Member(owner, name, descriptor, isField = false)
            val isMark = owner == JvmTypes.INLINE_MARKER && name == MARK
            val isSuspension = descriptor.toString().endsWith(JvmTypes.SUSPEND_DESCRIPTOR_TAIL) ||
                (!isMark && beforeSuspendMarked)
            beforeSuspendMarked = isMark && (markerKindPending || beforeSuspendMarked)
            if (isSuspension) {
                hasSuspension = true
                if (protectedRanges.any { it.isOpen }) hasStatefulSuspension = true
            }
            advance(
                when {
                    isSuspension -> Step.SUSPEND_CALL
                    isMark -> Step.MARK
                    else -> Step.OTHER
                },
            )
        }

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor
        ) {
            members += Member(owner, name, descriptor, isField = true)
            if (opcode == Opcode.GETSTATIC && name == JvmNames.INSTANCE) singletonReads += owner
            advance(Step.OTHER)
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
            types += typeName
            if (opcode == Opcode.NEW) instantiated += typeName
            advance(Step.OTHER)
        }

        override fun visitLdcInsn(value: Any?) {
            (value as? org.objectweb.asm.Type)?.let { types += JvmInternalName(it.internalName) }
            advance(Step.OTHER)
        }

        override fun visitInvokeDynamicInsn(
            name: NonEmptyString,
            descriptor: Descriptor,
            bootstrapMethodHandle: Handle?,
            vararg bootstrapMethodArguments: Any?,
        ) {
            if (bootstrapMethodHandle?.owner != JvmTypes.STRING_CONCAT_FACTORY.toString()) hasForeignDynamicCall = true
            advance(Step.OTHER)
        }

        override fun visitTryCatchBlock(
            start: Label,
            end: Label,
            handler: Label,
            type: Type
        ) {
            types += type.internalName
            protectedRanges += ProtectedRange(start, end)
        }

        override fun visitLabel(label: Label) {
            for (range in protectedRanges) {
                if (range.start == label) range.isOpen = true
                if (range.end == label) range.isOpen = false
            }
        }

        override fun visitEnd() = onEnd(
            HostScan(
                isStatic,
                hasStatefulSuspension,
                hasSuspension,
                instantiated,
                singletonReads,
                members,
                types,
                hasForeignDynamicCall,
            ),
        )

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) = advance(Step.OTHER)

        override fun visitIntInsn(opcode: Opcode, operand: Int) = advance(Step.OTHER)

        override fun visitJumpInsn(opcode: Opcode, label: Label) = advance(Step.OTHER)

        override fun visitIincInsn(varIndex: Int, increment: Int) = advance(Step.OTHER)

        override fun visitTableSwitchInsn(
            min: Int,
            max: Int,
            dflt: Label,
            vararg labels: Label
        ) = advance(Step.OTHER)

        override fun visitLookupSwitchInsn(
            dflt: Label,
            keys: IntArray?,
            labels: Array<Label>?
        ) = advance(Step.OTHER)

        override fun visitMultiANewArrayInsn(descriptor: Descriptor, numDimensions: Int) = advance(Step.OTHER)

        /**
         * A suspension is a tail call when `iconst_1; InlineMarker.mark(1)` and then `areturn` follow it: the callee
         * then resumes the host's own caller and the host needs no state of its own.
         */
        private fun advance(step: Step) {
            markerKindPending = false
            val expected = awaiting
            if (expected != null && step != expected) hasStatefulSuspension = true
            awaiting = when {
                step == Step.SUSPEND_CALL -> Step.INT_ONE
                expected == Step.INT_ONE && step == Step.INT_ONE -> Step.MARK
                expected == Step.MARK && step == Step.MARK -> Step.RETURN
                else -> null
            }
        }
    }

    companion {
        private val MARK = NES("mark")

        /** The scan of the method [hostName]`[hostDescriptor]` of [classBytes], or null when the class declares none. */
        fun of(
            classBytes: ByteArray,
            hostName: NonEmptyString,
            hostDescriptor: Descriptor
        ): HostScan? {
            var scan: HostScan? = null
            ClassReader(classBytes).accept(
                object : ClassVisitor(APIVersion.ASM9) {
                    override fun visitMethod(
                        access: AccessFlag,
                        name: NonEmptyString,
                        descriptor: Descriptor,
                        signature: String?,
                        exceptions: List<NonEmptyString>,
                    ): MethodVisitor? = if (name == hostName && descriptor == hostDescriptor) {
                        Scanner(access.isStatic) { scan = it }
                    } else {
                        null
                    }
                },
                ParsingOptions.SKIP_FRAMES or ParsingOptions.SKIP_DEBUG,
            )
            return scan
        }
    }
}
