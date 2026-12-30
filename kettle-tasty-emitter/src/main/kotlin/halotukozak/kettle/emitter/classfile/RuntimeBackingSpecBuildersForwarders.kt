@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("RuntimeBackingSpecBuildersKt")
@file:JvmMultifileClass

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.VarargOverloadDisambiguation
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.AnyValRootForward
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.BoxedReturn
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CtorDefaultForwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DefaultForwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.DirectBoxBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.HostNameResolution
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.OperatorAlias
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassMemberBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassMemberBridgeRoot
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.model.scala3.startsWithIsPrefix
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.catchToNull
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replaceFirstChar
import halotukozak.kettle.util.substring
import halotukozak.kettle.util.toDescriptor

/** kotlinc's real marker FQN for a defaulted-constructor synthetic overload (javap-measured). */
private val DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR = JvmTypes.DEFAULT_CONSTRUCTOR_MARKER.asDescriptor()

/**
 * Builds one [DefaultForwarder] for [def] (a default-argument overload (a trailing run, or one
 * non-trailing drop) -- `def.synthesis` must be a [Scala3DefaultForward]; returns null otherwise, or when a
 * type is not descriptor-representable) that lands on [host], its own `<name>$default` real host.
 * The `$default` descriptor lists every original parameter in declaration order, interleaving
 * dropped ones at their [Scala3DefaultForward.mask] positions -- the same walk
 * [DefaultForwarderRuntimeBacking.emitBody] uses. [receiverSource] decides how the SEPARATE
 * `$default` receiver argument (if the original function is an instance member) is obtained; when
 * it needs one, [host] IS that receiver's static JVM type. Mirrors [facadeForwarders]'s own
 * never-throw contract: a computation failure drops just this one forwarder.
 */
internal fun buildDefaultForwarder(
    def: Scala3DefDef,
    host: JvmInternalName,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: JvmInternalName? = null,
    companionFieldName: NonEmptyString? = null,
    valueClassUnderlying: Scala3Param? = null,
): DefaultForwarder? = nullable {
    val forward = (def.synthesis as? Scala3DefaultForward).nn()
    // kotlinc erases a bounded type parameter to its bound, so the real `$default` host's
    // slots carry the bound, not Object -- an unbounded one still erases to Object.
    val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
    val facadeBounds = def.typeParams.associate { it.name to (it.scalaErasure ?: it.upperBound) }
    // A suspend function's compiled ABI appends the Continuation after the real parameters and
    // returns Object, both in the new method itself and in the `$default` it forwards to.
    val continuationType = def.suspendClause?.param?.type
    val returnType = if (continuationType != null) Scala3TypeRef.OBJECT else def.returnType
    val objectDescriptor = JvmTypes.OBJECT_DESCRIPTOR

    // A bridged position of the `$default` host takes the value class's underlying type, or bare Object for
    // kotlin.Result; keys are the original parameter indices, BRIDGE_RECEIVER or BRIDGE_RETURN.
    fun underlyingDescriptor(key: Int): String? =
        def.directBridgeUnderlying[key]?.let { JvmDescriptors.descriptorOf(it, typeParamBounds).toString() }
    val contextTypes = def.contextParams.map { it.type }
    val contextCount = contextTypes.size
    catchToNull {
        val descriptor = JvmDescriptors.methodDescriptor(
            contextTypes + listOfNotNull(def.receiverParam?.type) +
                def.params.map { if (it.isVararg) Scala3TypeRef.SCALA_IMMUTABLE_SEQ else it.type } +
                listOfNotNull(continuationType) +
                def.reifiedTagParams.map { it.type },
            returnType,
            facadeBounds,
        )
        val unboxedReceiverDescriptor = underlyingDescriptor(Scala3DefDef.BRIDGE_RECEIVER)
            ?.takeIf { receiverSource == DefaultReceiverSource.LOAD_LEADING_PARAM && def.directBridgeReceiver }
        val receiverDescriptor = when (receiverSource) {
            DefaultReceiverSource.NONE -> {
                ""
            }

            DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                // A bridged receiver with no underlying type is kotlin.Result, which `$default` takes as Object.
                unboxedReceiverDescriptor ?: objectDescriptor.takeIf { def.directBridgeReceiver }
                    ?: JvmDescriptors.descriptorOf(
                        // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                        @Suppress("ForbiddenMethodCall") requireNotNull(def.receiverParam) {
                            "${def.name}: LOAD_LEADING_PARAM needs a receiverParam"
                        }.type,
                        typeParamBounds,
                    )
            }

            else -> {
                valueClassUnderlying?.let {
                    val underlyingType = JvmDescriptors.descriptorOf(it.type, typeParamBounds)
                    CompanionFieldRuntimeBacking.unsignedUnderlying(underlyingType) ?: underlyingType
                } ?: host.asDescriptor()
            }
        }

        // kotlinc keeps a nullable value class over a primitive boxed, where the Scala type erases to Object.
        fun hostDescriptorOf(type: Scala3TypeRef): Descriptor {
            val hasNothing = JvmDescriptors.descriptorOf(type, typeParamBounds).hasScalaNothing
            return JvmDescriptors.descriptorOf(type, typeParamBounds, kotlincHost = type.isNullableAnyVal || hasNothing)
        }
        val totalCount = def.params.size + forward.droppedParams.size
        require(
            Integer.bitCount(forward.mask) == forward.droppedParams.size && forward.mask ushr totalCount == 0,
        ) {
            "${def.name}: mask ${forward.mask} does not describe ${forward.droppedParams.size} dropped of $totalCount params"
        }
        var suppliedIdx = 0
        var droppedIdx = 0
        val leadingReceiver = receiverSource == DefaultReceiverSource.LOAD_LEADING_PARAM
        val ownOffset = contextCount + if (leadingReceiver) 1 else 0
        val valueClassArgIndices = mutableSetOf<Int>()
        if (unboxedReceiverDescriptor != null) valueClassArgIndices += contextCount
        val droppedHostDescriptors = mutableListOf<Descriptor>()
        val fullParamDescriptors = (0 until totalCount).joinToString("") { i ->
            if (forward.mask and (1 shl i) != 0) {
                val type = forward.droppedParams[droppedIdx++].type
                val hostDescriptor = if (i in forward.droppedDirectResultIndices) {
                    underlyingDescriptor(i) ?: objectDescriptor
                } else {
                    hostDescriptorOf(type).toString()
                }
                droppedHostDescriptors += hostDescriptor.toDescriptor()
                hostDescriptor
            } else {
                val index = suppliedIdx++
                if (index in def.directBridgeParamIndices) {
                    underlyingDescriptor(i)?.also { valueClassArgIndices += ownOffset + index } ?: objectDescriptor
                } else {
                    hostDescriptorOf(def.params[index].type)
                }
            }
        }
        val continuationDescriptor = continuationType?.let { JvmDescriptors.descriptorOf(it, typeParamBounds) } ?: ""
        val bridgedReturn = continuationType == null && def.directBridgeReturn
        val underlyingReturn = underlyingDescriptor(Scala3DefDef.BRIDGE_RETURN)?.takeIf { bridgedReturn }
        val contextDescriptors = contextTypes.joinToString("") { hostDescriptorOf(it).toString() }
        val leadingDescriptors = if (leadingReceiver) {
            "$contextDescriptors$receiverDescriptor"
        } else {
            "$receiverDescriptor$contextDescriptors"
        }
        // kotlinc's static `constructor-impl$default` of a value class ends in the constructor marker, not `Object`.
        val markerDescriptor = if (def.jvmMethodName == JvmNames.CONSTRUCTOR_IMPL) {
            DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR
        } else {
            JvmTypes.OBJECT_DESCRIPTOR
        }
        val defaultMethodDescriptor = "($leadingDescriptors$fullParamDescriptors$continuationDescriptor" +
            "I$markerDescriptor)" +
            (
                if (bridgedReturn) {
                    underlyingReturn ?: objectDescriptor
                } else {
                    hostDescriptorOf(returnType)
                }
            )
        DefaultForwarder(
            name = scalaJvmName(def.targetName ?: def.name),
            descriptor = descriptor,
            hostInternalName = host,
            defaultMethodDescriptor = defaultMethodDescriptor.toDescriptor(),
            receiverSource = receiverSource,
            mask = forward.mask,
            droppedParamDescriptors = droppedHostDescriptors,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
            hostName = if (def.valueClassMangledHost) def.hostSourceName ?: def.name else def.jvmMethodName ?: def.name,
            isSuspend = continuationType != null,
            hostNameResolution = if (def.valueClassMangledHost || valueClassUnderlying != null) {
                HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED
            } else {
                HostNameResolution.EXACT
            },
            underlyingFieldName = valueClassUnderlying?.name,
            boxedReturn = def.boxedReturn(),
            reifiedClassParams = def.reifiedClassParams,
            reifiedKTypeParams = def.reifiedKTypeParams,
            valueClassArgIndices = valueClassArgIndices,
            valueClassReturn = underlyingReturn != null,
            contextCount = contextCount,
            reifiedDelegateDescriptor = def.reifiedDelegateDescriptor,
            reifiedDelegatesToOverload = def.reifiedDelegatesToOverload,
        )
    }
}

