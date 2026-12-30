@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.HostNameResolution
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.replace
import halotukozak.kettle.util.toDescriptor
import halotukozak.kettle.util.toNonEmpty

/**
 * Low-level `.kettle-backing` sidecar text-format constants and the [Forwarder]-line read/write helpers
 * used only by [RuntimeBackingSpec.render]/[RuntimeBackingSpec.parse] (which stay in that class's own
 * companion object -- their public, qualified call sites, `RuntimeBackingSpec.render(...)`/
 * `RuntimeBackingSpec.parse(...)`, are relied on throughout production code and tests, so moving them
 * would ripple through every caller). Everything in this file is `internal`: used only from
 * `RuntimeBackingSpec.kt`'s `render`/`parse`, never outside this module.
 */
internal const val FORMAT_HEADER: String = "kettle-backing 1"

internal const val KIND_CASE = "case"
internal const val KIND_ENUM = "enum"
internal const val KIND_PLAIN = "plain"
internal const val KIND_FACADE = "facade"
internal const val KIND_DEFAULT_FORWARD = "default_forward"
internal const val KIND_OPERATOR_ALIAS = "operator_alias"
internal const val KIND_CTOR_DEFAULT_FORWARD = "ctor_default_forward"
internal const val KIND_SUSPEND_FORWARD = "suspend_forward"
internal const val KIND_VALUE_CLASS = "value_class"
internal const val KIND_DIRECT_BOX_BRIDGE = "direct_box_bridge"
internal const val KIND_VALUE_CLASS_MEMBER_BRIDGE = "value_class_member_bridge"
internal const val KIND_VALUE_CLASS_ERASURE_BRIDGE = "value_class_erasure_bridge"
internal const val KIND_ERASURE_OVERLOAD = "erasure_overload"
internal const val KIND_REIFIED_MEMBER = "reified_member"
internal const val KIND_USING_LAST = "using_last"
internal const val KIND_INTERFACE_STATIC_FORWARDERS = "interface_static_forwarders"
internal const val KIND_COMPANION_CREATORS = "companion_creators"

internal val HOST_STATIC = NES("static")
internal val HOST_INSTANCE = NES("instance")

/** The optional trailing `forwarder` sidecar token — see [Forwarder.hostNameResolution]. */
internal val FORWARDER_MANGLED = NES("mangled")

/** The optional `forwarder` sidecar token introducing the `hostDescriptor`/`varargElementInternalName`
 *  pair — see [Forwarder.hostDescriptor]. */
internal val FORWARDER_VARARG = NES("vararg")

/** The optional `forwarder` sidecar token introducing a bare `hostDescriptor` for a divergence the
 *  `vararg`/`directbridge` tokens do not already carry one for — e.g. a `Nothing`/`Void` erasure split
 *  with no vararg and no suspend direct-bridge on the same forwarder. Without this token, [parseForwarder]
 *  has no way to recover [Forwarder.hostDescriptor] and silently defaults it back to `descriptor`, which is
 *  exactly the gap a real end-to-end derivation found: the IR/metadata pipelines round-trip every
 *  [Forwarder] through this sidecar file before [ModuleFacadeRuntimeBacking] ever reads it. */
internal val FORWARDER_HOST_DESC = NES("hostdesc")

/** The optional, always-LAST `forwarder`/`suspendforwarder` sidecar token introducing the
 *  `directBridgeReturn`/`directBridgeParamIndices` pair — see [Forwarder.directBridgeReturn]. Only
 *  ever emitted for a `RuntimeBackingSpec.suspendForwarders` entry in practice (an ordinary
 *  forwarder never sets either field), but shared by [forwarderLine]/[parseForwarder] the same way
 *  every other optional suffix is. */
internal val FORWARDER_DIRECT_BRIDGE = NES("directbridge")

/** The optional `forwarder` sidecar token (immediately before the always-last [BOXED_RETURN]) introducing the comma-joined reified type
 *  parameter names -- see [Forwarder.reifiedClassParams]. */
internal val FORWARDER_REIFIED = NES("reified")

