package dev.kettle.emitter.classfile

import dev.kettle.util.abort
import dev.kettle.util.assume
import dev.kettle.util.reason
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * Suspend-specific real-host descriptor verification for [RuntimeBackingSpec.suspendForwarders]
 * ([RuntimeBackingKind.SUSPEND_FORWARD]) -- modeled directly on
 * [DefaultForwarderRuntimeBacking.verify]'s shape (the same DESCRIPTOR SAFETY RULE every runtime-backing
 * file in this package follows: never trust a computed descriptor over the real class file).
 *
 * 51-03's own measurement found [ModuleFacadeRuntimeBacking]'s existing `loadArgs`/`INVOKESTATIC`/
 * `INVOKEVIRTUAL` body-emission shape already correct for a suspend forwarder -- a suspend function's real
 * ABI is just one extra trailing reference parameter (`Continuation`) and an `Object` return, both already
 * carried in [RuntimeBackingSpec.Forwarder.descriptor]/[RuntimeBackingSpec.Forwarder.hostDescriptor] by
 * [VarargOverloadDisambiguation.descriptorsOf]'s suspend-aware branch (51-01). This file's ONLY job is a
 * suspend-specific, separately-prefixed verify step, so a suspend forwarder's real mismatch is diagnosed as
 * such in a build log (SC2's "fails loud, a located skip") rather than folded anonymously into an ordinary
 * forwarder's own generic skip reason.
 */
internal object SuspendRuntimeBacking {
    /** name+descriptor -> true when declared `ACC_STATIC`, read without visiting any code -- the same
     *  idiom [ModuleFacadeRuntimeBacking]/[DefaultForwarderRuntimeBacking] already use. A deliberate,
     *  documented duplicate, not a visibility widening. */
    private fun readMembers(classBytes: ByteArray): Map<String, Boolean> {
        val members = mutableMapOf<String, Boolean>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    members["$name$descriptor"] = access and Opcodes.ACC_STATIC != 0
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? = null
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return members
    }

    /**
     * Verifies [forwarder]'s real host method genuinely exists on [hostClassBytes] under
     * [RuntimeBackingSpec.Forwarder.hostName]/[RuntimeBackingSpec.Forwarder.hostDescriptor] with the expected
     * `ACC_STATIC`-ness. Returns a human-readable, "kettle: suspend forwarder ..."-prefixed skip reason, or
     * null when it is safe to emit -- never a crash, never bytecode that lies.
     *
     * Handles the [RuntimeBackingSpec.HostNameResolution.EXACT] shape only (the one 51-03 measured and
     * tests): a suspend member combined with a value-class name-mangled host is untested this phase and would
     * simply fail this EXACT lookup, SKIPPED with a reason -- never silently mis-resolved.
     */
    fun verify(forwarder: RuntimeBackingSpec.Forwarder, hostClassBytes: ByteArray?): String? = reason {
        assume(hostClassBytes != null) {
            "kettle: suspend forwarder ${forwarder.name} targets ${forwarder.hostInternalName}, " +
                "which has no compiled class file; skipped"
        }
        val key = "${forwarder.hostName}${forwarder.hostDescriptor}"
        when (val resolvedStatic = readMembers(hostClassBytes)[key]) {
            null -> {
                abort {
                    "kettle: suspend forwarder expected ${forwarder.hostInternalName}.$key, but that host " +
                        "declares no such member (a real suspend forwarder's descriptor must match the " +
                        "post-lowering compiled shape exactly, trailing Continuation included); skipped"
                }
            }

            else -> {
                assume(resolvedStatic == forwarder.hostIsStatic) {
                    "kettle: suspend forwarder expected ${forwarder.hostInternalName}.$key to be " +
                        "${if (forwarder.hostIsStatic) "static" else "an instance method"}, but it is " +
                        "${if (resolvedStatic) "static" else "an instance method"}; skipped"
                }
            }
        }
    }
}
