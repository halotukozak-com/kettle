package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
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
            val host = NES("${forwarder.hostName}${forwarder.hostDescriptor}")
            if (ClassMemberTable.read(rootBytes).methods[host] != false) {
                refuse(
                    forwarder.hostName,
                    "kettle: ${spec.rootInternalName} declares no instance method $host; skipped",
                )
                return
            }
            val ops = rewrite(
                forwarder.name,
                forwarder.hostName,
                forwarder.hostDescriptor,
                forwarder.reifiedClassParams,
                forwarder.reifiedKTypeParams,
            ) ?: return
            val returnType = Type.getReturnType(forwarder.descriptor)
            methods += Added(forwarder.name, forwarder.descriptor, AccessFlag.PUBLIC) {
                for (op in ops) op(this)
                visitInsn(returnType.getOpcode(Opcode.IRETURN))
            }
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

        /** The rewritten instructions of [hostName], or null after recording why it cannot be replayed. */
        private fun rewrite(
            name: NonEmptyString,
            hostName: NonEmptyString,
            hostDescriptor: Descriptor,
            reified: List<NonEmptyString>,
            kTypes: List<NonEmptyString>,
            reportedHost: NonEmptyString = hostName,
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
            )
            return when (result) {
                is ReifiedClassVariantRewriter.Result.Skip -> {
                    refuse(reportedHost, result.reason)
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
    ): Result = Application(spec, rootClassBytes, hostClassBytes, externalClassBytes).run()
}