/** The optional `forwarder` sidecar token (right after [FORWARDER_REIFIED]'s pair) introducing the comma-joined
 *  names of the reified parameters whose evidence is a `KType` -- see [Forwarder.reifiedKTypeParams]. */
internal val FORWARDER_KTYPE = NES("ktype")

/** The optional `suspendforwarder` sidecar token (right after [FORWARDER_KTYPE]'s pair) introducing the descriptor
 *  of the overload a reified variant delegates to -- see [Forwarder.reifiedDelegateDescriptor]. */
internal val FORWARDER_DELEGATE = NES("delegate")

/** The optional `suspendforwarder` sidecar token (right after [FORWARDER_DELEGATE]'s pair) marking a host that the IR
 *  showed to delegate to an overload -- see [Forwarder.reifiedDelegatesToOverload]. */
internal val FORWARDER_DELEGATING = NES("delegating")

/** The optional, always-last `forwarder`/`suspendforwarder`/`valueclasserasureforwarder` sidecar token introducing
 *  a [RuntimeBackingSpec.BoxedReturn] as `boxreturn <boxInternalName> <rootDescriptor> <0|1>`. */
internal val BOXED_RETURN = NES("boxreturn")

/** [BOXED_RETURN] and its three values, or the empty string when [boxed] is null. */
internal fun boxedReturnSuffix(boxed: RuntimeBackingSpec.BoxedReturn?): String = if (boxed == null) {
    ""
} else {
    " $BOXED_RETURN ${boxed.boxInternalName} ${boxed.rootDescriptor} ${if (boxed.nullableReturn) 1 else 0}"
}

internal fun NonEmptyString.toInternalName(): JvmInternalName = JvmInternalName(toString())

/** [parts] with the optional trailing [boxedReturnSuffix] split off as [boxedReturn]. */
internal data class SplitBoxedReturn(val boxedReturn: RuntimeBackingSpec.BoxedReturn?, val parts: List<NonEmptyString>)

/** Splits a trailing [boxedReturnSuffix] off [parts]. */
internal fun splitBoxedReturn(parts: List<NonEmptyString>): SplitBoxedReturn {
    val present = parts.size >= 4 && parts[parts.size - 4] == BOXED_RETURN
    return if (present) {
        SplitBoxedReturn(
            RuntimeBackingSpec
                .BoxedReturn(
                    parts[parts.size - 3].toInternalName(),
                    parts[parts.size - 2].toDescriptor(),
                    parts.last() == NES("1"),
                ),
            parts.dropLast(4),
        )
    } else {
        SplitBoxedReturn(null, parts)
    }
}

internal val RECEIVER_NONE = NES("none")
internal val RECEIVER_ALOAD_THIS = NES("this")
internal val RECEIVER_GETSTATIC_INSTANCE = NES("instance")
internal val RECEIVER_GETSTATIC_COMPANION_FIELD = NES("companion")
internal val RECEIVER_LOAD_LEADING_PARAM = NES("leading_param")

/**
 * An optional, tagged, fixed-width trailing group shared by the `defaultforward` and `operatoralias`
 * sidecar lines (e.g. `"companion <outer> <field>"`, `"host <name>"`). [arity] is how many tokens
 * follow the tag itself, so [parseSidecarSuffixes] can scan a line's tail left-to-right without any
 * per-call-site index arithmetic keyed to which combination of suffixes is present.
 */
internal enum class SidecarSuffixTag(val token: NonEmptyString, val arity: Int) {
    COMPANION(NES("companion"), arity = 2),
    HOST(NES("host"), arity = 1),
    SUSPEND(NES("suspend"), arity = 0),
    MANGLED(NES("mangled"), arity = 0),
    UNDERLYING(NES("underlying"), arity = 1),
    BOXED_RETURN(NES("boxreturn"), arity = 3),
    REIFIED(NES("reified"), arity = 1),
    REIFIED_KTYPE(NES("ktype"), arity = 1),
    VALUE_CLASS_ARGS(NES("vcargs"), arity = 1),
    VALUE_CLASS_RETURN(NES("vcreturn"), arity = 0),
    CONTEXT(NES("context"), arity = 1),
    DELEGATE(NES("delegate"), arity = 1),
    DELEGATING(NES("delegating"), arity = 0),
    ;