/** The adapters of [classDef]'s own [Scala3DefDef.usingLast] members, or null when it declares none. */
internal fun usingLastSpec(
    classDef: Scala3ClassDef,
    root: JvmInternalName,
    simpleName: NonEmptyString,
): RuntimeBackingSpec.UsingLastRoot? = nullable {
    // A class type parameter in a member's signature erases to its bound, which the descriptors are computed from.
    val adapters = usingLastAdapters(
        classDef.methods.map { it.copy(typeParams = classDef.typeParams + it.typeParams) },
        linkedName = { it.targetName?.toString() ?: it.name.toString() },
        facadeName = { def ->
            // Every backing that adds a method to the class names it after the def; a plain member is the host.
            val added = def.synthesis is Scala3DefaultForward || def.hasDirectBridge ||
                def.reifiedClassParams.isNotEmpty()
            if (added) {
                def.targetName?.toString() ?: def.name.toString()
            } else {
                def.jvmMethodName?.toString() ?: def.name.toString()
            }
        },
    )
    assume(adapters.isNotEmpty())
    RuntimeBackingSpec.UsingLastRoot(
        rootInternalName = root,
        moduleInternalName = null,
        simpleName = simpleName,
        adapters = adapters,
    )
}

/** The spec replaying the `reified` members of [classDef] on its own class, or null when it declares none. */
internal fun reifiedMemberSpec(
    classDef: Scala3ClassDef,
    root: JvmInternalName,
    simpleName: NonEmptyString,
): RuntimeBackingSpec.ReifiedMemberRoot? = nullable {
    // A class type parameter in a member's signature erases to its bound, which the descriptors are computed from.
    val reified = classDef.methods
        .filter { it.reifiedClassParams.isNotEmpty() }
        .map { it.copy(typeParams = classDef.typeParams + it.typeParams) }
    assume(reified.isNotEmpty())
    RuntimeBackingSpec.ReifiedMemberRoot(
        rootInternalName = root,
        moduleInternalName = null,
        simpleName = simpleName,
        forwarders = reified.filter { it.synthesis == null && !it.hasDirectBridge }.mapNotNull {
            buildReifiedMember(it, root)
        },
        defaultForwarders = reified.mapNotNull {
            buildDefaultForwarder(it, host = root, receiverSource = DefaultReceiverSource.ALOAD_THIS)
        },
    )
}

private fun buildReifiedMember(def: Scala3DefDef, root: JvmInternalName): RuntimeBackingSpec.Forwarder? = nullable {
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    RuntimeBackingSpec.Forwarder(
        name = scalaJvmName(def.name),
        descriptor = descriptors.facade,
        hostDescriptor = descriptors.host,
        hostInternalName = root,
        hostIsStatic = false,
        hostName = if (def.valueClassMangledHost) def.hostSourceName ?: def.name else def.jvmMethodName ?: def.name,
        hostNameResolution =
            if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
        reifiedClassParams = def.reifiedClassParams,
        reifiedKTypeParams = def.reifiedKTypeParams,
    )
}

