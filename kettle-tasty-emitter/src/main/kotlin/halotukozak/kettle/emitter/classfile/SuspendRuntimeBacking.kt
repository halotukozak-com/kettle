package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Label

/**
 * Suspend-specific real-host descriptor verification for [RuntimeBackingSpec.SuspendForward.suspendForwarders]
 * ([RuntimeBackingSpec.SuspendForward]) -- modeled directly on
 * [DefaultForwarderRuntimeBacking.verify]'s shape (the same DESCRIPTOR SAFETY RULE every runtime-backing
 * file in this package follows: never trust a computed descriptor over the real class file).
 *
 * A real measurement found [ModuleFacadeRuntimeBacking]'s existing `loadArgs`/`INVOKESTATIC`/
 * `INVOKEVIRTUAL` body-emission shape already correct for a suspend forwarder -- a suspend function's real
 * ABI is just one extra trailing reference parameter (`Continuation`) and an `Object` return, both already
 * carried in [RuntimeBackingSpec.Forwarder.descriptor]/[RuntimeBackingSpec.Forwarder.hostDescriptor] by
 * [halotukozak.kettle.emitter.VarargOverloadDisambiguation.descriptorsOf]'s suspend-aware branch. This file's ONLY job is a
 * suspend-specific, separately-prefixed resolve step, so a suspend forwarder's real mismatch is diagnosed as
 * such in a build log ("fails loud, a located skip") rather than folded anonymously into an ordinary
 * forwarder's own generic skip reason.
 */
internal object SuspendRuntimeBacking {
    private val COROUTINE_SUSPENDED_OWNER = JvmInternalName("kotlin/coroutines/intrinsics/IntrinsicsKt")
    private val GET_COROUTINE_SUSPENDED = NES("getCOROUTINE_SUSPENDED")
    private val GET_COROUTINE_SUSPENDED_DESCRIPTOR = Descriptor("()Ljava/lang/Object;")
    private val BOX_IMPL = NES("box-impl")
    private val OBJECT_DESCRIPTOR = Descriptor("Ljava/lang/Object;")

    /**
     * Returns the host call's result on the stack from a suspend forwarder whose function returns a value
     * class over a reference type: `COROUTINE_SUSPENDED` and an already boxed value are returned unchanged,
     * a `null` of a nullable return is returned as the absent value, and any other bare underlying value is
     * boxed with the value class's real `box-impl`.
     */
    fun MethodVisitor.emitBoxedValueClassReturn(boxed: RuntimeBackingSpec.BoxedReturn) {
        val notSuspended = Label()
        val bare = Label()
        val present = Label()
        visitInsn(Opcode.DUP)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            COROUTINE_SUSPENDED_OWNER,
            GET_COROUTINE_SUSPENDED,
            GET_COROUTINE_SUSPENDED_DESCRIPTOR,
            false,
        )
        visitJumpInsn(Opcode.IF_ACMPNE, notSuspended)
        visitInsn(Opcode.ARETURN)
        visitLabel(notSuspended)
        visitInsn(Opcode.DUP)
        visitTypeInsn(Opcode.INSTANCEOF, boxed.boxInternalName)
        visitJumpInsn(Opcode.IFEQ, bare)
        visitInsn(Opcode.ARETURN)
        visitLabel(bare)
        if (boxed.nullableReturn) {
            visitInsn(Opcode.DUP)
            visitJumpInsn(Opcode.IFNONNULL, present)
            visitInsn(Opcode.ARETURN)
            visitLabel(present)
        }
        val root = Type.getType(boxed.rootDescriptor)
        if (root.descriptor != OBJECT_DESCRIPTOR) {
            visitTypeInsn(Opcode.CHECKCAST, root)
        }
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            boxed.boxInternalName,
            BOX_IMPL,
            Descriptor("(${boxed.rootDescriptor})L${boxed.boxInternalName};"),
            false,
        )
        visitInsn(Opcode.ARETURN)
    }

    /**
     * Resolves [forwarder]'s real host method on [hostClassBytes] and returns its real JVM name: the declared
     * name when it exists (always for [RuntimeBackingSpec.HostNameResolution.EXACT], and for a mangled forwarder
     * whose metadata already carries the real mangled name), otherwise the single `<name>-<hash>` method whose
     * erased descriptor matches for [RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED] (the hash is
     * never computed, the real class file is searched, exactly like an ordinary forwarder). Skipped with a
     * "kettle: suspend forwarder ..."-prefixed reason when the host, the member, or its `ACC_STATIC`-ness does
     * not match -- never a crash, never bytecode that lies.
     */
    fun resolve(forwarder: RuntimeBackingSpec.Forwarder, hostClassBytes: ByteArray?): BackingResult<NonEmptyString> {
        if (hostClassBytes == null) {
            return BackingResult.Skipped(
                "kettle: suspend forwarder ${forwarder.name} targets ${forwarder.hostInternalName}, " +
                    "which has no compiled class file; skipped",
            )
        }
        val table = ClassMemberTable.read(hostClassBytes)
        val hostName = forwarder.hostName
        val exactKey = NES("$hostName${forwarder.hostDescriptor}")
        val effectiveName = when {
            forwarder.hostNameResolution == RuntimeBackingSpec.HostNameResolution.EXACT ||
                exactKey in table.methods -> {
                hostName
            }

            else -> {
                val candidates = table.mangledCandidates(
                    forwarder.name,
                    forwarder.hostDescriptor,
                    forwarder.hostIsStatic,
                )
                if (candidates.size != 1) {
                    return BackingResult.Skipped(
                        "kettle: suspend forwarder ${forwarder.name} on ${forwarder.hostInternalName}: expected " +
                            "exactly one name-mangled method matching '${forwarder.name}-*" +
                            "${forwarder.hostDescriptor}', " +
                            "found ${candidates.size}: $candidates; skipped",
                    )
                }
                candidates.single()
            }
        }
        val key = NES("$effectiveName${forwarder.hostDescriptor}")
        val resolvedStatic = table.methods[key] ?: return BackingResult.Skipped(
            "kettle: suspend forwarder expected ${forwarder.hostInternalName}.$key, but that host " +
                "declares no such member (a real suspend forwarder's descriptor must match the " +
                "post-lowering compiled shape exactly, trailing Continuation included); skipped",
        )
        if (resolvedStatic != forwarder.hostIsStatic) {
            return BackingResult.Skipped(
                "kettle: suspend forwarder expected ${forwarder.hostInternalName}.$key to be " +
                    "${if (forwarder.hostIsStatic) "static" else "an instance method"}, but it is " +
                    "${if (resolvedStatic) "static" else "an instance method"}; skipped",
            )
        }
        return BackingResult.Backed(effectiveName)
    }
}