    companion {
        fun of(token: NonEmptyString, originalLine: String): SidecarSuffixTag =
            entries.firstOrNull { it.token == token }
                ?: throw IllegalArgumentException("malformed sidecar line '$originalLine'")
    }
}

/**
 * Reads every `<tag> <value...>` group in [parts] from index [from] to the end, keyed by
 * [SidecarSuffixTag]. Each tag's own [SidecarSuffixTag.arity] tells the scan where the next tag
 * starts, so callers add or drop suffixes without touching any other suffix's parsing.
 */
internal fun parseSidecarSuffixes(
    parts: List<NonEmptyString>,
    from: Int,
    originalLine: String,
): Map<SidecarSuffixTag, List<NonEmptyString>> = buildMap {
    var i = from
    while (i < parts.size) {
        val tag = SidecarSuffixTag.of(parts[i], originalLine)
        require(i + 1 + tag.arity <= parts.size) { "malformed sidecar line '$originalLine'" }
        put(tag, parts.subList(i + 1, i + 1 + tag.arity))
        i += 1 + tag.arity
    }
}

/**
 * Sidecar lines are split on single spaces, but a Kotlin member name may itself contain a space. A method
 * name is written with `%` as `%25` and a space as `%20`, which [unescapeSidecarName] reverses; every name
 * without either character is written unchanged.
 */
internal fun NonEmptyString.escapeSidecarName(): NonEmptyString = replace("%", "%25").replace(" ", "%20")

internal fun NonEmptyString.unescapeSidecarName(): NonEmptyString = replace("%20", " ").replace("%25", "%")