/** The Kotlin method name an operator alias forwards to, or null for every other def. */
internal val Scala3DefDef.aliasedMethodName: NonEmptyString? get() = (synthesis as? Scala3OperatorAlias)?.realMethodName

/**
 * True for an operator alias of a method whose host is name-mangled or whose positions are bridged. Such an alias
 * keeps its primary's markers and is backed by the same kind of entry as the primary (a direct box bridge or a
 * value-class member bridge), never by a plain [OperatorAlias] or an ordinary forwarder, whose descriptor and host
 * name the real class does not declare.
 */
internal val Scala3DefDef.isBackedLikePrimary: Boolean
    get() = synthesis is Scala3OperatorAlias &&
        (valueClassMangledHost || valueClassMemberBridge || hasDirectBridge)

/**
 * Builds one [OperatorAlias] for [def] (a synthesized operator-alias forwarder -- `def.synthesis`
 * must be a [Scala3OperatorAlias] -- or a member whose name is not a plain identifier, see
 * [encodedNameForwardDescriptor]; returns null otherwise, or when a type is not descriptor-representable) that
 * lands on [host], the real class declaring the alias's plain-named method. [def]'s own
 * `name`/`params`/`returnType` are IDENTICAL to that real method's (see [Scala3OperatorAlias]'s
 * own KDoc), so unlike [buildDefaultForwarder] this new method's descriptor is the SAME as the real
 * method's -- the receiver of a member-extension operator and the trailing `Continuation` of a suspend one
 * included, no mask/marker suffix. Mirrors [facadeForwarders]'s own
 * never-throw contract: a computation failure drops just this one alias.
 */
internal fun buildOperatorAlias(
    def: Scala3DefDef,
    host: JvmInternalName,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: JvmInternalName? = null,
    companionFieldName: NonEmptyString? = null,
): OperatorAlias? = nullable {
    assume(!def.isBackedLikePrimary)
    val operatorRealName = def.aliasedMethodName
    val encodedMemberDescriptor = ifOrNull(operatorRealName == null) { encodedNameForwardDescriptor(def) }
    assume(operatorRealName != null || encodedMemberDescriptor != null)
    val descriptor = encodedMemberDescriptor ?: catchToNull { operatorAliasDescriptor(def) }.nn()
    return catchToNull {
        OperatorAlias(
            name = scalaJvmName(def.name),
            descriptor = descriptor,
            hostInternalName = host,
            // Target the real @JvmName-compiled method name, falling back to the
            // Kotlin operator name (realName) for every non-diverging alias.
            realMethodName = def.jvmMethodName ?: operatorRealName ?: def.name,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
        )
    }
}

/**
 * The descriptor of [def]'s real operator method. A member-extension operator or a suspend one is compiled by
 * kotlinc with the receiver as a leading parameter and a trailing `Continuation`, so the descriptor then comes
 * from [VarargOverloadDisambiguation.descriptorsOf]; every other operator is described by its own parameters.
 */
private fun operatorAliasDescriptor(def: Scala3DefDef): Descriptor? = nullable {
    if (def.receiverParam != null || def.suspendClause != null) {
        VarargOverloadDisambiguation.descriptorsOf(def).nn().host
    } else {
        // A type parameter erases to its bound, so `fun <E : Element> get(key: Key<E>): E` is `(Key)Element`; where
        // the Scala and Kotlin erasures differ the plain descriptor below is kept.
        // A `Nothing` makes them differ too, and [buildErasureOverload] backs that alias, so no plain one is built.
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        assume(descriptors == null || descriptors.facade == descriptors.host || !descriptors.facade.hasScalaNothing)
        descriptors?.takeIf { it.facade == it.host }?.host
            ?: JvmDescriptors.methodDescriptor(def.params.map { it.type }, def.returnType)
    }
}

/**
 * The descriptor shared by [def] and its real host method when [def] is an unsynthesized, directly
 * forwardable member whose name is not a plain identifier -- scalac compiles a call to it under the
 * encoded name [scalaJvmName], which the real class does not declare, so a forwarder under that name is
 * added. Null for every other def, for a shape whose facade and host descriptors differ or whose host
 * name is mangled, and for a name kotlinc itself mangled with the value-class `-impl` suffix: that name
 * belongs to a static helper with a different descriptor, not to a user-declared member.
 */
private fun encodedNameForwardDescriptor(def: Scala3DefDef): Descriptor? = nullable {
    assume(def.synthesis == null && def.name != CONSTRUCTOR_NAME && scalaJvmName(def.name) != def.name)
    assume(!def.valueClassMangledHost && !def.valueClassMemberBridge)
    assume(def.jvmMethodName?.endsWith("-impl") != true)
    assume(!def.directBridgeReturn && def.directBridgeParamIndices.isEmpty() && !def.directBridgeReceiver)
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    assume(descriptors.facade == descriptors.host)
    descriptors.facade
}

private val Descriptor.hasScalaNothing: Boolean
    get() = JvmTypes.SCALA_NOTHING_DESCRIPTORS.any { it.toString() in toString() }

/**
 * True when the author named the real JVM method with a leading hyphen (`@JvmName("-read")`). Scala encodes that
 * name as `$minusread`, which the class file does not declare, so a method under the encoded name is added.
 */
private val Scala3DefDef.hasLeadingHyphenJvmName: Boolean
    get() = synthesis == null && jvmMethodName?.startsWith('-') == true

/**
 * True for a primary member whose real JVM name differs from the one Scala sees and that has no `@targetName` of its
 * own to reach the real method. A hyphen after the first character is kotlinc's value-class mangle, not an author's
 * `@JvmName`.
 */
private val Scala3DefDef.isRenamedByJvmName: Boolean
    get() = hasLeadingHyphenJvmName || hasPlainRename

