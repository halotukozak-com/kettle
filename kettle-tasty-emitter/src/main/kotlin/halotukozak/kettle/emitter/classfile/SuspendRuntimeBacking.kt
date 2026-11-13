package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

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
