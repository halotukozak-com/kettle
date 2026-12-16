package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.JvmInternalName

/**
 * What one `*RuntimeBacking` file's own `apply` produced: either the augmented bytecode ([Backed], whose
 * payload shape is specific to that backing kind) or a [Skipped] reason, safe to print in a build log.
 */
internal sealed interface BackingResult<out T> {
    public data class Backed<out T>(val value: T) : BackingResult<T>

    public data class Skipped(val reason: String) : BackingResult<Nothing>
}

/**
 * The shared [BackingResult.Backed] payload for every `*RuntimeBacking` that augments a root class outright
 * and only tracks per-member skips alongside it -- a finer-grained thing than [BackingResult.Skipped], which
 * covers the whole backing being skipped, not individual members within one that still applied.
 * [OperatorAliasRuntimeBacking], [DefaultForwarderRuntimeBacking], [CtorDefaultForwarderRuntimeBacking],
 * [ValueClassMemberBridgeRuntimeBacking], [ValueClassErasureBridgeRuntimeBacking], and
 * [DirectBoxBridgeRuntimeBacking] all return `BackingResult<RootBytesWithSkips>`.
 */
internal class RootBytesWithSkips(
    internal val rootBytes: ByteArray,
    public val skipped: List<String>,
    /** New class files the augmented root depends on. */
    internal val companions: Map<JvmInternalName, ByteArray> = emptyMap(),
)