private val Scala3DefDef.hasPlainRename: Boolean
    get() = synthesis == null && targetName == null && jvmMethodName != null && jvmMethodName != name &&
        '-' !in jvmMethodName.toString().drop(1)

/** The name Scala calls this member by: a leading-hyphen `@JvmName` is linked through its `@targetName`. */
private val Scala3DefDef.linkedName: NonEmptyString
    get() = if (hasLeadingHyphenJvmName) targetName ?: name else name

/**
 * Builds the [RuntimeBackingSpec.ErasureOverload] for [def], an ordinary member of a class or interface whose
 * Scala-visible descriptor differs from the real host member's, because a type parameter erases to a different
 * bound in Scala than in kotlinc ([halotukozak.kettle.model.scala3.Scala3TypeParam.scalaErasure]) or a `Nothing`
 * is called as `scala.runtime.Nothing$` where kotlinc has `Void`, or because `@JvmName` renamed the real member. Null
 * for every other def: a synthesized one, a constructor, a suspend, vararg, reified, value-class or direct-box shape
 * (each has its own backing and its own descriptor rules), and a def whose two descriptors and names agree. Never throws: a type that has no descriptor drops just this one entry.
 */
internal fun buildErasureOverload(def: Scala3DefDef): RuntimeBackingSpec.ErasureOverload? = nullable {
    assume(def.name != CONSTRUCTOR_NAME && def.suspendClause == null)
    assume(!def.valueClassMangledHost && !def.valueClassMemberBridge)
    assume(def.reifiedClassParams.isEmpty() && def.reifiedTagParams.isEmpty())
    assume(!def.directBridgeReturn && def.directBridgeParamIndices.isEmpty() && !def.directBridgeReceiver)
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    assume(descriptors.varargElementInternalName == null)
    // kotlinc compiles `Nothing` to `Void`, scalac calls it as `scala.runtime.Nothing$`.
    val returnsNothing = descriptors.facade.hasScalaNothing
    // An operator alias is plain-backed everywhere except where `Nothing` makes its descriptor differ from the host's.
    assume(if (def.synthesis is Scala3OperatorAlias) returnsNothing else def.synthesis == null)
    // A member kotlinc compiled under another name than the one Scala calls needs its overload even where the descriptors agree.
    val renamed = def.isRenamedByJvmName
    assume(def.typeParams.any { it.scalaErasure != null } || returnsNothing || renamed)
    assume(renamed || descriptors.facade != descriptors.host)
    RuntimeBackingSpec.ErasureOverload(
        name = scalaJvmName(def.linkedName),
        descriptor = descriptors.facade,
        hostName = def.jvmMethodName ?: def.aliasedMethodName ?: def.name,
        hostDescriptor = descriptors.host,
    )
}

/**
 * The overloads a Scala caller of [cls] links against when a class type parameter has several interface bounds and
 * dotc erases it to a different one than kotlinc: the primary constructor, each property accessor and each member that
 * mentions the parameter, with the descriptor scalac derives from the Scala erasure. Empty when no class type
 * parameter carries a [halotukozak.kettle.model.scala3.Scala3TypeParam.scalaErasure]. An overload with the signature of
 * a member the class declares itself (`pick(T)` beside `pick(Serializable)`) is left out: the declared member keeps it.
 */
internal fun buildClassErasureOverloads(cls: Scala3ClassDef): List<RuntimeBackingSpec.ErasureOverload> {
    if (cls.typeParams.none { it.scalaErasure != null }) return []
    val members = cls.methods.map { it.copy(typeParams = cls.typeParams + it.typeParams) }
    val reducedConstructors = members.filter { it.name == CONSTRUCTOR_NAME && it.synthesis is Scala3DefaultForward }
    val overloads = listOfNotNull(buildConstructorErasureOverload(cls, cls.ctorParams)) +
        reducedConstructors.mapNotNull { buildConstructorErasureOverload(cls, it.params) } +
        cls.values.flatMap { buildAccessorErasureOverloads(it, cls) } +
        members.mapNotNull { buildErasureOverload(it) }
    val declared = members.mapNotNullTo(mutableSetOf()) { hostSignatureOf(it) }
    return overloads.filterNot { it.name to it.descriptor in declared }
}

/** The name and descriptor [def] has on the host class, or null when no descriptor can be built. */
private fun hostSignatureOf(def: Scala3DefDef): Pair<NonEmptyString, Descriptor>? = nullable {
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    (def.jvmMethodName ?: def.aliasedMethodName ?: def.name) to descriptors.host
}

internal val Scala3ClassDef.hostBounds: Map<NonEmptyString, Scala3TypeRef>
    get() = typeParams.associate { it.name to it.upperBound }

internal val Scala3ClassDef.facadeBounds: Map<NonEmptyString, Scala3TypeRef>
    get() = typeParams.associate { it.name to (it.scalaErasure ?: it.upperBound) }

private fun buildConstructorErasureOverload(
    cls: Scala3ClassDef,
    params: List<Scala3Param>,
): RuntimeBackingSpec.ErasureOverload? = nullable {
    assume(!cls.isTrait && !cls.isValueClass && !cls.constructorIsPrivate && !cls.valueClassErasedCtor)
    assume(cls.genericValueClassCtorParams.isEmpty() && params.none { it.isVararg })
    val hostBounds = cls.hostBounds
    val facadeBounds = cls.facadeBounds
    val types = params.map { it.type }
    val host = catchToNull {
        JvmDescriptors.methodDescriptor(types, Scala3TypeRef.UNIT, hostBounds, kotlincHost = true)
    }.nn()
    val facade = catchToNull { JvmDescriptors.methodDescriptor(types, Scala3TypeRef.UNIT, facadeBounds) }.nn()
    assume(facade != host)
    RuntimeBackingSpec.ErasureOverload(
        name = CONSTRUCTOR_NAME,
        descriptor = facade,
        hostName = CONSTRUCTOR_NAME,
        hostDescriptor = host,
    )
}

