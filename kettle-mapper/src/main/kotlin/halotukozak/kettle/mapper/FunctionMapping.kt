@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("FunctionMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3CapturedSuperclassInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3KTypeInline
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable

internal val KOTLIN_RESULT_DOTTED_NAME: NonEmptyString = NES("kotlin.Result")

internal val KTypeRef.isResult: Boolean get() = dottedName == KOTLIN_RESULT_DOTTED_NAME
internal val KTypeRef.isDirectResult: Boolean get() = isResult && !isNullable

/**
 * A non-null generic `@JvmInline value class` (`Box<String>`) other than `kotlin.Result`: kotlinc compiles
 * every direct occurrence to the erased underlying type, so the position keeps its boxed Scala view and a
 * runtime bridge unboxes or boxes it around the real call.
 */
internal val KTypeRef.isBridgedGenericValueClass: Boolean
    get() = isGenericValueClass && !isNullable

/**
 * A non-null direct-position reference to a non-generic `@JvmInline value class` that would otherwise be erased to
 * its underlying type ([Scala3TypeMapping.tableStakesValueClassUnderlying]). Such a position keeps the class's own
 * Scala type and is bridged like a generic one, where the function shape allows it.
 */
context(mapper: KotlinToScala3Mapper)
internal val KTypeRef.isBridgedNonGenericValueClass: Boolean
    get() = !isNullable && !isAnyValValueClass() && Scala3TypeMapping.tableStakesValueClassUnderlying(this) != null

/**
 * True when [type] at a direct position of this function keeps its own Scala type and is bridged at runtime:
 * a generic value class, or a non-generic one ([isBridgedNonGenericValueClass]) in a function shape that can be
 * backed ([nonGenericValueClassBridgeable]). A function that cannot be backed keeps erasing the non-generic class
 * to its underlying type.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.bridgesPosition(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    type.isBridgedGenericValueClass ||
        (type.isBridgedNonGenericValueClass && nonGenericValueClassBridgeable(ownerIsValueClass))

/**
 * [genericValueClassBridgeable] for a non-generic value class, which also bridges in a function with defaulted
 * parameters: each default-argument overload unboxes it before calling kotlinc's `$default` host. That includes a
 * suspend function with defaulted parameters, also one with a vararg or a value-class return, since the result
 * arrives through the Continuation (see [bridgesReturn]). A member of a value class bridges it in a defaulted non-suspend member
 * without a vararg.
 */
context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.nonGenericValueClassBridgeable(ownerIsValueClass: Boolean): Boolean =
    genericValueClassBridgeable(ownerIsValueClass) ||
        if (ownerIsValueClass) {
            !isSuspend && !isAbstract && valueParameters.none { it.isVararg }
        } else {
            !isSuspend || (!isAbstract && (bridgeableSuspendShape || valueParameters.none { it.isVararg }))
        }

private val KFunctionDecl.bridgeableSuspendShape: Boolean
    get() = valueParameters.any { it.hasDefault }

/**
 * [bridgesPosition] for the return type. A suspend function delivers its result through the Continuation, so a
 * value-class return keeps its boxed class there instead of being bridged.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.bridgesReturn(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    bridgesPosition(type, ownerIsValueClass) &&
        !(isSuspend && (type.isBridgedNonGenericValueClass || type.isBridgedGenericValueClass))

/**
 * [bridgesPosition] for the value parameter [param]. A vararg of a non-generic value class is the class's own
 * array wrapper (`UInt` varargs arrive as `UIntArray`), which is not a bridgeable position: it keeps erasing to
 * the underlying array as before.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.bridgesParameter(param: KValueParam, ownerIsValueClass: Boolean): Boolean = (
    bridgesPosition(param.type, ownerIsValueClass) &&
        !(param.isVararg && param.type.isBridgedNonGenericValueClass)
) || bridgesNullableParameter(param.type, ownerIsValueClass, param.isVararg)

/**
 * A nullable generic value class over a non-null reference type (`Box<String>?` with `Box<T : CharSequence>`) as a
 * parameter: kotlinc passes the underlying value or null, so the bridge unboxes a non-null argument and forwards a
 * null one unchanged. An abstract member, a member of a value class and a function with defaulted parameters keep
 * refusing it.
 */
private fun KFunctionDecl.bridgesNullableParameter(
    type: KTypeRef,
    ownerIsValueClass: Boolean,
    isVararg: Boolean,
): Boolean = type.isNullableBridgedGenericValueClass && !isVararg && !ownerIsValueClass && !isAbstract &&
    genericValueClassBridgeable(false) && valueParameters.none { it.hasDefault }

/**
 * The erased reference for [type] at a direct position: the class itself for one derived as a Scala `AnyVal` class,
 * else [Scala3TypeMapping.tableStakesValueClassUnderlying], and null where this function bridges [type].
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.erasedUnderlying(type: KTypeRef, ownerIsValueClass: Boolean): Scala3TypeRef? =
    if (bridgesPosition(type, ownerIsValueClass)) null else type.erasedValueClassReference()

/** [erasedUnderlying] for the return type, see [bridgesReturn]. */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.erasedReturnUnderlying(ownerIsValueClass: Boolean): Scala3TypeRef? =
    if (bridgesReturn(returnType, ownerIsValueClass)) null else returnType.erasedValueClassReference()

/** [erasedUnderlying] for the value parameter [param]. */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.erasedParameterUnderlying(param: KValueParam, ownerIsValueClass: Boolean): Scala3TypeRef? =
    if (bridgesParameter(param, ownerIsValueClass)) null else param.type.erasedValueClassReference()

/**
 * A nullable generic `@JvmInline value class` (`Box<String>?`) that kotlinc keeps boxed in every position, so
 * nothing needs unboxing and the plain box class is already the real signature type. That holds only when the
 * underlying type can carry the null itself (a type parameter, a nullable type or a primitive); over a
 * non-null reference type (`NonEmptyList<A>?` wrapping `List<A>`) kotlinc erases the position to the
 * underlying type instead, see [isNullableBridgedGenericValueClass].
 */
internal val KTypeRef.isBoxedGenericValueClass: Boolean
    get() = isGenericValueClass && isNullable && valueClassUnderlying?.let {
        it.isNullable || it.isTypeParameterRef || Scala3TypeMapping.valueClassHasPrimitiveRoot(this)
    } == true

/**
 * A nullable generic `@JvmInline value class` over a non-null reference type (`NonEmptyList<A>?` wrapping
 * `List<A>`): kotlinc erases the position to the nullable underlying type, so a null stays a null and anything
 * else is the bare underlying value. Only a return is bridged, by a runtime bridge that passes null through and
 * boxes the rest; a parameter or receiver in this shape stays refused.
 */
internal val KTypeRef.isNullableBridgedGenericValueClass: Boolean
    get() = isGenericValueClass && isNullable && valueClassUnderlying?.let {
        !it.isNullable && !it.isTypeParameterRef && !Scala3TypeMapping.valueClassHasPrimitiveRoot(this)
    } == true

private val KTypeRef.isGenericValueClass: Boolean
    get() = isValueClass && typeArguments.isNotEmpty() && dottedName != KOTLIN_RESULT_DOTTED_NAME

/**
 * The Scala view of the underlying type a bridged value class wraps (`List<E>` for `NonEmptyList<E>`, the root
 * type of a nested chain for a non-generic class), or null when it is unknown or itself a value class. kotlinc
 * erases the position to it, so the runtime backing uses it to tell same-named overloads over different value
 * classes apart.
 */
context(mapper: KotlinToScala3Mapper)
internal val KTypeRef.bridgedUnderlying: Scala3TypeRef?
    get() = if (isBridgedNonGenericValueClass) {
        Scala3TypeMapping.tableStakesValueClassUnderlying(this)
    } else {
        valueClassUnderlying?.takeIf { !it.isValueClass }?.let { runCatching { it.toScala3() }.getOrNull() }
    }

/**
 * True when a generic value class at this position is representable: a non-null one is bridged where the
 * function shape allows it, a nullable one only when it stays boxed, which needs no bridge and so also holds
 * for a suspend function and one with defaulted parameters; anything else erases and is refused. An abstract
 * member is bridged only in the non-null case (see [genericValueClassBridgeable]); the nullable boxed one stays
 * refused. A member of a value class is backed only in the bridged case, never in the nullable boxed one.
 */
internal fun KFunctionDecl.representsGenericValueClass(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    (type.isBoxedGenericValueClass && !ownerIsValueClass && !isAbstract) ||
        (genericValueClassBridgeable(ownerIsValueClass) && !type.isNullable)

/**
 * [representsGenericValueClass] for a value parameter, which additionally bridges a non-null generic value class
 * in a plain suspend function: the host `name-<hash>(Object, Continuation)` takes the parameter unboxed like any
 * other, and the result arrives through the Continuation. A suspend function with a receiver, context
 * parameters, defaults, a vararg or an abstract/value-class owner keeps refusing it.
 */
internal fun KFunctionDecl.representsGenericValueClassParameter(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    representsGenericValueClass(type, ownerIsValueClass) ||
        (!type.isNullable && suspendGenericValueClassParameterBridgeable(ownerIsValueClass)) ||
        bridgesNullableParameter(type, ownerIsValueClass, isVararg = false)

/** [representsGenericValueClass] for the extension receiver, which a suspend function bridges like a parameter. */
internal fun KFunctionDecl.representsGenericValueClassReceiver(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    representsGenericValueClass(type, ownerIsValueClass) ||
        (!type.isNullable && suspendGenericValueClassParameterBridgeable(ownerIsValueClass))

private fun KFunctionDecl.suspendGenericValueClassParameterBridgeable(ownerIsValueClass: Boolean): Boolean =
    isSuspend && !ownerIsValueClass && !isAbstract

/**
 * True when a context parameter of this function is a non-null value class that is bridged: kotlinc compiles
 * it to a leading host parameter of the underlying type, which the bridge unboxes. A member of a value class has no
 * such bridge and keeps refusing it.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.bridgesContextParameter(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    !ownerIsValueClass && (type.isBridgedGenericValueClass || type.isBridgedNonGenericValueClass) &&
        genericValueClassBridgeable(false)

/**
 * [representsGenericValueClass] for a return position, which additionally bridges a nullable generic value class
 * over a non-null reference type except as a member of a value class, which has no bridge for it.
 */
internal fun KFunctionDecl.representsGenericValueClassReturn(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    representsGenericValueClass(type, ownerIsValueClass) ||
        (
            !ownerIsValueClass && !isAbstract && genericValueClassBridgeable(false) &&
                type.isNullableBridgedGenericValueClass
        ) ||
        suspendDeliversBoxed(type, ownerIsValueClass)

/** A non-null generic value class returned by a suspend member arrives boxed through the Continuation. */
internal fun KFunctionDecl.suspendDeliversBoxed(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    isSuspend && !ownerIsValueClass && type.isBridgedGenericValueClass

/**
 * True when a bridged generic value class position can be backed for this function shape. A vararg beside it is
 * fine for a function with a facade forwarder, which rebuilds the host array from the repeated `Seq` parameter;
 * a member of a value class has no such forwarder and keeps refusing it. An abstract member is bridged by
 * the interface itself (a typed default method over the real mangled one, and the reverse for a Scala
 * implementor), which covers a receiver and a context parameter but not a vararg or a defaulted parameter.
 */
internal fun KFunctionDecl.genericValueClassBridgeable(ownerIsValueClass: Boolean): Boolean = !isSuspend &&
    valueParameters.none { (it.hasDefault || it.isVararg) && (ownerIsValueClass || isAbstract) }

/**
 * Maps one Kotlin function to one or more [Scala3DefDef]s -- the single shared mapping point for all three
 * routings (top-level facade, class member, object member) -- plus one synthesized overload per
 * dropped-defaulted-parameter combination (trailing-run drops, plus every non-trailing subset, capped at
 * `KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES`), each given a real forwarding body by
 * `kettle-tasty-emitter`'s runtime backing that `INVOKESTATIC`s kotlinc's own `<name>$default` bridge (ABI
 * measured by `DefaultArgumentGroundTruthTest`). [jvmOwnerIsStatic] is passed IN by the caller since this
 * function cannot tell the three routings apart from [this@mapFunction] alone. [seqForwarded] is false for
 * an owner whose members get no facade forwarder (a class or interface body), where a vararg keeps its
 * host `Array` type instead of becoming a `Seq`-erased repeated parameter.
 *
 * An extension receiver becomes parameter clause 1 ([Scala3DefDef.receiverParam]), deliberately with NO
 * grouping of same-receiver functions -- Scala 3 itself desugars `extension` clauses into independent
 * DEFDEFs before pickling, so two same-named extension functions on different receivers are intentionally
 * BOTH emitted as sibling members (collapsing them would silently drop one). A context parameter keeps the
 * default overloads only where the `using` clause can go last ([Scala3DefDef.usingLast]). An abstract member
 * gets the same overloads as a concrete one, each pickled as a concrete method.
 *
 * Returns `emptyList()` on refusal; a synthesized overload colliding on erasure with an existing one is
 * refused per-overload by `resolveDefaultOverloadCollisions`.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.toScala3(
    ownerFullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean = true,
    ownerIsValueClass: Boolean = false,
    seqForwarded: Boolean = true,
    memberOwner: MemberOwner = MemberOwner.OTHER,
): List<Scala3DefDef> = withValueClassBoundedTypeParamsErased()
    .mapErased(ownerFullName, jvmOwnerIsStatic, ownerIsValueClass, seqForwarded, memberOwner)

/**
 * A type parameter whose single bound is a table-stakes (final) value class can only ever stand for that
 * value class, and kotlinc compiles every direct occurrence of it exactly like the value class itself
 * (erased to the underlying type, host name mangled). Such a parameter is replaced by its bound and dropped
 * so the ordinary value-class erasure applies. A parameter that also occurs nullable, nested in a type
 * argument or in a context parameter is left alone.
 */
private fun KFunctionDecl.withValueClassBoundedTypeParamsErased(): KFunctionDecl {
    val substitutions = typeParameters.mapNotNull { param ->
        val bound = param.upperBounds.singleOrNull()
        val substitutable =
            bound != null && !bound.isNullable && Scala3TypeMapping.tableStakesValueClassUnderlying(bound) != null &&
                occursOnlyAsDirectNonNullable(param.name)
        if (substitutable) param.name to bound else null
    }
    if (substitutions.isEmpty()) {
        return this
    }
    val bounds = substitutions.toMap()

    fun KTypeRef.substituted(): KTypeRef = bounds[simpleName]?.takeIf { isTypeParameterRef } ?: this
    return copy(
        returnType = returnType.substituted(),
        typeParameters = typeParameters.filter { it.name !in bounds },
        valueParameters = valueParameters.map { it.copy(type = it.type.substituted()) },
        extensionReceiver = extensionReceiver?.let { it.copy(type = it.type.substituted()) },
    )
}

private fun KFunctionDecl.occursOnlyAsDirectNonNullable(paramName: NonEmptyString): Boolean {
    val outer = valueParameters.map { it.type } + listOfNotNull(returnType, extensionReceiver?.type)
    val nested = outer.plus(contextParameters.map { it.type }).any { type ->
        type.typeArguments.any { it.mentionsTypeParam(paramName) }
    }
    val contextDirect = contextParameters.any { it.type.isTypeParameterRef && it.type.simpleName == paramName }
    val nullableDirect = outer.any { it.isTypeParameterRef && it.simpleName == paramName && it.isNullable }
    val boundMentions = typeParameters.any { other ->
        other.name != paramName &&
            other.upperBounds.any { it.mentionsTypeParam(paramName) }
    }
    return !nested && !contextDirect && !nullableDirect && !boundMentions
}

private fun KTypeRef.mentionsTypeParam(paramName: NonEmptyString): Boolean =
    (isTypeParameterRef && simpleName == paramName) || typeArguments.any { it.mentionsTypeParam(paramName) }

context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.mapErased(
    ownerFullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    seqForwarded: Boolean,
    memberOwner: MemberOwner,
): List<Scala3DefDef> = nullable {
    context(location) {
        val fullName = ownerFullName dot name

        val reifiedClassParams = reifiedClassVariantParams(jvmOwnerIsStatic, ownerIsValueClass, memberOwner)

        val mappedTypeParams = refuseUnsupportedShapes(
            fullName,
            ownerIsValueClass,
            seqForwarded,
            reifiedClassParams,
            jvmOwnerIsStatic,
            memberOwner,
        )

        val signature =
            erasePrimarySignature(
                fullName,
                seqForwarded,
                jvmOwnerIsStatic,
                ownerIsValueClass,
                reifiedClassParams,
                memberOwner,
            )

        val bridges = computeDirectResultBridges(ownerIsValueClass)

        var primary = buildPrimaryDefDef(
            fullName,
            jvmOwnerIsStatic,
            ownerIsValueClass,
            mappedTypeParams,
            signature,
            bridges,
            reifiedClassParams,
            reifiedKTypeVariantParams(reifiedClassParams),
        )

        // Default-value overloads: EITHER no extension receiver OR a JVM-static owner. An ABSTRACT member is now INCLUDED here too -- each synthesized
        // overload is pickled concrete (`isAbstract = false` below), backed by kotlinc's own
        // shared `$default` static bridge; only `primary` (the unchanged full-arity def) stays
        // deferred. `params`/`fn.valueParameters` are the same length and order (the loop above
        // builds `params` by iterating `fn.valueParameters` 1:1), so index-aligning them is safe.
        // The aliases of a ClassTag variant would forward to a host descriptor without the ClassTag
        // parameters, so only its default overloads are synthesized.
        if (signature.contextParams.isNotEmpty()) {
            val reason =
                usingClauseStaysLeadingReason(jvmOwnerIsStatic, ownerIsValueClass, memberOwner, primary, bridges)
            primary = primary.copy(usingLast = reason == null)
            if (keepsOnlyPrimary(fullName, reason)) {
                return [primary].withKTypeTwins().withCapturedSuperclassTwins()
            }
        }
        val aliases = if (reifiedClassParams.isEmpty()) {
            listOfNotNull(
                synthesizeOperatorAlias(primary, signature.valueClassInSignature),
                synthesizeJvmNameAlias(primary, signature.realHostNameMangled),
            )
        } else {
            []
        }
        val defaultOverloads = synthesizeDefaultOverloads(
            primary,
            signature.params,
            signature.receiverParam,
            jvmOwnerIsStatic,
            bridges.directBridgeParamIndices,
        )
        val forwarders = defaultOverloads + aliases + underOperatorName(defaultOverloads, aliases, primary)

        // Refuse any synthesized overload whose JVM-erased signature collides with an earlier
        // entry of the same name (e.g. `fun clash(a, b = 1, c, d = 2)` -- drop-d and drop-b both erase to
        // `(III)`). Done here, with this function's own precise `fn.location`, so a single-declaration
        // collision names the function's real source line; the same pass is also chained at every mapped-
        // function call site to catch a cross-declaration collision.
        val resolved = (listOf(primary) + forwarders).resolveDefaultOverloadCollisions(
            ownerFullName,
            deferSharedCallShape = true,
        )
        // The curried twin is `inline` and leaves no JVM method, so it takes no part in the erasure-collision pass.
        withCurriedTwins(resolved, jvmOwnerIsStatic).withKTypeTwins().withCapturedSuperclassTwins()
    }
}.orEmpty()

/**
 * A reduced-arity overload of an operator is reachable under the operator's Scala name too
 * (`Request(Method.GET, "/x")` for an `operator fun invoke` with a defaulted `version`); it still forwards to
 * the real method's own `$default` bridge, so it keeps the Kotlin name as its host name.
 */
private fun KFunctionDecl.underOperatorName(
    defaultOverloads: List<Scala3DefDef>,
    aliases: List<Scala3DefDef>,
    primary: Scala3DefDef,
): List<Scala3DefDef> {
    val operatorAlias = aliases.firstOrNull { it.synthesis is Scala3OperatorAlias }
    if (operatorAlias == null || primary.valueClassMangledHost) return []
    return defaultOverloads.map {
        it.copy(
            name = operatorAlias.name,
            jvmMethodName = it.jvmMethodName ?: name,
            hasParamClause = operatorAlias.hasParamClause,
        )
    }
}

/**
 * A function that asks for `typeOf` becomes a flat method taking the `KTypeOf` evidence under a name of its own,
 * and an `inline` method under the Kotlin name that passes the given: no overload of the name names `KTypeOf`, so a
 * caller of another overload needs no `kettle-runtime-reflect`.
 */
private fun List<Scala3DefDef>.withKTypeTwins(): List<Scala3DefDef> = flatMap { def ->
    val twinnable = def.reifiedKTypeParams.isNotEmpty() &&
        def.reifiedKTypeParams == def.reifiedClassParams &&
        def.reifiedCapturedSuperclasses.isEmpty()
    if (!twinnable) return@flatMap listOf(def)
    val shape = def.params.joinToString { it.type.toString() }
    val flatName = NES("${def.name}\$ktype\$${shape.hashCode().toUInt()}")
    val leading = def.copy(usingLast = false)
    val flat = leading.copy(name = flatName, jvmMethodName = def.jvmMethodName ?: def.name)
    val twin = leading.copy(
        synthesis = Scala3KTypeInline(flatName, def.reifiedClassParams),
        reifiedClassParams = [],
        reifiedKTypeParams = [],
    )
    listOf(flat, twin)
}

/**
 * A function capturing its type in an object expression becomes a flat method taking the object as an extra argument,
 * and an `inline` method under the Kotlin name that creates it at the call site.
 */
private fun List<Scala3DefDef>.withCapturedSuperclassTwins(): List<Scala3DefDef> = flatMap { def ->
    if (def.reifiedCapturedSuperclasses.isEmpty()) return@flatMap listOf(def)
    // The twin selects the flat method by name alone, so overloads must not share one.
    val shape = (listOfNotNull(def.receiverParam) + def.params).joinToString { it.type.toString() }
    val flatName = NES("${def.name}\$captured\$${shape.hashCode().toUInt()}")
    // The twin calls the flat method with the context arguments in the clause position they have in the host.
    val leading = def.copy(usingLast = false)
    val flat = leading.copy(name = flatName, jvmMethodName = def.jvmMethodName ?: def.name)
    val twin = leading.copy(
        synthesis = Scala3CapturedSuperclassInline(flatName, def.reifiedTagParams.map { it.type }),
        reifiedClassParams = [],
        reifiedKTypeParams = [],
        reifiedCapturedSuperclasses = emptyMap(),
    )
    listOf(flat, twin)
}

private const val MASK_BITS = Int.SIZE_BITS

/** Why the overloads of this contextual function cannot take the `using` clause last, or null when they can. */
private fun KFunctionDecl.usingClauseStaysLeadingReason(
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    memberOwner: MemberOwner,
    primary: Scala3DefDef,
    bridges: DirectResultBridges,
): String? = when {
    isPropertyAccessor -> "it is a property accessor"
    !isFinal || isAbstract -> "it is open or abstract"
    !jvmOwnerIsStatic -> instanceMemberLeadingReason(ownerIsValueClass, memberOwner)
    else -> null
} ?: signatureLeadingReason(memberOwner, primary, bridges)

private fun KFunctionDecl.instanceMemberLeadingReason(ownerIsValueClass: Boolean, memberOwner: MemberOwner): String? =
    when {
        ownerIsValueClass -> "it is a value class member"

        memberOwner == MemberOwner.ENUM -> "it is a member of an enum class or of its companion"

        memberOwner == MemberOwner.OTHER || memberOwner == MemberOwner.NESTED_CLASS ->
            "it is a member of an interface or of a nested class"

        extensionReceiver != null -> "it is a member extension"

        else -> null
    }

private fun KFunctionDecl.signatureLeadingReason(
    memberOwner: MemberOwner,
    primary: Scala3DefDef,
    bridges: DirectResultBridges,
): String? = when {
    // No method of the Kotlin name and clause order is added to the class for these.
    memberOwner == MemberOwner.CLASS && (primary.valueClassMangledHost || primary.valueClassMemberBridge) ->
        "its signature holds a value class"

    bridges.directBridgeContextIndices.isNotEmpty() -> "a context parameter is a generic value class"

    contextParameters.size + valueParameters.size > MASK_BITS ->
        "it has more than $MASK_BITS context and value parameters"

    else -> null
}

/**
 * True when a contextual function gets no overloads. Without defaults there are none to make, and its `using`
 * clause goes last where it can until `withUniformContextLayout` takes that back for a name no overload shares.
 */
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun KFunctionDecl.keepsOnlyPrimary(fullName: NonEmptyString, leadingReason: String?): Boolean {
    if (valueParameters.none { it.hasDefault }) return true
    if (leadingReason == null) return false
    refuseContextualDefaults(fullName, leadingReason)
    return true
}

/**
 * Reports that a function with a context parameter keeps only its full-arity form. Scala 3 cannot choose between
 * overloads that begin with a `using` clause, so no overload can omit a defaulted parameter.
 */
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun refuseContextualDefaults(fullName: NonEmptyString, reason: String) {
    mapper.refuse(
        UnsupportedConstruct.DEFAULT_ARGUMENT,
        "function",
        fullName,
        "it has a context parameter and $reason, so its overloads would begin with a `using` clause, which " +
            "Scala cannot choose between, and its defaulted parameters must be supplied explicitly",
    )
}

/** Refuses the function shapes Kettle cannot represent at all, and returns its mapped type parameters. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KFunctionDecl.refuseUnsupportedShapes(
    fullName: NonEmptyString,
    ownerIsValueClass: Boolean,
    forwarderBacked: Boolean,
    reifiedClassParams: List<NonEmptyString>,
    jvmOwnerIsStatic: Boolean,
    memberOwner: MemberOwner,
): List<Scala3TypeParam> {
    // A reified type parameter is achieved by kotlinc inlining the function at every call site. When the
    // host body uses it reifiedly the compiled fallback method carries a marker call and throws at runtime,
    // so it is refused unless the markers are simple enough to rewrite into a ClassTag-taking variant; a host
    // with no marker never uses the parameter reifiedly and is an ordinary method. An unknown marker state
    // counts as marker-bearing.
    if (typeParameters.any { it.isReified } && hostHoldsReifiedMarker != false && reifiedClassParams.isEmpty()) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.REIFIED_TYPE_PARAMETER,
            "function",
            fullName,
            reifiedRefusalDetail(jvmOwnerIsStatic, ownerIsValueClass, memberOwner),
        )
    }

    // A method-level type parameter is representable -- measurement showed the DEFDEF-level
    // TYPEPARAM's flags match constructorLevelTypeParam's shape exactly (no PRIVATE/LOCAL/variance), so
    // Scala3TreePickler needs no new writer, only this mapper-gate change. Reuse mapTypeParam, which
    // already refuses+diagnoses an unrepresentable bound or a multiple-upper-bounds shape via the
    // UnsupportedFeature registry. Kotlin method type parameters are always KVariance.INVARIANT (declaration-site variance
    // is a class-level construct in Kotlin), so mapVariance needs no special-casing here.
    // A concrete plain member of a class gets an overload with the Scala-side erasure added to the host class;
    // a suspend, vararg, defaulted, reified or abstract member has no such overload.
    val hasHostOverload = !isAbstract && !isSuspend && typeParameters.none { it.isReified } &&
        valueParameters.none { it.isVararg || it.hasDefault }
    // A bound that is a generic value class erases to its boxed class, so it only needs the boxed-position rules.
    val mappedTypeParams = typeParameters.map { param ->
        param
            .toScala3(
                fullName,
                ownerIsMethod = true,
                erasureBacked = forwarderBacked || hasHostOverload,
                boundIsBoxed = true,
            ).nn()
    }
    return mappedTypeParams
}
