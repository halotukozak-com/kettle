@file:JvmName("RuntimeBackingSpecCodecKt")
@file:JvmMultifileClass

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toDescriptor
import halotukozak.kettle.util.toNonEmpty

/** Parses [text] back into a [RuntimeBackingSpec]. Inverse of [render]. */
internal companion fun RuntimeBackingSpec.parse(text: String): RuntimeBackingSpec {
    val lines = text.trimEnd('\n').split("\n")
    require(lines.isNotEmpty() && lines[0] == FORMAT_HEADER) {
        "not a $FORMAT_HEADER sidecar: first line was '${lines.firstOrNull()}'"
    }

    var kind: String? = null
    var root: String? = null
    var module: String? = null
    var simple: String? = null
    val accessors = mutableListOf<Accessor>()
    val entries = mutableListOf<NonEmptyString>()
    val forwarders = mutableListOf<Forwarder>()
    val suspendForwarders = mutableListOf<Forwarder>()
    val defaultForwarders = mutableListOf<DefaultForwarder>()
    val operatorAliases = mutableListOf<OperatorAlias>()
    val copyOverloads = mutableListOf<CopyOverload>()
    val ctorDefaultForwarders = mutableListOf<CtorDefaultForwarder>()
    val ctorDefaultApplies = mutableListOf<CtorDefaultForwarder>()
    val fieldForwarders = mutableListOf<FieldForwarder>()
    val directBoxBridges = mutableListOf<DirectBoxBridge>()
    val usingLastAdapters = mutableListOf<UsingLastAdapter>()
    val valueClassMemberBridges = mutableListOf<ValueClassMemberBridge>()
    val anyValRootForwards = mutableListOf<AnyValRootForward>()
    val valueClassErasureForwarders = mutableListOf<ValueClassErasureForwarder>()
    val erasureOverloads = mutableListOf<ErasureOverload>()
    val varargCollisionDiagnostics = mutableListOf<String>()
    val interfaceInternalNames = mutableListOf<JvmInternalName>()
    var owner: JvmInternalName? = null
    val creators = mutableListOf<Descriptor>()
    var erasedCtorDescriptor: Descriptor? = null
    val erasedSecondaryCtorDescriptors = mutableListOf<Descriptor>()
    var anyValAccessor: NonEmptyString? = null
    var genericCtorBridge: GenericCtorBridge? = null

    for (line in lines.drop(1)) {
        when {
            line.startsWith("kind ") -> kind = line.removePrefix("kind ")

            line.startsWith("root ") -> root = line.removePrefix("root ")

            line.startsWith("module ") -> module = line.removePrefix("module ")

            line.startsWith("simple ") -> simple = line.removePrefix("simple ")

            line.startsWith("accessor ") -> {
                val parts = line.removePrefix("accessor ").split(" ")
                val flags = parts.drop(2)
                val getter = flags.singleOrNull { it.startsWith(GETTER_FLAG) }
                val host = flags.singleOrNull { it.startsWith(HOST_FLAG) }
                require(parts.size >= 2 && flags.all { it == "mutable" || it == getter || it == host }) {
                    "malformed accessor line '$line'"
                }
                accessors += Accessor(
                    NES(parts[0]),
                    parts[1].toDescriptor(),
                    isMutable = "mutable" in flags,
                    jvmGetterName = getter?.removePrefix(GETTER_FLAG)?.let(::NES),
                    hostDescriptor = host?.removePrefix(HOST_FLAG)?.toDescriptor(),
                )
            }

            line.startsWith("entry ") -> entries += NES(line.removePrefix("entry "))

            line.startsWith("owner ") -> owner = JvmInternalName(line.removePrefix("owner "))

            line.startsWith("creator ") -> creators += line.removePrefix("creator ").toDescriptor()

            line.startsWith("interface ") -> interfaceInternalNames += JvmInternalName(line.removePrefix("interface "))

            line.startsWith("forwarder ") -> forwarders += parseForwarder(line, line.removePrefix("forwarder "))

            // IDENTICAL 5-or-8-part (+vararg/mangled) shape to "forwarder " -- see
            // [SuspendForward]'s own KDoc for why this is a separate list/directive rather than
            // folded into "forwarder ".
            line.startsWith("suspendforwarder ") ->
                suspendForwarders +=
                    parseForwarder(line, line.removePrefix("suspendforwarder "))

            line.startsWith("collision ") -> varargCollisionDiagnostics += line.removePrefix("collision ")

            line.startsWith("defaultforward ") -> {
                val parts = line.removePrefix("defaultforward ").split(" ").map { it.toNonEmpty() }
                // Fixed 7-token prefix: name, descriptor, hostInternalName, defaultMethodDescriptor,
                // mask, receiver, droppedParamDescriptors. Everything after that is an optional
                // "companion <outer> <field>" and/or "host <name>" tagged suffix -- see
                // SidecarSuffixTag -- in any combination, scanned left to right.
                require(parts.size >= 7) { "malformed defaultforward line '$line'" }
                val suffixes = parseSidecarSuffixes(parts, from = 7, originalLine = line)
                val receiverSource = when (parts[5]) {
                    RECEIVER_NONE -> DefaultReceiverSource.NONE

                    RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS

                    RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

                    // RECEIVER_GETSTATIC_INSTANCE shares its literal text with RECEIVER_NONE's
                    // sibling constant HOST_INSTANCE, not with any other defaultforward token,
                    // so this branch is unambiguous within this line's own 7/9/10/12-part shape.
                    RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE

                    RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM

                    else -> throw IllegalArgumentException("malformed defaultforward line '$line'")
                }
                val droppedParamDescriptors = if (parts[6].isEmpty()) {
                    []
                } else {
                    parts[6].split(",").map {
                        it.toDescriptor()
                    }
                }
                val [companionOuter, companionField] = suffixes[SidecarSuffixTag.COMPANION]
                    ?.let { it[0] to it[1] } ?: (null to null)
                val name = parts[0].unescapeSidecarName()
                defaultForwarders += DefaultForwarder(
                    name = name,
                    descriptor = parts[1].toDescriptor(),
                    hostInternalName = parts[2].toInternalName(),
                    defaultMethodDescriptor = parts[3].toDescriptor(),
                    receiverSource = receiverSource,
                    mask = parts[4].toString().toInt(),
                    droppedParamDescriptors = droppedParamDescriptors,
                    companionOuterInternalName = companionOuter?.toInternalName(),
                    companionFieldName = companionField,
                    hostName = suffixes[SidecarSuffixTag.HOST]?.single()?.unescapeSidecarName() ?: name,
                    isSuspend = SidecarSuffixTag.SUSPEND in suffixes,
                    hostNameResolution = if (SidecarSuffixTag.MANGLED in suffixes) {
                        HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
                    } else {
                        HostNameResolution.EXACT
                    },
                    underlyingFieldName = suffixes[SidecarSuffixTag.UNDERLYING]?.single(),
                    boxedReturn = suffixes[SidecarSuffixTag.BOXED_RETURN]?.let { [box, root, nullable] ->
                        BoxedReturn(box.toInternalName(), root.toDescriptor(), nullable == NES("1"))
                    },
                    reifiedClassParams = suffixes[SidecarSuffixTag.REIFIED]
                        ?.single()
                        ?.split(",")
                        ?.map { it.toNonEmpty() }
                        .orEmpty(),
                    reifiedKTypeParams = suffixes[SidecarSuffixTag.REIFIED_KTYPE]
                        ?.single()
                        ?.split(",")
                        ?.map { it.toNonEmpty() }
                        .orEmpty(),
                    valueClassArgIndices = suffixes[SidecarSuffixTag.VALUE_CLASS_ARGS]
                        ?.single()
                        ?.split(",")
                        ?.mapTo(mutableSetOf()) { it.toInt() }
                        .orEmpty(),
                    valueClassReturn = SidecarSuffixTag.VALUE_CLASS_RETURN in suffixes,
                    contextCount = suffixes[SidecarSuffixTag.CONTEXT]?.single()?.toString()?.toInt() ?: 0,
                    reifiedDelegateDescriptor = suffixes[SidecarSuffixTag.DELEGATE]?.single()?.toDescriptor(),
                    reifiedDelegatesToOverload = SidecarSuffixTag.DELEGATING in suffixes,
                )
            }

            line.startsWith("copyoverload ") -> {
                // `-` is the empty-list sentinel (the zero-argument `p.copy()` overload).
                val value = line.removePrefix("copyoverload ")
                copyOverloads += CopyOverload(if (value == "-") [] else value.split(",").map { it.toInt() })
            }

            line.startsWith("operatoralias ") -> {
                val parts = line.removePrefix("operatoralias ").split(" ").map { it.toNonEmpty() }
                // Fixed 5-token prefix: name, descriptor, hostInternalName, realMethodName, receiver.
                // An optional trailing "companion <outer> <field>" suffix follows -- see SidecarSuffixTag.
                require(parts.size >= 5) { "malformed operatoralias line '$line'" }
                val suffixes = parseSidecarSuffixes(parts, from = 5, originalLine = line)
                val receiverSource = when (parts[4]) {
                    RECEIVER_NONE -> DefaultReceiverSource.NONE

                    RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS

                    RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD

                    // Same unambiguous-within-this-line's-own-shape reasoning as `defaultforward`'s
                    // own RECEIVER_GETSTATIC_INSTANCE branch above.
                    RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE

                    RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM

                    else -> throw IllegalArgumentException("malformed operatoralias line '$line'")
                }
                val [companionOuter, companionField] = suffixes[SidecarSuffixTag.COMPANION]
                    ?.let { it[0] to it[1] } ?: (null to null)
                operatorAliases += OperatorAlias(
                    name = parts[0].unescapeSidecarName(),
                    descriptor = parts[1].toDescriptor(),
                    hostInternalName = parts[2].toInternalName(),
                    realMethodName = parts[3].unescapeSidecarName(),
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuter?.toInternalName(),
                    companionFieldName = companionField,
                )
            }

            line.startsWith("directboxbridge ") -> {
                val lineTokens = line.removePrefix("directboxbridge ").split(" ").map { it.toNonEmpty() }
                val hostMangled = lineTokens.last() == NES("hostmangled")
                val [boxedReturn, allTokens] = splitBoxedReturn(if (hostMangled) lineTokens.dropLast(1) else lineTokens)
                val hasNullParams = allTokens.size >= 2 && allTokens[allTokens.size - 2] == NES("nullparams")
                val paramNullableIndices = if (hasNullParams) {
                    allTokens
                        .last()
                        .split(",")
                        .map { it.toInt() }
                        .toSet()
                } else {
                    emptySet()
                }
                val withoutNullParams = if (hasNullParams) allTokens.dropLast(2) else allTokens
                val returnNullable = withoutNullParams.last() == NES("nullreturn")
                val tokens = if (returnNullable) withoutNullParams.dropLast(1) else withoutNullParams
                val hasVararg = tokens.size >= 2 && tokens[tokens.size - 2] == NES("vararg")
                val withoutVararg = if (hasVararg) tokens.dropLast(2) else tokens
                val kTypes = trailingNames(withoutVararg, SidecarSuffixTag.REIFIED_KTYPE)
                val withoutKTypes = if (kTypes.isEmpty()) withoutVararg else withoutVararg.dropLast(2)
                val reified = trailingNames(withoutKTypes, SidecarSuffixTag.REIFIED)
                val parts = if (reified.isEmpty()) withoutKTypes else withoutKTypes.dropLast(2)
                val varargElement = if (hasVararg) tokens.last().toInternalName() else null
                require(parts.size == 8 || parts.size == 11) { "malformed directboxbridge line '$line'" }
                val receiverSource = when (parts[7]) {
                    RECEIVER_NONE -> DefaultReceiverSource.NONE
                    RECEIVER_ALOAD_THIS -> DefaultReceiverSource.ALOAD_THIS
                    RECEIVER_GETSTATIC_COMPANION_FIELD -> DefaultReceiverSource.GETSTATIC_COMPANION_FIELD
                    RECEIVER_GETSTATIC_INSTANCE -> DefaultReceiverSource.GETSTATIC_INSTANCE
                    RECEIVER_LOAD_LEADING_PARAM -> DefaultReceiverSource.LOAD_LEADING_PARAM
                    else -> throw IllegalArgumentException("malformed directboxbridge line '$line'")
                }
                val [companionOuter, companionField] = if (parts.size == 11) {
                    require(parts[8] == NES("companion")) { "malformed directboxbridge line '$line'" }
                    parts[9] to parts[10]
                } else {
                    null to null
                }
                val paramBridgedIndices = if (parts[6] == NES("-")) {
                    []
                } else {
                    parts[6].split(",").map { it.toInt() }.toSet()
                }
                directBoxBridges += DirectBoxBridge(
                    name = parts[0].unescapeSidecarName(),
                    descriptor = parts[1].toDescriptor(),
                    hostInternalName = parts[2].toInternalName(),
                    hostName = parts[3].unescapeSidecarName(),
                    hostDescriptor = parts[4].toDescriptor(),
                    returnBridged = parts[5] == NES("1"),
                    paramBridgedIndices = paramBridgedIndices,
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuter?.toInternalName(),
                    companionFieldName = companionField,
                    varargElementInternalName = varargElement,
                    returnNullable = returnNullable,
                    reifiedClassParams = reified,
                    reifiedKTypeParams = kTypes,
                    boxedReturn = boxedReturn,
                    paramNullableIndices = paramNullableIndices,
                    hostMangled = hostMangled,
                )
            }

            line.startsWith("valueclassmemberbridge ") -> {
                val parts = line.removePrefix("valueclassmemberbridge ").split(" ")
                require(parts.size in 5..8 && parts.size != 6) { "malformed valueclassmemberbridge line '$line'" }
                valueClassMemberBridges += ValueClassMemberBridge(
                    name = NES(parts[0]).unescapeSidecarName(),
                    descriptor = parts[1].toDescriptor(),
                    hostInternalName = JvmInternalName(parts[2]),
                    hostName = NES(parts[3]).unescapeSidecarName(),
                    underlyingFieldName = NES(parts[4]),
                    returnBridged = parts.getOrNull(5) == "1",
                    paramBridgedIndices = parts
                        .getOrNull(6)
                        ?.takeIf { it != "-" }
                        ?.split(",")
                        ?.map { it.toInt() }
                        ?.toSet()
                        .orEmpty(),
                    hostDescriptor = parts.getOrNull(7)?.toDescriptor(),
                )
            }

            line.startsWith("anyvalrootforward ") -> {
                val parts = line.removePrefix("anyvalrootforward ").split(" ")
                require(parts.size == 2) { "malformed anyvalrootforward line '$line'" }
                anyValRootForwards += AnyValRootForward(NES(parts[0]).unescapeSidecarName(), parts[1].toDescriptor())
            }

            line.startsWith("valueclasserasureforwarder ") -> {
                val [boxedReturn, parts] = splitBoxedReturn(
                    line.removePrefix("valueclasserasureforwarder ").split(" ").map { NES(it) },
                )
                require(parts.size == 5) { "malformed valueclasserasureforwarder line '$line'" }
                valueClassErasureForwarders += ValueClassErasureForwarder(
                    name = parts[0].unescapeSidecarName(),
                    descriptor = parts[1].toDescriptor(),
                    hostInternalName = parts[2].toInternalName(),
                    hostName = parts[3].unescapeSidecarName(),
                    boxedReturn = boxedReturn,
                    hostDescriptor = parts[4].toDescriptor(),
                )
            }

            line.startsWith("erasureoverload ") -> {
                val parts = line.removePrefix("erasureoverload ").split(" ").map { NES(it) }
                require(parts.size == 4) { "malformed erasureoverload line '$line'" }
                erasureOverloads += ErasureOverload(
                    name = parts[0].unescapeSidecarName(),
                    descriptor = parts[1].toDescriptor(),
                    hostName = parts[2].unescapeSidecarName(),
                    hostDescriptor = parts[3].toDescriptor(),
                )
            }

            line.startsWith("anyval ") -> anyValAccessor = NES(line.removePrefix("anyval "))

            line.startsWith("erasedctor ") -> erasedCtorDescriptor = line.removePrefix("erasedctor ").toDescriptor()

            line.startsWith("erasedsecondaryctor ") ->
                erasedSecondaryCtorDescriptors += line.removePrefix("erasedsecondaryctor ").toDescriptor()

            line.startsWith("genericctor ") -> {
                val parts = line.removePrefix("genericctor ").split(" ")
                require(parts.size == 2) { "malformed genericctor line '$line'" }
                genericCtorBridge = GenericCtorBridge(parts[0].toDescriptor(), parts[1].toDescriptor())
            }

            line.startsWith("usinglast ") -> {
                val parts = line.removePrefix("usinglast ").split(" ")
                require(parts.size == 5) { "malformed usinglast line '$line'" }
                usingLastAdapters += UsingLastAdapter(
                    name = NES(parts[0]).unescapeSidecarName(),
                    targetName = NES(parts[1]).unescapeSidecarName(),
                    targetDescriptor = parts[2].toDescriptor(),
                    contextCount = parts[3].toInt(),
                    valueCount = parts[4].toInt(),
                )
            }

            line.startsWith("fieldforwarder ") -> {
                val parts = line.removePrefix("fieldforwarder ").split(" ")
                require(parts.size == 4 || (parts.size == 5 && parts[4] == "setter")) {
                    "malformed fieldforwarder line '$line'"
                }
                fieldForwarders += FieldForwarder(
                    name = NES(parts[0]),
                    descriptor = parts[1].toDescriptor(),
                    fieldOwnerInternalName = JvmInternalName(parts[2]),
                    fieldName = NES(parts[3]),
                    isSetter = parts.size == 5,
                )
            }

            line.startsWith("ctordefaultforward ") -> {
                val parts = line.removePrefix("ctordefaultforward ").split(" ")
                require(parts.size in 4..5) { "malformed ctordefaultforward line '$line'" }
                val droppedParamDescriptors = if (parts[3] == "-") [] else parts[3].split(",").map { it.toDescriptor() }
                ctorDefaultForwarders += CtorDefaultForwarder(
                    descriptor = parts[0].toDescriptor(),
                    defaultCtorDescriptor = parts[1].toDescriptor(),
                    mask = parts[2].toInt(),
                    droppedParamDescriptors = droppedParamDescriptors,
                    leadingOuter = parts.size == 5,
                )
            }

            line.startsWith("ctordefaultapply ") -> {
                val parts = line.removePrefix("ctordefaultapply ").split(" ")
                require(parts.size == 4) { "malformed ctordefaultapply line '$line'" }
                val droppedParamDescriptors = if (parts[3] == "-") [] else parts[3].split(",").map { it.toDescriptor() }
                ctorDefaultApplies += CtorDefaultForwarder(
                    descriptor = parts[0].toDescriptor(),
                    defaultCtorDescriptor = parts[1].toDescriptor(),
                    mask = parts[2].toInt(),
                    droppedParamDescriptors = droppedParamDescriptors,
                )
            }

            else -> throw IllegalArgumentException("unknown kettle-backing directive in line '$line'")
        }
    }

    val requiredRoot = JvmInternalName(requireNotNull(root) { "kettle-backing text is missing a 'root' line" })
    // The line itself must be present (a genuine format error otherwise); an empty value after the
    // "module " prefix means "no module" -- see render's own comment on the same line.
    val moduleInternalName = requireNotNull(module) { "kettle-backing text is missing a 'module' line" }
        .ifEmpty { null }
        ?.let(::JvmInternalName)
    val requiredSimple = NES(requireNotNull(simple) { "kettle-backing text is missing a 'simple' line" })

    return when (requireNotNull(kind) { "kettle-backing text is missing a 'kind' line" }) {
        KIND_CASE -> CaseClass(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            accessors = accessors,
            genericCtorBridge = genericCtorBridge,
            // The sidecar text has no way to distinguish "no companion at all" from "a companion
            // that contributes nothing beyond apply/unapply" -- both print zero forwarder-group
            // lines. Collapsing an all-empty group back to null matches allFor's own convention
            // and keeps render-then-parse idempotent for a spec built with facade = null.
            facade = FacadeForwarders(
                forwarders = forwarders,
                defaultForwarders = defaultForwarders,
                operatorAliases = operatorAliases,
                fieldForwarders = fieldForwarders,
                varargCollisionDiagnostics = varargCollisionDiagnostics,
                suspendForwarders = suspendForwarders,
                directBoxBridges = directBoxBridges,
                usingLastAdapters = usingLastAdapters,
            ).takeUnless { it.isEmpty() },
            copyOverloads = copyOverloads,
            ctorDefaultApplies = ctorDefaultApplies,
        )

        KIND_ENUM -> EnumClass(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            entryNames = entries,
            accessors = accessors,
            facade = FacadeForwarders(
                forwarders = forwarders,
                defaultForwarders = defaultForwarders,
                operatorAliases = operatorAliases,
                fieldForwarders = fieldForwarders,
                varargCollisionDiagnostics = varargCollisionDiagnostics,
                suspendForwarders = suspendForwarders,
                directBoxBridges = directBoxBridges,
                usingLastAdapters = usingLastAdapters,
            ).takeUnless { it.isEmpty() },
        )

        KIND_FACADE -> ModuleFacade(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            facade = FacadeForwarders(
                forwarders = forwarders,
                defaultForwarders = defaultForwarders,
                operatorAliases = operatorAliases,
                fieldForwarders = fieldForwarders,
                varargCollisionDiagnostics = varargCollisionDiagnostics,
                suspendForwarders = suspendForwarders,
                directBoxBridges = directBoxBridges,
                usingLastAdapters = usingLastAdapters,
            ),
            interfaceInternalNames = interfaceInternalNames,
        )

        KIND_PLAIN -> PlainAccessors(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            accessors = accessors,
        )

        KIND_DEFAULT_FORWARD -> DefaultForward(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            defaultForwarders = defaultForwarders,
        )

        KIND_OPERATOR_ALIAS -> OperatorAliasRoot(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            operatorAliases = operatorAliases,
        )

        KIND_COMPANION_CREATORS -> CompanionCreators(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            ownerInternalName = requireNotNull(owner) { "kettle-backing text is missing an 'owner' line" },
            constructorDescriptors = creators,
        )

        KIND_CTOR_DEFAULT_FORWARD -> CtorDefaultForward(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            ctorDefaultForwarders = ctorDefaultForwarders,
        )

        KIND_SUSPEND_FORWARD -> SuspendForward(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            suspendForwarders = suspendForwarders,
        )

        KIND_VALUE_CLASS -> ValueClass(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            accessors = accessors,
            anyValAccessor = anyValAccessor,
            anyValMembers = valueClassMemberBridges,
            anyValRootForwards = anyValRootForwards,
        )

        KIND_DIRECT_BOX_BRIDGE -> DirectBoxBridgeRoot(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            directBoxBridges = directBoxBridges,
        )

        KIND_VALUE_CLASS_MEMBER_BRIDGE -> ValueClassMemberBridgeRoot(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            valueClassMemberBridges = valueClassMemberBridges,
        )

        KIND_VALUE_CLASS_ERASURE_BRIDGE -> ValueClassErasureBridge(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            valueClassErasureForwarders = valueClassErasureForwarders,
            erasedCtorDescriptor = erasedCtorDescriptor,
            erasedSecondaryCtorDescriptors = erasedSecondaryCtorDescriptors,
            genericCtorBridge = genericCtorBridge,
        )

        KIND_REIFIED_MEMBER -> ReifiedMemberRoot(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            forwarders = forwarders,
            defaultForwarders = defaultForwarders,
        )

        KIND_ERASURE_OVERLOAD -> ErasureOverloadRoot(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            erasureOverloads = erasureOverloads,
        )

        KIND_USING_LAST -> UsingLastRoot(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            adapters = usingLastAdapters,
        )

        KIND_INTERFACE_STATIC_FORWARDERS -> InterfaceStaticForwarders(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
        )

        else -> throw IllegalArgumentException("unknown kind '$kind'")
    }
}

/** The comma-joined names of a trailing [tag] pair of [tokens], empty when they do not end in one. */
private fun trailingNames(tokens: List<NonEmptyString>, tag: SidecarSuffixTag): List<NonEmptyString> =
    if (tokens.size >= 2 && tokens[tokens.size - 2] == tag.token) {
        tokens.last().split(",").map { it.toNonEmpty() }
    } else {
        []
    }

private const val GETTER_FLAG = "getter="

internal const val HOST_FLAG = "host="