/** The getter, and for a `var` the setter, of [value] under the names scalac links against. */
private fun buildAccessorErasureOverloads(
    value: Scala3ValDef,
    cls: Scala3ClassDef,
): List<RuntimeBackingSpec.ErasureOverload> {
    if (value.isAbstract || value.valueClassMemberBridge || value.directBridgeGetter) return []
    val hostBounds = cls.hostBounds
    val facadeBounds = cls.facadeBounds

    fun overload(
        name: NonEmptyString,
        hostName: NonEmptyString,
        parameters: List<Scala3TypeRef>,
        returnType: Scala3TypeRef,
    ) = nullable {
        val host = catchToNull {
            JvmDescriptors.methodDescriptor(parameters, returnType, hostBounds, kotlincHost = true)
        }.nn()
        val facade = catchToNull { JvmDescriptors.methodDescriptor(parameters, returnType, facadeBounds) }.nn()
        assume(facade != host)
        RuntimeBackingSpec.ErasureOverload(name, facade, hostName, host)
    }
    // A `@JvmField` property has no accessor of kotlinc's own; the plain accessors written before the overloads
    // are applied declare the Scala-named ones the overloads delegate to.
    val fieldOnly = value.jvmGetterName == null && value.jvmFieldName != null
    val getterName = scalaJvmName(value.targetName ?: value.name)
    val setterName = scalaJvmName(NES("${value.name}_="))
    return listOfNotNull(
        overload(
            getterName,
            if (fieldOnly) getterName else value.jvmGetterName ?: kotlinGetterName(value.name),
            [],
            value.type,
        ),
        ifOrNull(value.isMutable) {
            overload(
                setterName,
                if (fieldOnly) setterName else kotlinSetterName(value.name),
                [value.type],
                Scala3TypeRef.UNIT,
            )
        },
    )
}

/**
 * Builds the [RuntimeBackingSpec.ErasureOverload] of a class member's repeated-parameter twin [def]: a method of the
 * name and clause order the twin links to, taking a `Seq` where the array twin of [def] takes the host array and
 * calling it. Null when a descriptor cannot be built.
 */
internal fun buildRepeatedOverload(def: Scala3DefDef): RuntimeBackingSpec.ErasureOverload? = nullable {
    val last = def.params.lastOrNull().nn()
    assume(last.isVararg)
    val twin = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    val arrayTwin = def.copy(params = def.params.dropLast(1) + last.copy(isVararg = false))
    val array = catchToNull { VarargOverloadDisambiguation.descriptorsOf(arrayTwin) }.nn()
    val declared = def.targetName?.toString() ?: def.name.toString()
    val name = if (def.name == CONSTRUCTOR_NAME) {
        CONSTRUCTOR_NAME
    } else {
        scalaJvmName(NES(if (def.usingLast) usingLastJvmName(declared) else declared))
    }
    val valueCount = def.params.size + if (def.receiverParam != null) 1 else 0

    fun linked(descriptor: Descriptor) =
        if (def.usingLast) usingLastDescriptor(descriptor, def.contextParams.size, valueCount) else descriptor
    RuntimeBackingSpec.ErasureOverload(
        name = name,
        descriptor = linked(twin.facade),
        hostName = name,
        hostDescriptor = linked(array.facade),
    )
}

/**
 * Builds one [ValueClassMemberBridge] for [def] (`def.valueClassMemberBridge`; returns null when
 * unmarked, or when a type is not descriptor-representable). [underlyingFieldName] is the value
 * class's own single constructor parameter's name, read by [ValueClassMemberBridgeRuntimeBacking]
 * only for the shape-1 (static-twin) fallback. Mirrors [buildDirectBoxBridge]'s own never-throw
 * contract: a computation failure drops just this one bridge.
 *
 * `hostName` is ALWAYS [def]'s own plain, unmangled Kotlin source name (for an operator alias, the real operator
 * method's name, since [def]'s own name is the symbolic one) -- deliberately NEVER
 * `def.jvmMethodName` (unlike every other builder in this file, which needs the real, already-known
 * exact host name for a direct-match forwarder). [ValueClassMemberBridge.hostName]'s own contract is
 * "name PREFIX of the real target (`<hostName>-impl` or `<hostName>-<hash>`)" --
 * [ValueClassMemberBridgeRuntimeBacking.resolve] discovers the real mangled suffix itself via an ASM
 * prefix scan. On the metadata front-end path, `def.jvmMethodName` already carries the FULL real
 * mangled name (metadata's own `KmFunction.signature.name`, e.g. `"plus-LRDsOJo"` for real
 * `kotlin.time.Duration.plus`) -- passing that straight through as `hostName` would make the scan
 * look for a second, nonexistent `"plus-LRDsOJo-"` prefix and skip every real Duration bridge
 * (measured against the real derived-stdlib slice over the real `kotlin.time.Duration` class).
 */
internal fun buildValueClassMemberBridge(
    def: Scala3DefDef,
    host: JvmInternalName,
    underlyingFieldName: NonEmptyString,
): ValueClassMemberBridge? = if (!def.valueClassMemberBridge || (def.synthesis != null && !def.isBackedLikePrimary)) {
    null
} else {
    catchToNull {
        val leadingCount = def.contextParams.size + (if (def.receiverParam != null) 1 else 0)
        val receiverIndex = def.contextParams.size
        val bridgedParams = def.directBridgeParamIndices.map { it + leadingCount } +
            listOfNotNull(receiverIndex.takeIf { def.directBridgeReceiver })
        VarargOverloadDisambiguation.descriptorsOf(def)?.let { descriptors ->
            ValueClassMemberBridge(
                name = scalaJvmName(def.name),
                descriptor = descriptors.facade,
                hostInternalName = host,
                hostName = def.hostSourceName ?: def.aliasedMethodName ?: def.name,
                underlyingFieldName = underlyingFieldName,
                returnBridged = def.directBridgeReturn,
                paramBridgedIndices = bridgedParams.toSet(),
                hostDescriptor = if (def.bridgesGenericValueClass()) {
                    genericHostDescriptor(def, descriptors.facade, bridgedParams.toSet(), leadingCount)
                } else {
                    ifOrNull(def.mentionsNullableAnyVal() && bridgedParams.isEmpty() && !def.directBridgeReturn) {
                        memberDescriptor(def, kotlincHost = true)
                    }
                },
            )
        }
    }
}