internal fun forwarderLine(directive: String, forwarder: Forwarder): String {
    val (
        name,
        descriptor,
        hostInternalName,
        hostIsStatic,
        hostName,
        companionOuterInternalName,
        companionFieldName,
        hostNameResolution,
    ) = forwarder
    val companionSuffix = if (companionOuterInternalName != null && companionFieldName != null) {
        " companion $companionOuterInternalName $companionFieldName"
    } else {
        ""
    }
    // An optional " vararg <hostDescriptor> <elementInternalName>" token (after any companion
    // suffix, before mangled) carries the real host's array-shaped descriptor when it diverges
    // from this facade's own Seq-shaped one -- see Forwarder.hostDescriptor.
    val varargSuffix = if (forwarder.varargElementInternalName != null) {
        " $FORWARDER_VARARG ${forwarder.hostDescriptor} ${forwarder.varargElementInternalName}"
    } else {
        ""
    }
    // An optional trailing " mangled" token (always LAST) marks a forwarder whose real host
    // method name must be resolved by a value-class name-mangle .class scan. Absent => EXACT, so
    // every existing sidecar parses unchanged.
    val mangledSuffix = if (hostNameResolution == HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED) {
        " $FORWARDER_MANGLED"
    } else {
        ""
    }
    // An optional, always-LAST " directbridge <hostDescriptor> <0|1> <paramIndices>" token -- a
    // suspend forwarder's own directBridgeReturn/directBridgeParamIndices PLUS its own real
    // (possibly Object-substituted) hostDescriptor, absent for every ordinary forwarder (neither
    // field ever set there) so every existing sidecar parses unchanged. The vararg suffix above
    // already carries its own hostDescriptor for a vararg divergence; this one is needed for a
    // directBridge-only divergence (no vararg at all), and also covers the return-only case (where
    // hostDescriptor happens to equal descriptor already -- rendered anyway, so parsing never has to
    // guess). paramIndices is comma-joined (ascending) with `-` as the empty-set sentinel, the same
    // convention `directboxbridge`'s own paramBridgedIndices already uses below.
    val directBridgeSuffix = if (forwarder.directBridgeReturn || forwarder.directBridgeParamIndices.isNotEmpty()) {
        val paramIndicesText = if (forwarder.directBridgeParamIndices.isEmpty()) {
            "-"
        } else {
            forwarder.directBridgeParamIndices.sorted().joinToString(",")
        }
        " $FORWARDER_DIRECT_BRIDGE ${forwarder.hostDescriptor} ${if (forwarder.directBridgeReturn) 1 else 0} $paramIndicesText"
    } else {
        ""
    }
    // An optional " hostdesc <hostDescriptor>" pair for a divergence neither of the two suffixes above
    // already carries a hostDescriptor for (e.g. a Nothing/Void erasure split with no vararg and no
    // suspend direct-bridge) -- see FORWARDER_HOST_DESC's own KDoc.
    val hostDescSuffix = if (forwarder.varargElementInternalName == null &&
        !(forwarder.directBridgeReturn || forwarder.directBridgeParamIndices.isNotEmpty()) &&
        forwarder.hostDescriptor != descriptor
    ) {
        " $FORWARDER_HOST_DESC ${forwarder.hostDescriptor}"
    } else {
        ""
    }
    val reifiedSuffix = if (forwarder.reifiedClassParams.isNotEmpty()) {
        " $FORWARDER_REIFIED ${forwarder.reifiedClassParams.joinToString(",")}"
    } else {
        ""
    } + if (forwarder.reifiedKTypeParams.isNotEmpty()) {
        " $FORWARDER_KTYPE ${forwarder.reifiedKTypeParams.joinToString(",")}"
    } else {
        ""
    } + if (forwarder.reifiedDelegateDescriptor != null) {
        " $FORWARDER_DELEGATE ${forwarder.reifiedDelegateDescriptor}"
    } else {
        ""
    } + if (forwarder.reifiedDelegatesToOverload) " $FORWARDER_DELEGATING" else ""
    return "$directive ${name.escapeSidecarName()} ${hostName.escapeSidecarName()} $descriptor $hostInternalName " +
        (if (hostIsStatic) HOST_STATIC else HOST_INSTANCE) + companionSuffix + varargSuffix + hostDescSuffix +
        mangledSuffix + directBridgeSuffix + reifiedSuffix + boxedReturnSuffix(forwarder.boxedReturn)
}

/** Parses one [Forwarder] line's body (everything after its directive token, e.g. `"forwarder "` /
 *  `"suspendforwarder "`) -- shared by [Forwarder]/`suspendForwarders`'s directives, whose bodies are
 *  byte-identical; [originalLine] is only for error messages. */
