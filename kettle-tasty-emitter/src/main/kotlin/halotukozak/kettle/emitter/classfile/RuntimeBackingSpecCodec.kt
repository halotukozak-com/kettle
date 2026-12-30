@file:JvmName("RuntimeBackingSpecCodecKt")
@file:JvmMultifileClass

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.NonEmptyString

/*
 * The `.kettle-backing` sidecar codec -- [RuntimeBackingSpec.sidecarKindTag]/[RuntimeBackingSpec.render]/
 * [RuntimeBackingSpec.parse], declared as extension functions on `RuntimeBackingSpec.Companion` so every
 * existing qualified call site keeps resolving unchanged (see `RuntimeBackingSpecBuilders.kt`'s own KDoc
 * for why). Delegates every low-level token/constant concern to `RuntimeBackingSidecarFormat.kt`.
 */

/**
 * The per-variant tag [halotukozak.kettle.emitter.Scala3TastyEmitter.writeTo] uses to disambiguate a sidecar's own FILENAME --
 * distinct from (and a different naming scheme than) the short `kind <tag>` line [render] writes
 * INSIDE the sidecar (`KIND_CASE`/`KIND_ENUM`/...). Byte-identical to each variant's former
 * `RuntimeBackingKind` enum constant name, lowercased (e.g. `CASE_CLASS` -> `case_class`), so
 * existing sidecar filenames and tests pinning them are unaffected by the enum's removal.
 */
internal companion fun RuntimeBackingSpec.sidecarKindTag(spec: RuntimeBackingSpec): String = when (spec) {
    is CaseClass -> "case_class"

    is EnumClass -> "enum"

    is ModuleFacade -> "module_facade"

    is PlainAccessors -> "plain_accessors"

    is DefaultForward -> "default_forward"

    is OperatorAliasRoot -> "operator_alias"

    is CtorDefaultForward -> "ctor_default_forward"

    is SuspendForward -> "suspend_forward"

    is ValueClass, is DirectBoxBridgeRoot, is ValueClassMemberBridgeRoot, is ValueClassErasureBridge ->
        valueClassKindTag(spec)

    is ErasureOverloadRoot, is UsingLastRoot, is ReifiedMemberRoot -> rootKindTag(spec)

    is InterfaceStaticForwarders -> "interface_static_forwarders"

    is CompanionCreators -> "companion_creators"
}

private companion fun RuntimeBackingSpec.rootKindTag(spec: RuntimeBackingSpec): String = when (spec) {
    is ErasureOverloadRoot -> "erasure_overload"
    is UsingLastRoot -> "using_last"
    is ReifiedMemberRoot -> "reified_member"
    else -> error("Not a root sidecar variant: $spec")
}

private companion fun RuntimeBackingSpec.valueClassKindTag(spec: RuntimeBackingSpec): String = when (spec) {
    is ValueClass -> "value_class"
    is DirectBoxBridgeRoot -> "direct_box_bridge"
    is ValueClassMemberBridgeRoot -> "value_class_member_bridge"
    is ValueClassErasureBridge -> "value_class_erasure_bridge"
    else -> error("Not a value-class sidecar variant: $spec")
}