/**
 * The root method a default-argument overload of a member of a value class derived as `AnyVal` forwards to: the
 * instance method [buildDefaultForwarder] patches onto [host], named and described like the overload. Null for any
 * other def.
 */
internal fun buildAnyValRootForward(
    def: Scala3DefDef,
    host: JvmInternalName,
    underlying: Scala3Param,
): AnyValRootForward? = ifOrNull(def.valueClassMemberBridge && def.synthesis is Scala3DefaultForward) {
    buildDefaultForwarder(def, host, DefaultReceiverSource.ALOAD_THIS, valueClassUnderlying = underlying)
        ?.let { AnyValRootForward(it.name, it.descriptor) }
}

/**
 * The descriptor kotlinc compiled [def]'s member to, minus the receiver: [facade] with the erased underlying type
 * at every bridged position, `Object` where the underlying type is not known.
 */
private fun genericHostDescriptor(
    def: Scala3DefDef,
    facade: Descriptor,
    bridgedIndices: Set<Int>,
    leadingCount: Int,
): Descriptor {
    val type = Type.getMethodType(facade)

    fun underlyingAt(key: Int) =
        def.directBridgeUnderlying[key]?.let(JvmDescriptors::descriptorOf) ?: JvmTypes.OBJECT_DESCRIPTOR

    val params = type.argumentTypes.mapIndexed { index, argType ->
        if (index in bridgedIndices) underlyingAt(index - leadingCount) else argType.descriptor
    }
    val returnDescriptor = if (def.directBridgeReturn) {
        underlyingAt(Scala3DefDef.BRIDGE_RETURN)
    } else {
        type.returnType.descriptor
    }
    return Descriptor("(${params.joinToString("")})$returnDescriptor")
}

/**
 * [buildValueClassMemberBridge]'s property-getter sibling: a zero-arg bridge for [value]
 * (`value.valueClassMemberBridge`; returns null when unmarked, or when the type is not
 * descriptor-representable) -- same two-shape resolution
 * ([ValueClassMemberBridgeRuntimeBacking.resolve] doesn't distinguish a property getter from a
 * zero-arg method; both are just a zero-arg [ValueClassMemberBridge.descriptor]). [resolve] matches
 * `"<hostName>-<hash>"` by PREFIX, so `hostName` must be the real getter's UNMANGLED base name --
 * `kotlinGetterName(value.name)` ("absoluteValue" -> "getAbsoluteValue"), never [value]'s own
 * [Scala3ValDef.jvmGetterName] (already the FULL real name INCLUDING the mangle hash, e.g.
 * `getAbsoluteValue-UwyO8pc` for real `kotlin.time.Duration` -- using it here would have `resolve`
 * search for a second, nonexistent hash suffix appended after the first).
 */
internal fun buildValueClassMemberBridge(
    value: Scala3ValDef,
    host: JvmInternalName,
    underlyingFieldName: NonEmptyString,
): ValueClassMemberBridge? = ifOrNull(value.valueClassMemberBridge) {
    catchToNull {
        val underlying = value.directBridgeUnderlying.takeUnless { value.directBridgeGetter }
        ValueClassMemberBridge(
            name = value.name,
            descriptor = JvmDescriptors.methodDescriptor([], value.type),
            hostInternalName = host,
            hostName = kotlinGetterName(value.name),
            underlyingFieldName = underlyingFieldName,
            returnBridged = underlying != null,
            hostDescriptor = underlying?.let { JvmDescriptors.methodDescriptor([], it) },
        )
    }
}

/**
 * Builds the bridge for a property of a value class ([value]`.directBridgeGetter`; null when unmarked or not
 * descriptor-representable): a getter named like the property that returns the box class, calling the real getter
 * -- `getName` or `getName-<hash>`, returning the erased underlying type -- and boxing its result.
 */
internal fun buildGetterBridge(
    value: Scala3ValDef,
    host: JvmInternalName,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: JvmInternalName? = null,
    companionFieldName: NonEmptyString? = null,
): DirectBoxBridge? = ifOrNull(value.directBridgeGetter) {
    catchToNull {
        DirectBoxBridge(
            name = value.name,
            descriptor = JvmDescriptors.methodDescriptor([], value.type),
            hostInternalName = host,
            hostName = value.jvmGetterName ?: kotlinGetterName(value.name),
            hostDescriptor = value.directBridgeUnderlying
                ?.let { JvmDescriptors.methodDescriptor([], it) }
                ?: JvmNames.NO_ARG_OBJECT_DESCRIPTOR,
            returnBridged = true,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
        )
    }
}

/**
 * [buildGetterBridge]'s write side for a `var`: unboxes the value and calls the real, name-mangled setter, which takes
 * the erased underlying type, or `Object` for a generic value class.
 */
internal fun buildSetterBridge(
    value: Scala3ValDef,
    host: JvmInternalName,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: JvmInternalName? = null,
    companionFieldName: NonEmptyString? = null,
): DirectBoxBridge? = ifOrNull(value.isMutable && value.directBridgeGetter) {
    catchToNull {
        DirectBoxBridge(
            name = scalaJvmName(NES("${value.name}_=")),
            descriptor = JvmDescriptors.methodDescriptor([value.type], Scala3TypeRef.UNIT),
            hostInternalName = host,
            hostName = kotlinSetterName(value.name),
            hostDescriptor = value.directBridgeUnderlying
                ?.let { JvmDescriptors.methodDescriptor([it], Scala3TypeRef.UNIT) }
                ?: Descriptor("(Ljava/lang/Object;)V"),
            returnBridged = false,
            paramBridgedIndices = setOf(0),
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
        )
    }
}

