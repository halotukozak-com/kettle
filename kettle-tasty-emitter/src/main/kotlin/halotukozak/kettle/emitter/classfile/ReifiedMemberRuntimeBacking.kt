package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.coroutines.CoroutineTransformerSource
import halotukozak.kettle.emitter.coroutines.ReifiedSuspendStateMachine
import halotukozak.kettle.emitter.coroutines.asReasonSuffix
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Runtime backing for a class's own `reified` members. The body of the member is rewritten to take the evidence
 * parameters and added to the class itself, next to the original, so it keeps its `this` and its access to the
 * class's private members. A member whose body cannot be replayed is reported as refused.
 */
internal object ReifiedMemberRuntimeBacking {
    data class Result(
        val rootBytes: ByteArray,
        val skipped: List<String>,
        val refused: List<RuntimeBackingPass.RefusedReifiedHost>,
        val extraClasses: Map<JvmInternalName, ByteArray>,
    )

    private class Added(
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val access: AccessFlag,
        val body: MethodVisitor.() -> Unit,
    )

    private class Application(
        private val spec: RuntimeBackingSpec.ReifiedMemberRoot,
        private val rootBytes: ByteArray,
        private val hostClassBytes: (JvmInternalName) -> ByteArray?,
        private val externalClassBytes: (JvmInternalName) -> ByteArray?,
        private val transformers: CoroutineTransformerSource,
    ) {
        private val skipped = mutableListOf<String>()
        private val refused = mutableListOf<RuntimeBackingPass.RefusedReifiedHost>()
        private val extraClasses = mutableMapOf<JvmInternalName, ByteArray>()
        private val methods = mutableListOf<Added>()

        fun run(): Result {
            for (forwarder in spec.forwarders) member(forwarder)
            val bridges = mutableSetOf<Pair<NonEmptyString, Descriptor>>()
            for (forwarder in spec.defaultForwarders) defaultOverload(forwarder, bridges)
            val augmented = ClassFileEditor.augment(rootBytes) {
                for (added in methods) method(added.name, added.descriptor, added.access, added.body)
            }
            return Result(augmented, skipped, refused, extraClasses)
        }

        private fun member(forwarder: RuntimeBackingSpec.Forwarder) {
            val table = ClassMemberTable.read(rootBytes)
            val hostName = resolveHostName(table, forwarder) ?: return
            val stateMachine = stateMachineOf(forwarder, hostName)
            if (stateMachine is ReifiedSuspendStateMachine.Outcome.Built) {
                add(forwarder, stateMachine.machine)
                return
            }
            val ops = rewrite(
                forwarder.name,
                hostName,
                forwarder.hostDescriptor,
                forwarder.reifiedClassParams,
                forwarder.reifiedKTypeParams,
                suspendVariant = suspendVariantOf(forwarder),
                transformerDeclined = (stateMachine as? ReifiedSuspendStateMachine.Outcome.Declined)?.reason,
            ) ?: return
            val returnType = Type.getReturnType(forwarder.descriptor)
            methods += Added(forwarder.name, forwarder.descriptor, AccessFlag.PUBLIC) {
                for (op in ops) op(this)
                visitInsn(returnType.getOpcode(Opcode.IRETURN))
            }
        }

        private fun stateMachineOf(
            forwarder: RuntimeBackingSpec.Forwarder,
            hostName: NonEmptyString,
        ): ReifiedSuspendStateMachine.Outcome? {
            if (suspendVariantOf(forwarder) == null) return null
            return ReifiedSuspendStateMachine.build(
                ReifiedSuspendStateMachine.Request(
                    hostBytes = rootBytes,
                    hostOwner = spec.rootInternalName,
                    hostName = hostName,
                    hostDescriptor = forwarder.hostDescriptor,
                    variantOwner = spec.rootInternalName,
                    variantName = forwarder.name,
                    variantDescriptor = forwarder.descriptor,
                    reifiedParameters = forwarder.reifiedClassParams,
                    access = ClassAccess { hostClassBytes(it) ?: externalClassBytes(it) },
                    inputClassBytes = hostClassBytes,
                ),
                transformers,
            )
        }

        private fun add(forwarder: RuntimeBackingSpec.Forwarder, machine: ReifiedSuspendStateMachine) {
            val helper = machine.helper
            methods += Added(helper.name, helper.descriptor, helper.access) { helper.body(this) }
            methods += Added(forwarder.name, forwarder.descriptor, AccessFlag.PUBLIC) { machine.variantBody(this) }
            extraClasses.putAll(machine.extraClasses)
        }

        private fun suspendVariantOf(
            forwarder: RuntimeBackingSpec.Forwarder,
        ): ReifiedClassVariantRewriter.SuspendVariant? {
            val suspends = Type.getArgumentTypes(forwarder.descriptor).any {
                it.descriptor == JvmTypes.CONTINUATION_DESCRIPTOR
            }
            return if (suspends) {
                ReifiedClassVariantRewriter.SuspendVariant(
                    spec.rootInternalName,
                    forwarder.name,
                    forwarder.descriptor,
                    storesReceiver = true,
                )
            } else {
                null
            }
        }

        /** The real name of the instance method [forwarder] replays, or null after recording why none matches. */
        private fun resolveHostName(table: ClassMemberTable, forwarder: RuntimeBackingSpec.Forwarder): NonEmptyString? {
            val declared = when (forwarder.hostNameResolution) {
                RuntimeBackingSpec.HostNameResolution.EXACT ->
                    listOf(forwarder.hostName).filter { table.methods[NES("$it${forwarder.hostDescriptor}")] == false }

                RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED ->
                    table.mangledCandidates(forwarder.hostName, forwarder.hostDescriptor, static = false)
            }
            if (declared.size != 1) {
                refuse(
                    forwarder.hostName,
                    "kettle: ${spec.rootInternalName} declares ${declared.size} instance methods matching " +
                        "${forwarder.hostName}${forwarder.hostDescriptor}; skipped",
                )
            }
            return declared.singleOrNull()
        }

        private fun defaultOverload(
            declared: RuntimeBackingSpec.DefaultForwarder,
            bridges: MutableSet<Pair<NonEmptyString, Descriptor>>,
        ) {
            val forwarder = DefaultForwarderRuntimeBacking.resolve(declared, rootBytes)
            val reason = DefaultForwarderRuntimeBacking.verify(forwarder, rootBytes)
            if (reason != null) {
                refuse(forwarder.hostName, reason)
                return
            }
            val bridge = NES("${forwarder.hostName}\$default")
            val bridgeDescriptor = DefaultForwarderRuntimeBacking.reifiedBridgeDescriptor(forwarder)
            if (bridge to bridgeDescriptor !in bridges) {
                val machine = bridgeStateMachineOf(forwarder, bridge, bridgeDescriptor)
                if (machine is ReifiedSuspendStateMachine.Outcome.Built) {
                    val helper = machine.machine.helper
                    methods += Added(helper.name, helper.descriptor, helper.access) { helper.body(this) }
                    methods += Added(bridge, bridgeDescriptor, AccessFlag.PUBLIC or AccessFlag.SYNTHETIC) {
                        machine.machine.variantBody(this)
                    }
                    extraClasses.putAll(machine.machine.extraClasses)
                    bridges += bridge to bridgeDescriptor
                    methods += Added(forwarder.name, forwarder.descriptor, AccessFlag.PUBLIC) {
                        emitBody(forwarder, reifiedBridgeOwner = spec.rootInternalName)
                    }
                    return
                }
                val ops = rewrite(
                    forwarder.name,
                    bridge,
                    forwarder.defaultMethodDescriptor,
                    forwarder.reifiedClassParams,
                    forwarder.reifiedKTypeParams,
                    reportedHost = forwarder.hostName,
                ) ?: return
                bridges += bridge to bridgeDescriptor
                val returnType = Type.getReturnType(bridgeDescriptor)
                methods += Added(bridge, bridgeDescriptor, AccessFlag.PUBLIC or AccessFlag.SYNTHETIC) {
                    for (op in ops) op(this)
                    visitInsn(returnType.getOpcode(Opcode.IRETURN))
                }
            }
            methods += Added(forwarder.name, forwarder.descriptor, AccessFlag.PUBLIC) {
                emitBody(forwarder, reifiedBridgeOwner = spec.rootInternalName)
            }
        }

        private fun bridgeStateMachineOf(
            forwarder: RuntimeBackingSpec.DefaultForwarder,
            bridge: NonEmptyString,
            bridgeDescriptor: Descriptor,
        ): ReifiedSuspendStateMachine.Outcome? {
            if (!forwarder.defaultMethodDescriptor.takesContinuation()) return null
            return ReifiedSuspendStateMachine.build(
                ReifiedSuspendStateMachine.Request(
                    hostBytes = rootBytes,
                    hostOwner = spec.rootInternalName,
                    hostName = bridge,
                    hostDescriptor = forwarder.defaultMethodDescriptor,
                    variantOwner = spec.rootInternalName,
                    variantName = bridge,
                    variantDescriptor = bridgeDescriptor,
                    reifiedParameters = forwarder.reifiedClassParams,
                    access = ClassAccess { hostClassBytes(it) ?: externalClassBytes(it) },
                    inputClassBytes = hostClassBytes,
                ),
                transformers,
            )
        }

        private fun Descriptor.takesContinuation(): Boolean =
            Type.getArgumentTypes(this).any { it.descriptor == JvmTypes.CONTINUATION_DESCRIPTOR }

        /** The rewritten instructions of [hostName], or null after recording why it cannot be replayed. */
        private fun rewrite(
            name: NonEmptyString,
            hostName: NonEmptyString,
            hostDescriptor: Descriptor,
            reified: List<NonEmptyString>,
            kTypes: List<NonEmptyString>,
            reportedHost: NonEmptyString = hostName,
            suspendVariant: ReifiedClassVariantRewriter.SuspendVariant? = null,
            transformerDeclined: String? = null,
        ): List<(MethodVisitor) -> Unit>? {
            val result = ReifiedClassVariantRewriter.rewrite(
                rootBytes,
                hostName,
                hostDescriptor,
                reified,
                hostClassBytes,
                externalClassBytes,
                kTypes.toSet(),
                hostInstance = { it.visitVarInsn(Opcode.ALOAD, 0) },
                suspendVariant = suspendVariant,
            )
            return when (result) {
                is ReifiedClassVariantRewriter.Result.Skip -> {
                    refuse(reportedHost, result.reason + transformerDeclined.asReasonSuffix())
                    null
                }

                is ReifiedClassVariantRewriter.Result.Ok -> {
                    val mismatch = ModuleFacadeRuntimeBacking.kTypeMismatch(result, kTypes, name)
                    if (mismatch != null) {
                        refuse(reportedHost, mismatch)
                        null
                    } else {
                        extraClasses.putAll(result.extraClasses)
                        result.ops
                    }
                }
            }
        }

        private fun refuse(hostName: NonEmptyString, reason: String) {
            skipped += reason
            refused += RuntimeBackingPass.RefusedReifiedHost(
                spec.rootInternalName,
                hostName,
                reason,
                spec.rootInternalName,
            )
        }
    }

    fun apply(
        spec: RuntimeBackingSpec.ReifiedMemberRoot,
        rootClassBytes: ByteArray,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        externalClassBytes: (JvmInternalName) -> ByteArray?,
        transformers: CoroutineTransformerSource = CoroutineTransformerSource(),
    ): Result = Application(spec, rootClassBytes, hostClassBytes, externalClassBytes, transformers).run()
}
