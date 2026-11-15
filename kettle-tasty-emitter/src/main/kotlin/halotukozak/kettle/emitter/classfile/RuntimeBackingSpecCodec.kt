package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toNonEmpty

/**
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
companion fun RuntimeBackingSpec.sidecarKindTag(spec: RuntimeBackingSpec): String = when (spec) {
    is CaseClass -> "case_class"
    is EnumClass -> "enum"
    is ModuleFacade -> "module_facade"
    is PlainAccessors -> "plain_accessors"
    is DefaultForward -> "default_forward"
    is OperatorAliasRoot -> "operator_alias"
    is CtorDefaultForward -> "ctor_default_forward"
    is SuspendForward -> "suspend_forward"
    is ValueClass -> "value_class"
    is DirectBoxBridgeRoot -> "direct_box_bridge"
    is ValueClassMemberBridgeRoot -> "value_class_member_bridge"
    is ValueClassErasureBridge -> "value_class_erasure_bridge"
    is InterfaceStaticForwarders -> "interface_static_forwarders"
}

/** Renders [spec] as the deterministic `.kettle-backing` sidecar text, ending in a newline. */
companion fun RuntimeBackingSpec.render(spec: RuntimeBackingSpec): String = buildList {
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
        is InterfaceStaticForwarders -> KIND_INTERFACE_STATIC_FORWARDERS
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
    for ((name, descriptor, isMutable) in accessors) {
        this += "accessor $name $descriptor${if (isMutable) " mutable" else ""}"
    }

    if (spec is EnumClass) {
        for (entry in spec.entryNames) {
            this += "entry $entry"
        }
    }

    if (spec is ModuleFacade) {
        spec.parentInternalName?.let { this += "parent $it" }
        for (iface in spec.interfaceInternalNames) {
            this += "interface $iface"
        }
    }

    val facade = when (spec) {
        is CaseClass -> spec.facade
        is ModuleFacade -> spec.facade
        else -> null
    }

    for (forwarder in facade?.forwarders.orEmpty()) {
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
    for ((name, descriptor, fieldOwnerInternalName, fieldName) in facade?.fieldForwarders.orEmpty()) {
        this += "fieldforwarder $name $descriptor $fieldOwnerInternalName $fieldName"
    }
    // One line per trailing-default-suffix overload (default-value half). Descriptors
    // never contain a space, and droppedParamDescriptors is comma-joined (a JVM descriptor never
    // contains a comma either), so this splits by space exactly like `forwarder` does.
    val defaultForwarders = if (spec is DefaultForward) {
        spec.defaultForwarders
    } else {
        facade?.defaultForwarders.orEmpty()
    }
    for ((name, descriptor, hostInternalName, defaultMethodDescriptor, receiverSource, mask, droppedParamDescriptors, companionOuterInternalName, companionFieldName, hostName, isSuspend, hostNameResolution, underlyingFieldName, boxedReturn) in defaultForwarders) {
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
        this += "defaultforward ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            "$defaultMethodDescriptor $mask $receiverText " +
            droppedParamDescriptors.joinToString(",") + companionSuffix + hostSuffix + suspendSuffix + mangledSuffix +
            underlyingSuffix + boxedReturnSuffix(boxedReturn)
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
            ?.operatorAliases.orEmpty()
    }
    for ((name, descriptor, hostInternalName, realMethodName, receiverSource, companionOuterInternalName, companionFieldName) in operatorAliases) {
        val receiverText = receiverToken(receiverSource)
        val companionSuffix = if (companionOuterInternalName != null && companionFieldName != null) {
            " ${SidecarSuffixTag.COMPANION.token} $companionOuterInternalName $companionFieldName"
        } else {
            ""
        }
        this += "operatoralias ${name.escapeSidecarName()} $descriptor $hostInternalName ${realMethodName.escapeSidecarName()} " +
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
    for ((name, descriptor, hostInternalName, hostName, hostDescriptor, returnBridged, paramBridgedIndices, receiverSource, companionOuterInternalName, companionFieldName) in directBoxBridges) {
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
            "$paramIndicesText $receiverText" + companionSuffix
    }
    // One line per reduced-arity constructor overload. Descriptors never
    // contain a space; droppedParamDescriptors is comma-joined (a JVM descriptor never contains a
    // comma either) with `-` as the empty-list sentinel, same convention as `copyoverload`/
    // `defaultforward`.
    val ctorDefaultForwarders = if (spec is CtorDefaultForward) spec.ctorDefaultForwarders else []
    for ((descriptor, defaultCtorDescriptor, mask, droppedParamDescriptors) in ctorDefaultForwarders) {
        this += "ctordefaultforward $descriptor $defaultCtorDescriptor $mask " +
            (if (droppedParamDescriptors.isEmpty()) "-" else droppedParamDescriptors.joinToString(","))

    }
    // One line per reduced-arity companion apply of a data class, same field layout as `ctordefaultforward`.
    val ctorDefaultApplies = if (spec is CaseClass) spec.ctorDefaultApplies else []
    for ((descriptor, defaultCtorDescriptor, mask, droppedParamDescriptors) in ctorDefaultApplies) {
        this += "ctordefaultapply $descriptor $defaultCtorDescriptor $mask " +
            (if (droppedParamDescriptors.isEmpty()) "-" else droppedParamDescriptors.joinToString(","))
    }
    // One line per value-class member bridge. Descriptors never contain a space.
    val valueClassMemberBridges = if (spec is ValueClassMemberBridgeRoot) spec.valueClassMemberBridges else []
    for ((name, descriptor, hostInternalName, hostName, underlyingFieldName, returnBridged, paramBridgedIndices) in valueClassMemberBridges) {
        val bridgeSuffix = if (returnBridged || paramBridgedIndices.isNotEmpty()) {
            " ${if (returnBridged) 1 else 0} " +
                (if (paramBridgedIndices.isEmpty()) "-" else paramBridgedIndices.sorted().joinToString(","))
        } else {
            ""
        }
        this += "valueclassmemberbridge ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            "${hostName.escapeSidecarName()} $underlyingFieldName$bridgeSuffix"
    }
    // One line per value-class erasure forwarder (an ORDINARY class's own member, never a value
    // class's own -- see valueclassmemberbridge above). Descriptors never contain a space.
    val valueClassErasureForwarders = if (spec is ValueClassErasureBridge) spec.valueClassErasureForwarders else []
    for ((name, descriptor, hostInternalName, hostName, boxedReturn) in valueClassErasureForwarders) {
        this += "valueclasserasureforwarder ${name.escapeSidecarName()} $descriptor $hostInternalName " +
            hostName.escapeSidecarName() + boxedReturnSuffix(boxedReturn)
    }
    // The erased-constructor access-widening descriptor, when this class's own primary constructor
    // erased a value-class parameter. Never contains a space.
    if (spec is ValueClassErasureBridge) {
        spec.erasedCtorDescriptor?.let { this += "erasedctor $it" }
    }
}.joinToString("\n", postfix = "\n")

/** Parses [text] back into a [RuntimeBackingSpec]. Inverse of [render]. */
companion fun RuntimeBackingSpec.parse(text: String): RuntimeBackingSpec {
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
    val valueClassMemberBridges = mutableListOf<ValueClassMemberBridge>()
    val valueClassErasureForwarders = mutableListOf<ValueClassErasureForwarder>()
    val varargCollisionDiagnostics = mutableListOf<String>()
    val interfaceInternalNames = mutableListOf<NonEmptyString>()
    var parent: NonEmptyString? = null
    var erasedCtorDescriptor: NonEmptyString? = null

    for (line in lines.drop(1)) {
        when {
            line.startsWith("kind ") -> {
                kind = line.removePrefix("kind ")
            }

            line.startsWith("root ") -> {
                root = line.removePrefix("root ")
            }

            line.startsWith("module ") -> {
                module = line.removePrefix("module ")
            }

            line.startsWith("simple ") -> {
                simple = line.removePrefix("simple ")
            }

            line.startsWith("accessor ") -> {
                val parts = line.removePrefix("accessor ").split(" ").map(NonEmptyString::invoke)
                require(parts.size == 2 || (parts.size == 3 && parts[2] == NES("mutable"))) {
                    "malformed accessor line '$line'"
                }
                accessors += Accessor(parts[0], parts[1], isMutable = parts.size == 3)
            }

            line.startsWith("entry ") -> {
                entries += NES(line.removePrefix("entry "))
            }

            line.startsWith("parent ") -> {
                parent = NES(line.removePrefix("parent "))
            }

            line.startsWith("interface ") -> {
                interfaceInternalNames += NES(line.removePrefix("interface "))
            }

            line.startsWith("forwarder ") -> {
                forwarders += parseForwarder(line, line.removePrefix("forwarder "))
            }

            // IDENTICAL 5-or-8-part (+vararg/mangled) shape to "forwarder " -- see
            // [SuspendForward]'s own KDoc for why this is a separate list/directive rather than
            // folded into "forwarder ".
            line.startsWith("suspendforwarder ") -> {
                suspendForwarders += parseForwarder(line, line.removePrefix("suspendforwarder "))
            }

            line.startsWith("collision ") -> {
                varargCollisionDiagnostics += line.removePrefix("collision ")
            }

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
                val droppedParamDescriptors = if (parts[6].isEmpty()) [] else parts[6].split(",").map { NES(it) }
                val [companionOuter, companionField] = suffixes[SidecarSuffixTag.COMPANION]
                    ?.let { it[0] to it[1] } ?: (null to null)
                val name = parts[0].unescapeSidecarName()
                defaultForwarders += DefaultForwarder(
                    name = name,
                    descriptor = parts[1],
                    hostInternalName = parts[2],
                    defaultMethodDescriptor = parts[3],
                    receiverSource = receiverSource,
                    mask = parts[4].toString().toInt(),
                    droppedParamDescriptors = droppedParamDescriptors,
                    companionOuterInternalName = companionOuter,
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
                        BoxedReturn(box, root, nullable == NES("1"))
                    },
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
                    descriptor = parts[1],
                    hostInternalName = parts[2],
                    realMethodName = parts[3].unescapeSidecarName(),
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuter,
                    companionFieldName = companionField,
                )
            }

            line.startsWith("directboxbridge ") -> {
                val parts = line.removePrefix("directboxbridge ").split(" ").map { it.toNonEmpty() }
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
                    descriptor = parts[1],
                    hostInternalName = parts[2],
                    hostName = parts[3].unescapeSidecarName(),
                    hostDescriptor = parts[4],
                    returnBridged = parts[5] == NES("1"),
                    paramBridgedIndices = paramBridgedIndices,
                    receiverSource = receiverSource,
                    companionOuterInternalName = companionOuter,
                    companionFieldName = companionField,
                )
            }

            line.startsWith("valueclassmemberbridge ") -> {
                val parts = line.removePrefix("valueclassmemberbridge ").split(" ")
                require(parts.size == 5 || parts.size == 7) { "malformed valueclassmemberbridge line '$line'" }
                valueClassMemberBridges += ValueClassMemberBridge(
                    name = NES(parts[0]).unescapeSidecarName(),
                    descriptor = NES(parts[1]),
                    hostInternalName = NES(parts[2]),
                    hostName = NES(parts[3]).unescapeSidecarName(),
                    underlyingFieldName = NES(parts[4]),
                    returnBridged = parts.getOrNull(5) == "1",
                    paramBridgedIndices = parts.getOrNull(6)
                        ?.takeIf { it != "-" }
                        ?.split(",")
                        ?.map { it.toInt() }
                        ?.toSet()
                        .orEmpty(),
                )
            }

            line.startsWith("valueclasserasureforwarder ") -> {
                val [boxedReturn, parts] = splitBoxedReturn(
                    line.removePrefix("valueclasserasureforwarder ").split(" ").map { NES(it) },
                )
                require(parts.size == 4) { "malformed valueclasserasureforwarder line '$line'" }
                valueClassErasureForwarders += ValueClassErasureForwarder(
                    name = parts[0].unescapeSidecarName(),
                    descriptor = parts[1],
                    hostInternalName = parts[2],
                    hostName = parts[3].unescapeSidecarName(),
                    boxedReturn = boxedReturn,
                )
            }

            line.startsWith("erasedctor ") -> {
                erasedCtorDescriptor = NES(line.removePrefix("erasedctor "))
            }

            line.startsWith("fieldforwarder ") -> {
                val parts = line.removePrefix("fieldforwarder ").split(" ")
                require(parts.size == 4) { "malformed fieldforwarder line '$line'" }
                fieldForwarders += FieldForwarder(
                    name = NES(parts[0]),
                    descriptor = NES(parts[1]),
                    fieldOwnerInternalName = NES(parts[2]),
                    fieldName = NES(parts[3]),
                )
            }

            line.startsWith("ctordefaultforward ") -> {
                val parts = line.removePrefix("ctordefaultforward ").split(" ")
                require(parts.size == 4) { "malformed ctordefaultforward line '$line'" }
                val droppedParamDescriptors = if (parts[3] == "-") [] else parts[3].split(",").map { NES(it) }
                ctorDefaultForwarders += CtorDefaultForwarder(
                    descriptor = NES(parts[0]),
                    defaultCtorDescriptor = NES(parts[1]),
                    mask = parts[2].toInt(),
                    droppedParamDescriptors = droppedParamDescriptors,
                )
            }

            line.startsWith("ctordefaultapply ") -> {
                val parts = line.removePrefix("ctordefaultapply ").split(" ")
                require(parts.size == 4) { "malformed ctordefaultapply line '$line'" }
                val droppedParamDescriptors = if (parts[3] == "-") [] else parts[3].split(",").map { NES(it) }
                ctorDefaultApplies += CtorDefaultForwarder(
                    descriptor = NES(parts[0]),
                    defaultCtorDescriptor = NES(parts[1]),
                    mask = parts[2].toInt(),
                    droppedParamDescriptors = droppedParamDescriptors,
                )
            }

            else -> {
                throw IllegalArgumentException("unknown kettle-backing directive in line '$line'")
            }
        }
    }

    val requiredRoot = NES(requireNotNull(root) { "kettle-backing text is missing a 'root' line" })
    // The line itself must be present (a genuine format error otherwise); an empty value after the
    // "module " prefix means "no module" -- see render's own comment on the same line.
    val moduleInternalName = requireNotNull(module) { "kettle-backing text is missing a 'module' line" }
        .ifEmpty { null }
        ?.toNonEmpty()
    val requiredSimple = NES(requireNotNull(simple) { "kettle-backing text is missing a 'simple' line" })

    return when (requireNotNull(kind) { "kettle-backing text is missing a 'kind' line" }) {
        KIND_CASE -> CaseClass(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
            accessors = accessors,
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
            ),
            parentInternalName = parent,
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
        )

        KIND_INTERFACE_STATIC_FORWARDERS -> InterfaceStaticForwarders(
            rootInternalName = requiredRoot,
            moduleInternalName = moduleInternalName,
            simpleName = requiredSimple,
        )

        else -> throw IllegalArgumentException("unknown kind '$kind'")
    }
}

private fun receiverToken(receiverSource: DefaultReceiverSource): NonEmptyString = when (receiverSource) {
    DefaultReceiverSource.NONE -> RECEIVER_NONE
    DefaultReceiverSource.ALOAD_THIS -> RECEIVER_ALOAD_THIS
    DefaultReceiverSource.GETSTATIC_INSTANCE -> RECEIVER_GETSTATIC_INSTANCE
    DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> RECEIVER_GETSTATIC_COMPANION_FIELD
    DefaultReceiverSource.LOAD_LEADING_PARAM -> RECEIVER_LOAD_LEADING_PARAM
}