internal fun parseForwarder(originalLine: String, body: String): Forwarder {
    val [boxedReturn, boxedFreeParts] = splitBoxedReturn(body.split(" ").map { it.toNonEmpty() })
    val delegating = boxedFreeParts.lastOrNull() == FORWARDER_DELEGATING
    val allParts = if (delegating) boxedFreeParts.dropLast(1) else boxedFreeParts
    val hasDelegate = allParts.size >= 2 && allParts[allParts.size - 2] == FORWARDER_DELEGATE
    val reifiedDelegateDescriptor = ifOrNull(hasDelegate) { allParts.last().toDescriptor() }
    val withoutDelegate = if (hasDelegate) allParts.dropLast(2) else allParts
    val hasKType = withoutDelegate.size >= 2 && withoutDelegate[withoutDelegate.size - 2] == FORWARDER_KTYPE
    val reifiedKTypeParams = if (hasKType) withoutDelegate.last().split(",").map { it.toNonEmpty() } else []
    val withoutKType = if (hasKType) withoutDelegate.dropLast(2) else withoutDelegate
    val hasReified = withoutKType.size >= 2 && withoutKType[withoutKType.size - 2] == FORWARDER_REIFIED
    val reifiedClassParams = if (hasReified) withoutKType.last().split(",").map { it.toNonEmpty() } else []
    val rawParts = if (hasReified) withoutKType.dropLast(2) else withoutKType
    // Strip an optional trailing " directbridge <hostDescriptor> <0|1> <paramIndices>" 4-tuple
    // FIRST (the outermost/rightmost suffix render emits), then an optional trailing " mangled"
    // token, then an optional trailing " vararg <hostDescriptor> <element>" triple, so an existing
    // 5-or-8-part line still parses identically.
    val hasDirectBridge = rawParts.size >= 4 && rawParts[rawParts.size - 4] == FORWARDER_DIRECT_BRIDGE
    val directBridgeHostDescriptor = ifOrNull(hasDirectBridge) { rawParts[rawParts.size - 3].toDescriptor() }
    val directBridgeReturn = hasDirectBridge && rawParts[rawParts.size - 2] == NES("1")
    val directBridgeParamIndices = if (hasDirectBridge) {
        rawParts[rawParts.size - 1].let { text ->
            if (text == NES("-")) [] else text.split(",").map { it.toInt() }.toSet()
        }
    } else {
        []
    }
    val afterResultBridge = if (hasDirectBridge) rawParts.dropLast(4) else rawParts
    val mangled = afterResultBridge.lastOrNull() == FORWARDER_MANGLED
    val afterMangled = if (mangled) afterResultBridge.dropLast(1) else afterResultBridge
    // An optional trailing " hostdesc <hostDescriptor>" pair -- mutually exclusive with "vararg" below
    // (both carry a full hostDescriptor; a forwarder needs at most one of the three hostDescriptor-
    // carrying suffixes). Stripped before the vararg check so an existing vararg-only sidecar line still
    // parses unchanged.
    val hasHostDesc = afterMangled.size >= 2 && afterMangled[afterMangled.size - 2] == FORWARDER_HOST_DESC
    val hostDescOnly = ifOrNull(hasHostDesc) { afterMangled[afterMangled.size - 1].toDescriptor() }
    val afterHostDesc = if (hasHostDesc) afterMangled.dropLast(2) else afterMangled
    val hasVararg = afterHostDesc.size >= 3 &&
        afterHostDesc[afterHostDesc.size - 3] == FORWARDER_VARARG
    val parts = if (hasVararg) afterHostDesc.dropLast(3) else afterHostDesc
    val varargHostDescriptor = ifOrNull(hasVararg) { afterHostDesc[afterHostDesc.size - 2].toDescriptor() }
    val varargElement = ifOrNull(hasVararg) { afterHostDesc[afterHostDesc.size - 1] }
    require(parts.size == 5 || parts.size == 8) { "malformed forwarder line '$originalLine'" }
    val hostIsStatic = when (parts[4]) {
        HOST_STATIC -> true
        HOST_INSTANCE -> false
        else -> throw IllegalArgumentException("malformed forwarder line '$originalLine'")
    }
    // An optional "companion <outer> <field>" suffix -- a companion's
    // singleton is reached via a named static field on its OUTER class, never via an
    // INSTANCE field on the companion class itself.
    val [companionOuter, companionField] = if (parts.size == 8) {
        require(parts[5] == NES("companion")) { "malformed forwarder line '$originalLine'" }
        parts[6] to parts[7]
    } else {
        null to null
    }
    return Forwarder(
        parts[0].unescapeSidecarName(),
        parts[2].toDescriptor(),
        parts[3].toInternalName(),
        hostIsStatic,
        hostName = parts[1].unescapeSidecarName(),
        companionOuterInternalName = companionOuter?.toInternalName(),
        companionFieldName = companionField,
        hostNameResolution = if (mangled) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
        hostDescriptor = directBridgeHostDescriptor ?: varargHostDescriptor ?: hostDescOnly ?: parts[2].toDescriptor(),
        varargElementInternalName = varargElement?.toInternalName(),
        directBridgeReturn = directBridgeReturn,
        directBridgeParamIndices = directBridgeParamIndices,
        reifiedClassParams = reifiedClassParams,
        boxedReturn = boxedReturn,
        reifiedKTypeParams = reifiedKTypeParams,
        reifiedDelegateDescriptor = reifiedDelegateDescriptor,
        reifiedDelegatesToOverload = delegating,
    )
}