/**
 * Builds one [DirectBoxBridge] for [def] (`def.directBridgeReturn` and/or
 * `def.directBridgeParamIndices` and/or `def.directBridgeReceiver` set; returns null when none of
 * the three markers is set, or when a type is not descriptor-representable) that lands on [host].
 * [def]'s own `descriptor` is the TASTY-declared shape, built over the FULL
 * context+receiver+params+trailing parameter list -- the same order
 * `VarargOverloadDisambiguation.descriptorsOf` builds a real host descriptor in -- with real
 * `kotlin.Result[T]` at every bridged position; `hostDescriptor` substitutes `Ljava/lang/Object;` at
 * exactly those same positions, matching kotlinc's own real, measured direct-position ABI. Omits
 * `typeParamBounds` exactly like the pre-existing return/param computation did -- a bounded method
 * type parameter at a bridged position is a recorded, pre-existing residual, not fixed here. Mirrors
 * [facadeForwarders]'s own never-throw contract: a computation failure drops just this one bridge.
 */
internal fun buildDirectBoxBridge(
    def: Scala3DefDef,
    host: JvmInternalName,
    receiverSource: DefaultReceiverSource,
    companionOuterInternalName: JvmInternalName? = null,
    companionFieldName: NonEmptyString? = null,
    ownerTypeParams: List<Scala3TypeParam> = [],
): DirectBoxBridge? = nullable {
    assume(def.hasDirectBridge || def.anyValDispatch)
    catchToNull {
        val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
        val all = leading + def.params.map { it.type } + listOfNotNull(def.suspendClause?.param?.type)
        val bridged = def.directBridgeContextIndices +
            (if (def.directBridgeReceiver) setOf(def.contextParams.size) else emptySet()) +
            def.directBridgeParamIndices.map { it + leading.size }
        val varargDescriptors = VarargOverloadDisambiguation
            .descriptorsOf(def)
            ?.takeIf { it.varargElementInternalName != null }
        // A suspend def returns `T | CoroutineSuspended`, which erases to Object, and so does its real host.
        val returnType = if (def.suspendClause != null) Scala3TypeRef.OBJECT else def.returnType
        val facadeBounds = (ownerTypeParams + def.typeParams).associate {
            it.name to (it.scalaErasure ?: it.upperBound)
        }
        val descriptor = varargDescriptors?.facade
            ?: JvmDescriptors.methodDescriptor(all + def.reifiedTagParams.map { it.type }, returnType, facadeBounds)
        val receiverOffset = def.contextParams.size
        // kotlinc erases a bounded type parameter to its bound, also as a vararg element (`R...` is `Bound[]`).
        val typeParamBounds = (ownerTypeParams + def.typeParams).associate { it.name to it.upperBound }
        val hostParamDescriptors = all.mapIndexed { index, type ->
            if (index in bridged) {
                val key = when {
                    index in def.directBridgeContextIndices -> Scala3DefDef.contextBridgeKey(index)
                    def.directBridgeReceiver && index == receiverOffset -> Scala3DefDef.BRIDGE_RECEIVER
                    else -> index - leading.size
                }
                def.directBridgeUnderlying[key]?.let(JvmDescriptors::descriptorOf) ?: JvmTypes.OBJECT_DESCRIPTOR
            } else {
                JvmDescriptors.descriptorOf(type, typeParamBounds)
            }
        }
        val hostReturnDescriptor = if (def.directBridgeReturn) {
            def.directBridgeUnderlying[Scala3DefDef.BRIDGE_RETURN]?.let(JvmDescriptors::descriptorOf)
                ?: JvmTypes.OBJECT_DESCRIPTOR
        } else {
            JvmDescriptors.descriptorOf(returnType, typeParamBounds)
        }
        val hostDescriptor = "(${hostParamDescriptors.joinToString("")})$hostReturnDescriptor"
        DirectBoxBridge(
            name = scalaJvmName(def.targetName ?: def.name),
            descriptor = descriptor,
            hostInternalName = host,
            // An operator alias is named by its symbolic Scala name, so its host is the real operator method's name.
            hostName = if (def.valueClassMangledHost && def.bridgesGenericValueClass()) {
                def.jvmMethodName ?: def.hostSourceName ?: def.aliasedMethodName ?: def.name
            } else {
                def.jvmMethodName ?: def.aliasedMethodName ?: def.name
            },
            hostDescriptor = hostDescriptor.toDescriptor(),
            returnBridged = def.directBridgeReturn,
            paramBridgedIndices = bridged,
            receiverSource = receiverSource,
            companionOuterInternalName = companionOuterInternalName,
            companionFieldName = companionFieldName,
            varargElementInternalName = varargDescriptors?.varargElementInternalName,
            returnNullable = def.directBridgeReturnNullable,
            paramNullableIndices = def.directBridgeNullableParamIndices.map { it + leading.size }.toSet(),
            reifiedClassParams = def.reifiedClassParams,
            reifiedKTypeParams = def.reifiedKTypeParams,
            boxedReturn = def.boxedReturn(),
            hostMangled = def.anyValDispatch,
        )
    }
}

/** The box step of a suspend member returning a non-null `kotlin.Result`, whose host returns the raw value. */
internal fun Scala3DefDef.boxedResultReturn(): BoxedReturn? = ifOrNull(
    suspendClause != null && valueClassMangledHost && directBridgeReturn && returnType.isKotlinResult(),
) {
    BoxedReturn(JvmTypes.KOTLIN_RESULT, JvmTypes.OBJECT_DESCRIPTOR, false)
}

internal fun Scala3TypeRef.isKotlinResult(): Boolean = packageName == NES("kotlin") && simpleName == NES("Result")

/**
 * True when a bridged position of this def is a generic value class rather than `kotlin.Result`: the real host
 * is then `hostName` or `hostName-<hash>` and its bridged positions erase to the underlying type, so it is
 * resolved against the real class instead of matched by the exact computed key.
 */