/** Renders [spec] as the deterministic `.kettle-backing` sidecar text, ending in a newline. */
public companion fun RuntimeBackingSpec.render(spec: RuntimeBackingSpec): String = buildList {
    this += FORMAT_HEADER
    this += "kind " + when (spec) {
        is CaseClass -> KIND_CASE
        is EnumClass -> KIND_ENUM
        is ModuleFacade -> KIND_FACADE
        is PlainAccessors -> KIND_PLAIN
        is DefaultForward -> KIND_DEFAULT_FORWARD
        is OperatorAliasRoot -> KIND_OPERATOR_ALIAS
        is CtorDefaultForward -> KIND_CTOR_DEFAULT_FORWARD
        is SuspendForward -> KIND_SUSPEND_FORWARD
        is ValueClass -> KIND_VALUE_CLASS
        is DirectBoxBridgeRoot -> KIND_DIRECT_BOX_BRIDGE
        is ValueClassMemberBridgeRoot -> KIND_VALUE_CLASS_MEMBER_BRIDGE
        is ValueClassErasureBridge -> KIND_VALUE_CLASS_ERASURE_BRIDGE
        is ErasureOverloadRoot -> KIND_ERASURE_OVERLOAD
        is ReifiedMemberRoot -> KIND_REIFIED_MEMBER
        is UsingLastRoot -> KIND_USING_LAST
        is InterfaceStaticForwarders -> KIND_INTERFACE_STATIC_FORWARDERS
        is CompanionCreators -> KIND_COMPANION_CREATORS
    }
    this += "root ${spec.rootInternalName}"
    // Written even when null -- an empty-after-prefix "module " line round-trips as null in
    // [parse] below, byte-identical to the "" sentinel this format already used before
    // moduleInternalName became String?.
    this += "module ${spec.moduleInternalName ?: ""}"
    this += "simple ${spec.simpleName}"

    // Content lines are printed whenever non-empty, independent of which variant [spec] is --
    // CaseClass has its own facade-carried forwarders too, so gating strictly by variant would
    // silently drop them from the sidecar. Each list/optional below is read off the one variant
    // (or the shared `facade`) that can actually carry it; every other variant contributes nothing.
    val accessors = when (spec) {
        is CaseClass -> spec.accessors
        is PlainAccessors -> spec.accessors
        is EnumClass -> spec.accessors
        is ValueClass -> spec.accessors
        else -> []
    }
    for ((name, descriptor, isMutable, jvmGetterName, hostDescriptor) in accessors) {
        this += "accessor $name $descriptor${if (isMutable) " mutable" else ""}" +
            (jvmGetterName?.let { " getter=$it" } ?: "") + (hostDescriptor?.let { " $HOST_FLAG$it" } ?: "")
    }

    if (spec is EnumClass) {
        for (entry in spec.entryNames) {
            this += "entry $entry"
        }
    }

    if (spec is ModuleFacade) {
        for (iface in spec.interfaceInternalNames) {
            this += "interface $iface"
        }
    }

    if (spec is CompanionCreators) {
        this += "owner ${spec.ownerInternalName}"
        for (descriptor in spec.constructorDescriptors) {
            this += "creator $descriptor"
        }
    }

    val facade = when (spec) {
        is CaseClass -> spec.facade
        is EnumClass -> spec.facade
        is ModuleFacade -> spec.facade
        else -> null
    }

    val forwarders = if (spec is ReifiedMemberRoot) spec.forwarders else facade?.forwarders.orEmpty()
    for (forwarder in forwarders) {
        this += forwarderLine("forwarder", forwarder)
    }
    // One line per suspend forwarder -- IDENTICAL 5-or-8-part (+vararg/mangled) shape to an ordinary
    // `forwarder` line, under a distinct `suspendforwarder` directive so a suspend-specific forwarder
    // round-trips through the sidecar as such (see [SuspendForward]'s own KDoc).
    val suspendForwarders = if (spec is SuspendForward) {
        spec.suspendForwarders
    } else {
        facade?.suspendForwarders.orEmpty()
    }
    for (forwarder in suspendForwarders) {
        this += forwarderLine("suspendforwarder", forwarder)
    }
    // One line per vararg descriptor collision [resolveVarargDescriptorCollisions] reported.
    for (diagnostic in facade?.varargCollisionDiagnostics.orEmpty()) {
        this += "collision $diagnostic"
    }
    // One line per getter-less, @JvmField-hoisted companion val -- no companion/mangled
    // suffix needed, since fieldOwnerInternalName already carries the resolved outer-vs-host rule.
    for ((name, descriptor, fieldOwnerInternalName, fieldName, isSetter) in facade?.fieldForwarders.orEmpty()) {
        this += "fieldforwarder $name $descriptor $fieldOwnerInternalName $fieldName" + if (isSetter) " setter" else ""
    }
    // One line per trailing-default-suffix overload (default-value half). Descriptors
    // never contain a space, and droppedParamDescriptors is comma-joined (a JVM descriptor never
    // contains a comma either), so this splits by space exactly like `forwarder` does.
    val defaultForwarders = when (spec) {
        is DefaultForward -> spec.defaultForwarders
        is ReifiedMemberRoot -> spec.defaultForwarders
        else -> facade?.defaultForwarders.orEmpty()
    }
    for (
    (
        name,
        descriptor,
        hostInternalName,
        defaultMethodDescriptor,
        receiverSource,
        mask,
        droppedParamDescriptors,
        companionOuterInternalName,
        companionFieldName,
        hostName,
        isSuspend,
        hostNameResolution,
        underlyingFieldName,
        boxedReturn,
        reifiedClassParams,
        reifiedKTypeParams,
        valueClassArgIndices,
        valueClassReturn,
        contextCount,
        reifiedDelegateDescriptor,
        reifiedDelegatesToOverload,
    ) in defaultForwarders
    ) {
        val receiverText = receiverToken(receiverSource)
        val companionSuffix = if (companionOuterInternalName != null &&
            companionFieldName != null
        ) {
            " ${SidecarSuffixTag.COMPANION.token} $companionOuterInternalName $companionFieldName"
        } else {
            ""
        }
        // Omitted whenever hostName == name (every pre-existing forwarder, and still every forwarder
        // with no real-host divergence): keeps the line 7/10-part shape byte-identical to before.
        val hostSuffix = if (hostName != name) {
            " ${SidecarSuffixTag.HOST.token} ${hostName.escapeSidecarName()}"
        } else {
            ""
        }
        val suspendSuffix = if (isSuspend) " ${SidecarSuffixTag.SUSPEND.token}" else ""
        val mangledSuffix = if (hostNameResolution == HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED) {
            " ${SidecarSuffixTag.MANGLED.token}"
        } else {
            ""
        }
        val underlyingSuffix = underlyingFieldName?.let { " ${SidecarSuffixTag.UNDERLYING.token} $it" }.orEmpty()
        val valueClassSuffix = if (valueClassArgIndices.isNotEmpty()) {
            " ${SidecarSuffixTag.VALUE_CLASS_ARGS.token} ${valueClassArgIndices.sorted().joinToString(",")}"
        } else {
            ""
        } + if (valueClassReturn) " ${SidecarSuffixTag.VALUE_CLASS_RETURN.token}" else ""
        this += "defaultforward ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            "$defaultMethodDescriptor $mask $receiverText " +
            droppedParamDescriptors.joinToString(",") + companionSuffix + hostSuffix + suspendSuffix + mangledSuffix +
            underlyingSuffix + reifiedSuffix(reifiedClassParams, reifiedKTypeParams) +
            boxedReturnSuffix(boxedReturn) + valueClassSuffix +
            (if (contextCount == 0) "" else " ${SidecarSuffixTag.CONTEXT.token} $contextCount") +
            (reifiedDelegateDescriptor?.let { " ${SidecarSuffixTag.DELEGATE.token} $it" } ?: "") +
            (if (reifiedDelegatesToOverload) " ${SidecarSuffixTag.DELEGATING.token}" else "")
    }
    val usingLast = if (spec is UsingLastRoot) spec.adapters else facade?.usingLastAdapters.orEmpty()
    for ((name, targetName, targetDescriptor, contextCount, valueCount) in usingLast) {
        this += "usinglast ${name.escapeSidecarName()} ${targetName.escapeSidecarName()} $targetDescriptor " +
            "$contextCount $valueCount"
    }
    // One line per synthesized partial-`copy` overload, carrying the
    // supplied ctor-parameter indices comma-joined. The literal `-` is the empty-list sentinel: an
    // empty token would collapse under space-splitting, and the zero-argument `p.copy()` overload
    // legitimately supplies no indices.
    val copyOverloads = if (spec is CaseClass) spec.copyOverloads else []
    for ((suppliedIndices) in copyOverloads) {
        this += "copyoverload " + (if (suppliedIndices.isEmpty()) "-" else suppliedIndices.joinToString(","))
    }
    // One line per operator-alias forwarder. Same 5-or-8-part shape as `forwarder`
    // (no mask/droppedParamDescriptors field, unlike `defaultforward` -- every parameter is always
    // supplied).
    val operatorAliases = if (spec is OperatorAliasRoot) {
        spec.operatorAliases
    } else {
        facade
            ?.operatorAliases
            .orEmpty()
    }
    for (
    (
        name,
        descriptor,
        hostInternalName,
        realMethodName,
        receiverSource,
        companionOuterInternalName,
        companionFieldName,
    ) in operatorAliases
    ) {
        val receiverText = receiverToken(receiverSource)
        val companionSuffix = if (companionOuterInternalName != null && companionFieldName != null) {
            " ${SidecarSuffixTag.COMPANION.token} $companionOuterInternalName $companionFieldName"
        } else {
            ""
        }
        this +=
            "operatoralias ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            "${realMethodName.escapeSidecarName()} " +
            receiverText + companionSuffix
    }
    // One line per direct-position kotlin.Result box/unbox bridge. paramBridgedIndices is
    // comma-joined (ascending) with `-` as the empty-set sentinel, same convention as
    // `copyoverload`/`defaultforward`; returnBridged is a bare `0`/`1` flag.
    val directBoxBridges = if (spec is DirectBoxBridgeRoot) {
        spec.directBoxBridges
    } else {
        facade?.directBoxBridges.orEmpty()
    }
    for (
    (
        name,
        descriptor,
        hostInternalName,
        hostName,
        hostDescriptor,
        returnBridged,
        paramBridgedIndices,
        receiverSource,
        companionOuterInternalName,
        companionFieldName,
        varargElementInternalName,
        returnNullable,
        reifiedClassParams,
        reifiedKTypeParams,
        boxedReturn,
        paramNullableIndices,
        hostMangled,
    ) in directBoxBridges
    ) {
        val receiverText = receiverToken(receiverSource)
        val companionSuffix = if (companionOuterInternalName != null &&
            companionFieldName != null
        ) {
            " companion $companionOuterInternalName $companionFieldName"
        } else {
            ""
        }
        val paramIndicesText = if (paramBridgedIndices.isEmpty()) {
            "-"
        } else {
            paramBridgedIndices.sorted().joinToString(",")
        }
        this += "directboxbridge ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            "${hostName.escapeSidecarName()} $hostDescriptor ${if (returnBridged) 1 else 0} " +
            "$paramIndicesText $receiverText" + companionSuffix +
            reifiedSuffix(reifiedClassParams, reifiedKTypeParams) +
            (varargElementInternalName?.let { " vararg $it" } ?: "") +
            (if (returnNullable) " nullreturn" else "") +
            nullParamsSuffix(paramNullableIndices) +
            boxedReturnSuffix(boxedReturn) +
            (if (hostMangled) " hostmangled" else "")
    }
    // One line per reduced-arity constructor overload. Descriptors never
    // contain a space; droppedParamDescriptors is comma-joined (a JVM descriptor never contains a
    // comma either) with `-` as the empty-list sentinel, same convention as `copyoverload`/
    // `defaultforward`.
    val ctorDefaultForwarders = if (spec is CtorDefaultForward) spec.ctorDefaultForwarders else []
    for ((descriptor, defaultCtorDescriptor, mask, droppedParamDescriptors, leadingOuter) in ctorDefaultForwarders) {
        this += "ctordefaultforward $descriptor $defaultCtorDescriptor $mask " +
            (if (droppedParamDescriptors.isEmpty()) "-" else droppedParamDescriptors.joinToString(",")) +
            (if (leadingOuter) " outer" else "")
    }
    // One line per reduced-arity companion apply of a data class, same field layout as `ctordefaultforward`.
    val ctorDefaultApplies = if (spec is CaseClass) spec.ctorDefaultApplies else []
    for ((descriptor, defaultCtorDescriptor, mask, droppedParamDescriptors) in ctorDefaultApplies) {
        this += "ctordefaultapply $descriptor $defaultCtorDescriptor $mask " +
            (if (droppedParamDescriptors.isEmpty()) "-" else droppedParamDescriptors.joinToString(","))
    }
    // One line per value-class member bridge. Descriptors never contain a space.
    val valueClassMemberBridges = when (spec) {
        is ValueClassMemberBridgeRoot -> spec.valueClassMemberBridges
        is ValueClass -> spec.anyValMembers
        else -> []
    }
    for (
    (
        name,
        descriptor,
        hostInternalName,
        hostName,
        underlyingFieldName,
        returnBridged,
        paramBridgedIndices,
        hostDescriptor,
    ) in valueClassMemberBridges
    ) {
        val bridgeSuffix = if (returnBridged || paramBridgedIndices.isNotEmpty() || hostDescriptor != null) {
            " ${if (returnBridged) 1 else 0} " +
                (if (paramBridgedIndices.isEmpty()) "-" else paramBridgedIndices.sorted().joinToString(",")) +
                (hostDescriptor?.let { " $it" } ?: "")
        } else {
            ""
        }
        this += "valueclassmemberbridge ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            "${hostName.escapeSidecarName()} $underlyingFieldName$bridgeSuffix"
    }
    // One line per value-class erasure forwarder (an ORDINARY class's own member, never a value
    // class's own -- see valueclassmemberbridge above). Descriptors never contain a space.
    val valueClassErasureForwarders = if (spec is ValueClassErasureBridge) spec.valueClassErasureForwarders else []
    for ((name, descriptor, hostInternalName, hostName, boxedReturn, hostDescriptor) in valueClassErasureForwarders) {
        this += "valueclasserasureforwarder ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            hostName.escapeSidecarName() + " $hostDescriptor" + boxedReturnSuffix(boxedReturn)
    }
    // One line per object-typed overload. Descriptors never contain a space.
    val erasureOverloads = if (spec is ErasureOverloadRoot) spec.erasureOverloads else []
    for ((name, descriptor, hostName, hostDescriptor) in erasureOverloads) {
        this +=
            "erasureoverload ${name.escapeSidecarName()} $descriptor ${hostName.escapeSidecarName()} $hostDescriptor"
    }
    if (spec is ValueClass) {
        spec.anyValAccessor?.let { this += "anyval $it" }
        for ((name, descriptor) in spec.anyValRootForwards) {
            this += "anyvalrootforward ${name.escapeSidecarName()} $descriptor"
        }
    }
    // The erased-constructor access-widening descriptor, when this class's own primary constructor
    // erased a value-class parameter. Never contains a space.
    if (spec is ValueClassErasureBridge) {
        spec.erasedCtorDescriptor?.let { this += "erasedctor $it" }
        for (descriptor in spec.erasedSecondaryCtorDescriptors) {
            this += "erasedsecondaryctor $descriptor"
        }
    }
    val genericCtorBridge = when (spec) {
        is ValueClassErasureBridge -> spec.genericCtorBridge
        is CaseClass -> spec.genericCtorBridge
        else -> null
    }
    genericCtorBridge?.let { this += "genericctor ${it.descriptor} ${it.hostDescriptor}" }
}.joinToString("\n", postfix = "\n")

private fun receiverToken(receiverSource: DefaultReceiverSource): NonEmptyString = when (receiverSource) {
    DefaultReceiverSource.NONE -> RECEIVER_NONE
    DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
    DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
    DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
    DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
}

private fun reifiedSuffix(classParams: List<NonEmptyString>, kTypeParams: List<NonEmptyString>): String {
    fun suffix(tag: SidecarSuffixTag, names: List<NonEmptyString>) =
        if (names.isEmpty()) "" else " ${tag.token} ${names.joinToString(",")}"
    return suffix(SidecarSuffixTag.REIFIED, classParams) + suffix(SidecarSuffixTag.REIFIED_KTYPE, kTypeParams)
}

private fun nullParamsSuffix(indices: Set<Int>): String =
    if (indices.isEmpty()) "" else " nullparams ${indices.sorted().joinToString(",")}"