internal fun Scala3DefDef.bridgesGenericValueClass(): Boolean {
    val bridged = listOfNotNull(
        returnType.takeIf { directBridgeReturn },
        receiverParam?.type?.takeIf { directBridgeReceiver },
    ) + directBridgeContextIndices.map { contextParams[it].type } + directBridgeParamIndices.map { params[it].type }
    return bridged.any { !it.isKotlinResult() }
}

/**
 * The box step of a suspend [def] returning a value class over a reference type, or null for every other
 * def. The value class is [def]'s own return type; `box-impl` takes the root underlying type.
 */
internal fun Scala3DefDef.boxedReturn(): BoxedReturn? = suspendClause?.boxedReturn?.let { boxed ->
    BoxedReturn(
        JvmDescriptors.internalNameOf(returnType),
        JvmDescriptors.descriptorOf(boxed.rootUnderlying),
        boxed.nullableReturn,
    )
}

/**
 * Builds one [Forwarder] for [def] (a class/interface-body suspend member, `def.suspendClause != null`) that
 * verifies straight against [host], its own real root class -- no receiver indirection, no mask:
 * unlike [buildDefaultForwarder]/[buildOperatorAlias] this never lands a NEW method anywhere, it only
 * checks kotlinc's real compiled descriptor (see [SuspendRuntimeBacking]). Returns null when [def]'s
 * descriptor is not computable, mirroring every other builder in this file's never-throw contract.
 */
internal fun classMemberSuspendForwarder(def: Scala3DefDef, host: JvmInternalName): Forwarder? = nullable {
    val descriptors = catchToNull { VarargOverloadDisambiguation.descriptorsOf(def) }.nn()
    Forwarder(
        name = def.name,
        descriptor = descriptors.facade,
        hostDescriptor = descriptors.host,
        varargElementInternalName = descriptors.varargElementInternalName,
        hostInternalName = host,
        hostIsStatic = false,
        hostName = def.jvmMethodName ?: def.name,
        hostNameResolution =
            if (def.valueClassMangledHost) HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED else HostNameResolution.EXACT,
    )
}

/**
 * Builds one [CtorDefaultForwarder] for [def] (a synthesized reduced-arity constructor overload --
 * `def.name == CONSTRUCTOR_NAME` and `def.synthesis` must be a [Scala3DefaultForward]; returns null
 * otherwise, or when a type is not descriptor-representable). The constructor the overload forwards to
 * (the primary or a secondary one) is reconstructed by merging `def.params` with the dropped parameters
 * at the mask positions, so the marker+mask descriptor always names the real, defaulted constructor.
 * Mirrors [buildDefaultForwarder]/[buildOperatorAlias]'s own never-throw contract: a computation
 * failure drops just this one forwarder.
 */
internal fun buildCtorDefaultForwarder(
    def: Scala3DefDef,
    genericBridged: Map<Int, Scala3TypeRef> = emptyMap(),
): CtorDefaultForwarder? = nullable {
    val forward = (def.synthesis as? Scala3DefaultForward).nn()
    buildCtorDefaultForwarder(def.params, forward, def.typeParams, genericBridged)
}

/** [buildCtorDefaultForwarder] for a reduced-arity parameter list [params] and the [forward] that dropped the rest. */
internal fun buildCtorDefaultForwarder(
    params: List<Scala3Param>,
    forward: Scala3DefaultForward,
    classTypeParams: List<Scala3TypeParam> = [],
    genericBridged: Map<Int, Scala3TypeRef> = emptyMap(),
): CtorDefaultForwarder? = catchToNull {
    val typeParamBounds = classTypeParams.associate { it.name to it.upperBound }
    val descriptor = JvmDescriptors.methodDescriptor(params.map { it.type }, Scala3TypeRef.UNIT, typeParamBounds)
    val kept = params.iterator()
    val dropped = forward.droppedParams.iterator()
    val originalParams = (0 until params.size + forward.droppedParams.size).map { i ->
        val param = if (forward.mask and (1 shl i) != 0) dropped.next() else kept.next()
        // kotlinc's own constructor takes a bridged generic value class as its erased underlying type
        genericBridged.takeUnless { forward.targetsSecondaryConstructor }?.get(i) ?: param.type
    }
    val fullParamDescriptors = originalParams.joinToString("") { JvmDescriptors.descriptorOf(it, typeParamBounds) }
    val defaultCtorDescriptor = "($fullParamDescriptors" + "I$DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR)V"
    CtorDefaultForwarder(
        descriptor = descriptor,
        defaultCtorDescriptor = defaultCtorDescriptor.toDescriptor(),
        mask = forward.mask,
        droppedParamDescriptors = originalParams
            .filterIndexed { i, _ -> forward.mask and (1 shl i) != 0 }
            .map { JvmDescriptors.descriptorOf(it, typeParamBounds) },
        leadingOuter = forward.leadingOuter,
    )
}

/** Kotlin's own JavaBean-style setter-method convention for a property named [propertyName]. */
internal fun kotlinSetterName(propertyName: NonEmptyString): NonEmptyString = NES("set") +
    if (startsWithIsPrefix(propertyName)) {
        propertyName.substring(2)
    } else {
        propertyName.replaceFirstChar { it.uppercaseChar() }
    }

/** The member bridges of a value class, patched directly onto its own class; null when it has none. */
internal fun valueClassMemberBridgeSpec(
    classDef: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
): ValueClassMemberBridgeRoot? = nullable {
    assume(classDef.isValueClass)
    val underlying = classDef.ctorParams.singleOrNull().nn()
    val entries = classDef.methods.mapNotNull { buildValueClassMemberBridge(it, rootInternalName, underlying.name) } +
        classDef.values.mapNotNull { buildValueClassMemberBridge(it, rootInternalName, underlying.name) }
    assume(entries.isNotEmpty())
    ValueClassMemberBridgeRoot(
        rootInternalName = rootInternalName,
        moduleInternalName = null,
        simpleName = simpleName,
        valueClassMemberBridges = entries,
    )
}
