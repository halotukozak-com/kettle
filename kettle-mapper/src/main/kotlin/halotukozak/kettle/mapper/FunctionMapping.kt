@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType
import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.model.scala3.SuspendBoxedReturn
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.toNonEmpty

internal val KOTLIN_RESULT_DOTTED_NAME: NonEmptyString = NES("kotlin.Result")

internal val KTypeRef.isDirectResult: Boolean get() = dottedName == KOTLIN_RESULT_DOTTED_NAME && !isNullable

/**
 * A non-null generic `@JvmInline value class` (`Box<String>`) other than `kotlin.Result`: kotlinc compiles
 * every direct occurrence to the erased underlying type, so the position keeps its boxed Scala view and a
 * runtime bridge unboxes or boxes it around the real call.
 */
internal val KTypeRef.isBridgedGenericValueClass: Boolean
    get() = isGenericValueClass && !isNullable

/**
 * A nullable generic `@JvmInline value class` (`Box<String>?`) that kotlinc keeps boxed in every position, so
 * nothing needs unboxing and the plain box class is already the real signature type. That holds only when the
 * underlying type cannot carry the null itself (a type parameter, a nullable type or a primitive); over a
 * non-null reference type (`NonEmptyList<A>?` wrapping `List<A>`) kotlinc erases the position to the
 * underlying type instead, which this view does not describe.
 */
internal val KTypeRef.isBoxedGenericValueClass: Boolean
    get() = isGenericValueClass && isNullable && valueClassUnderlying?.let {
        it.isNullable || it.isTypeParameterRef || Scala3TypeMapping.valueClassHasPrimitiveRoot(this)
    } == true

private val KTypeRef.isGenericValueClass: Boolean
    get() = isValueClass && typeArguments.isNotEmpty() && dottedName != KOTLIN_RESULT_DOTTED_NAME

/**
 * The Scala view of the underlying type a bridged generic value class wraps (`List<E>` for `NonEmptyList<E>`),
 * or null when it is unknown or itself a value class. kotlinc erases the position to it, so the runtime
 * backing uses it to tell same-named overloads over different value classes apart.
 */
private val KTypeRef.bridgedUnderlying: Scala3TypeRef?
    get() = valueClassUnderlying?.takeIf { !it.isValueClass }?.let { runCatching { it.toScala3() }.getOrNull() }

/**
 * True when a generic value class at this position is representable: a non-null one is bridged where the
 * function shape allows it, a nullable one only when it stays boxed, which needs no bridge and so also holds
 * for a suspend function and one with defaulted parameters; anything else erases and is refused. An abstract
 * member is refused in both cases: its real name is mangled and nothing backs it.
 */
private fun KFunctionDecl.representsGenericValueClass(type: KTypeRef, ownerIsValueClass: Boolean): Boolean =
    !ownerIsValueClass && !isAbstract && (type.isBoxedGenericValueClass || genericValueClassBridgeable && !type.isNullable)

/** True when a bridged generic value class position can be backed for this function shape. */
private val KFunctionDecl.genericValueClassBridgeable: Boolean
    get() = !isSuspend && !isAbstract && valueParameters.none { it.hasDefault || it.isVararg }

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
 * BOTH emitted as sibling members (collapsing them would silently drop one). An extension receiver or
 * context parameter also suppresses the synthesized default overloads: that `$default` leading-parameter
 * shape was never measured, so Kettle degrades to full-arity-only rather than guess. An abstract member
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
): List<Scala3DefDef> =
    withValueClassBoundedTypeParamsErased().mapErased(ownerFullName, jvmOwnerIsStatic, ownerIsValueClass, seqForwarded)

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
        val substitutable = bound != null && !bound.isNullable && Scala3TypeMapping.tableStakesValueClassUnderlying(bound) != null &&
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
    val boundMentions = typeParameters.any { other -> other.name != paramName && other.upperBounds.any { it.mentionsTypeParam(paramName) } }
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
): List<Scala3DefDef> = nullable {
    context(location) {
        val fullName = ownerFullName dot name

        val reifiedClassParams = reifiedClassVariantParams(jvmOwnerIsStatic, ownerIsValueClass)

        val mappedTypeParams = refuseUnsupportedShapes(fullName, ownerIsValueClass, seqForwarded, reifiedClassParams)

        val signature = erasePrimarySignature(fullName, seqForwarded, jvmOwnerIsStatic, ownerIsValueClass, reifiedClassParams)

        val bridges = computeDirectResultBridges()

        val primary = buildPrimaryDefDef(
            fullName,
            jvmOwnerIsStatic,
            ownerIsValueClass,
            mappedTypeParams,
            signature,
            bridges,
            reifiedClassParams,
        )

        // Default-value overloads: no context parameter, and EITHER no extension receiver OR a
        // JVM-static owner. An ABSTRACT member is now INCLUDED here too -- each synthesized
        // overload is pickled concrete (`isAbstract = false` below), backed by kotlinc's own
        // shared `$default` static bridge; only `primary` (the unchanged full-arity def) stays
        // deferred. `params`/`fn.valueParameters` are the same length and order (the loop above
        // builds `params` by iterating `fn.valueParameters` 1:1), so index-aligning them is safe.
        // The aliases of a ClassTag variant would forward to a host descriptor without the ClassTag
        // parameters, so only its default overloads are synthesized.
        if (signature.contextParams.isNotEmpty()) {
            return [primary]
        }
        val aliases = if (reifiedClassParams.isEmpty()) {
            listOfNotNull(
                synthesizeOperatorAlias(primary, signature.valueClassInSignature),
                synthesizeJvmNameAlias(primary, signature.realHostNameMangled),
            )
        } else {
            []
        }
        val forwarders = synthesizeDefaultOverloads(
            primary,
            signature.params,
            signature.receiverParam,
            jvmOwnerIsStatic,
            bridges.directBridgeParamIndices,
        ) + aliases

        // Refuse any synthesized overload whose JVM-erased signature collides with an earlier
        // entry of the same name (e.g. `fun clash(a, b = 1, c, d = 2)` -- drop-d and drop-b both erase to
        // `(III)`). Done here, with this function's own precise `fn.location`, so a single-declaration
        // collision names the function's real source line; the same pass is also chained at every mapped-
        // function call site to catch a cross-declaration collision.
        (listOf(primary) + forwarders).resolveDefaultOverloadCollisions(ownerFullName)
    }
}.orEmpty()

/** Refuses the function shapes Kettle cannot represent at all, and returns its mapped type parameters. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KFunctionDecl.refuseUnsupportedShapes(
    fullName: NonEmptyString,
    ownerIsValueClass: Boolean,
    forwarderBacked: Boolean,
    reifiedClassParams: List<NonEmptyString>,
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
            "has a reified type parameter -- only reachable via kotlinc's own source inlining, which " +
                "a Scala caller can never trigger; the compiled fallback method has no representable " +
                "runtime shape",
        )
    }

    // A method-level type parameter is representable -- measurement showed the DEFDEF-level
    // TYPEPARAM's flags match constructorLevelTypeParam's shape exactly (no PRIVATE/LOCAL/variance), so
    // Scala3TreePickler needs no new writer, only this mapper-gate change. Reuse mapTypeParam, which
    // already refuses+diagnoses an unrepresentable bound or a multiple-upper-bounds shape via the
    // UnsupportedFeature registry. Kotlin method type parameters are always KVariance.INVARIANT (declaration-site variance
    // is a class-level construct in Kotlin), so mapVariance needs no special-casing here.
    val mappedTypeParams = typeParameters.map { param ->
        param.toScala3(fullName, ownerIsMethod = true, forwarderBacked = forwarderBacked).nn()
    }
    return mappedTypeParams
}

private class ErasedPrimarySignature(
    val erasedReturn: Scala3TypeRef?,
    val contextParams: List<Scala3Param>,
    val receiverParam: Scala3Param?,
    val valueClassInSignature: Boolean,
    val realHostNameMangled: Boolean,
    val params: List<Scala3Param>,
)

/** Maps the return type, context parameters, receiver and value parameters, erasing direct value-class positions. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KFunctionDecl.erasePrimarySignature(
    fullName: NonEmptyString,
    seqForwarded: Boolean,
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    reifiedClassParams: List<NonEmptyString>,
): ErasedPrimarySignature {
    // A table-stakes `@JvmInline value class` at a DIRECT non-nullable return
    // position erases to its underlying primitive/String; every other value-class shape (generic,
    // nullable, non-primitive underlying, nested) falls through to the unchanged unrepresentableReason
    // refusal.
    val returnUnderlying = Scala3TypeMapping.tableStakesValueClassUnderlying(returnType)

    // A suspend function delivers its result boxed through the Continuation, so a value-class return keeps
    // its boxed class instead of the erased underlying type.
    val erasedReturn = returnUnderlying.takeUnless { isSuspend }

    val bridgeable = !ownerIsValueClass && genericValueClassBridgeable
    if (erasedReturn == null) {
        mapper.refuseAndAbortIfUnrepresentable(
            returnType,
            "function",
            fullName,
            genericValueClassBridged = representsGenericValueClass(returnType, ownerIsValueClass),
        )
    }

    // Kotlin context parameters become a leading Scala 3 `using` clause. Each is
    // gated by the same representability machinery every other parameter gets -- an unrepresentable
    // context type refuses the whole function with a diagnostic rather than emitting a broken clause.
    // Measurement found EXTENSION_WITH_USING_IS_REPRODUCIBLE == true: the context+extension-receiver
    // combination needs no refusal here -- real scalac's own using-clause TASTY shape for it is exactly
    // what Kettle's existing receiverClause/splitClause/clause pickler machinery already produces once
    // a leading context clause is prepended.
    val contextParams = contextParameters.map { (name, type) ->
        mapper.refuseAndAbortIfUnrepresentable(type, "contextual function", fullName)
        Scala3Param(name, type.toScala3())
    }

    // Same direct-position erase as a value parameter -- a receiver is an ordinary leading
    // parameter at the real compiled ABI, so a table-stakes value class receiver (Meters, no
    // own type params, no interface) must erase here too, not fall through to class-derivation
    // representability: erasing is the already-proven, forwarder-backed path; boxing a value
    // class into a position kotlinc itself never boxes would typecheck from Scala and throw at
    // runtime, exactly the hazard this whole mechanism exists to avoid.
    val erasedReceiver = extensionReceiver?.let { Scala3TypeMapping.tableStakesValueClassUnderlying(it.type) }
    val receiverParam: Scala3Param? = extensionReceiver?.let { receiver ->
        if (erasedReceiver == null) {
            // Same machinery as every other type reference: a generic (applied) receiver type
            // such as `Either<A, B>` is rejected here, not specially handled — this is a
            // pre-existing limit, not specific to extension functions.
            val receiverInfo = Scala3TypeMapping.unrepresentableInfo(
                receiver.type,
                genericValueClassBridged = representsGenericValueClass(receiver.type, ownerIsValueClass),
            )
            if (receiverInfo != null) {
                mapper.refuseAndAbort(receiverInfo.construct, "extension function", fullName, receiverInfo.reason)
            }
        }
        Scala3Param(receiver.name, erasedReceiver ?: receiver.type.toScala3())
    }

    var valueClassInSignature = returnUnderlying != null || erasedReceiver != null
    val bridgedGenericReceiver = bridgeable && extensionReceiver?.type?.isBridgedGenericValueClass == true
    // MEASURED: the real compiled host name is mangled only by a PARAMETER-position erasure --
    // a return-only erasure (`fun mint(raw: Long): UserId`) compiles to a plain, unmangled name.
    // Tracked separately from `valueClassInSignature` (which stays return-inclusive, driving the
    // unrelated suspend/default-argument refusals below) to pick the correct host-name lookup.
    // A suspend member returning a value class is mangled even though its parameters are not: only a
    // top-level (static facade) suspend function keeps the plain name.
    val nullableValueClassReceiver = extensionReceiver?.type?.isBoxedGenericValueClass == true
    // A non-static member returning a nullable generic value class is mangled too; the static facade keeps the plain name.
    val nullableValueClassReturn = returnType.isBoxedGenericValueClass && !jvmOwnerIsStatic
    var realHostNameMangled = erasedReceiver != null || bridgedGenericReceiver || nullableValueClassReceiver ||
        nullableValueClassReturn || (isSuspend && returnUnderlying != null && !jvmOwnerIsStatic)
    val params = valueParameters.mapIndexed { index, vp ->
        // Same direct-position erase as the return type above.
        val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(vp.type)
        if (erased == null) {
            mapper.refuseAndAbortIfUnrepresentable(vp.type, "function", fullName, genericValueClassBridged = representsGenericValueClass(vp.type, ownerIsValueClass))
        } else {
            valueClassInSignature = true
            realHostNameMangled = true
        }
        if (bridgeable && vp.type.isBridgedGenericValueClass) {
            realHostNameMangled = true
        }
        // A NULLABLE value-class parameter is boxed, not erased -- but real kotlinc still
        // name-mangles it exactly like a direct-position one (measured: `show-YmLhRnQ`). Only a
        // RETURN position skips the mangle (return type never participates in JVM overload
        // resolution), so this check is parameter-scoped, mirroring the erase check above.
        if (erased == null && vp.type.isValueClass && vp.type.isNullable) {
            valueClassInSignature = true
            realHostNameMangled = true
        }

        // A value-class-erased repeated parameter is unmeasured and outside this phase's locked
        // scope -- mapper.refuse rather than pickle a shape nothing has proven.
        if (erased != null && vp.isVararg) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.VALUE_CLASS,
                "function",
                fullName,
                "its vararg parameter '${vp.name}' erases to a @JvmInline value class underlying " +
                    "type; a value-class-erased repeated parameter is not yet representable",
            )
        }

        // Abstract member, direct Result param: no DirectBoxBridge to hide behind, so pickle
        // the real raw-erased Object type directly instead of Result[T].
        val mapped = erased ?: if (isAbstract && vp.type.isDirectResult) {
            Scala3TypeRef.OBJECT
        } else {
            vp.type.toScala3()
        }
        // Scala allows a repeated parameter only last, and its Seq erasure differs from the host array, which a
        // Scala implementor of an abstract member would miss; every other vararg keeps the host array type. A
        // vararg is repeated only where a forwarder rebuilds the host array from the Seq.
        val repeated = vp.isVararg && index == valueParameters.lastIndex && !isAbstract && seqForwarded
        Scala3Param(vp.name, mapped, isVararg = repeated)
    }

    return ErasedPrimarySignature(
        erasedReturn = erasedReturn,
        contextParams = contextParams,
        receiverParam = receiverParam,
        valueClassInSignature = valueClassInSignature,
        realHostNameMangled = realHostNameMangled,
        params = params,
    )
}

/**
 * The reified type parameters that get a trailing `using ClassTag` parameter: non-empty exactly when the host body's
 * markers are all simple (see [KFunctionDecl.reifiedMarkersAreSimple]) and the function is a plain top-level
 * or object member whose compiled signature the facade forwarder can extend. Everything that would change
 * the host descriptor (vararg, context parameters, suspend, value classes) stays refused. A defaulted parameter is
 * accepted: its `$default` sibling is rewritten the same way.
 */
private fun KFunctionDecl.reifiedClassVariantParams(
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
): List<NonEmptyString> {
    val eligible = hostHoldsReifiedMarker == true && reifiedMarkersAreSimple && jvmOwnerIsStatic &&
        !ownerIsValueClass && !isSuspend && !isAbstract && contextParameters.isEmpty() &&
        valueParameters.none { it.isVararg }
    return if (eligible) typeParameters.filter { it.isReified }.map { it.name } else []
}

private class DirectResultBridges(
    val directBridgeReturn: Boolean,
    val directBridgeParamIndices: Set<Int>,
    val directBridgeReceiver: Boolean,
    val directBridgeUnderlying: Map<Int, Scala3TypeRef>,
)

private fun KFunctionDecl.computeDirectResultBridges(): DirectResultBridges {
    // A DIRECT, non-nullable kotlin.Result<T> reference -- the position real kotlinc compiles
    // to a bare java.lang.Object, never box-impl'd. Computed from the ORIGINAL KTypeRef (still
    // nullability-aware), before .toScala3() drops it -- a nullable or generic-argument-nested
    // Result position (kotlinc already boxes those itself) deliberately stays unmarked. Result
    // is always excluded from tableStakesValueClassUnderlying (erasedReturn/erased above are
    // always null for it), so no interaction with the value-class erase path exists here.
    // Scoped to concrete members only -- an abstract member has no forwarder to bridge.
    val directBridgeReturn = !isAbstract && (returnType.isDirectResult || returnType.isBridgedGenericValueClass)
    val directBridgeParamIndices = if (isAbstract) {
        []
    } else {
        valueParameters
            .asSequence()
            .withIndex()
            .filter { [_, vp] -> vp.type.isDirectResult || vp.type.isBridgedGenericValueClass }
            .map { it.index }
            .toSet()
    }
    // The receiver is the same direct position, checked against the ORIGINAL extensionReceiver's
    // KTypeRef for the identical reason: a nullable or generic-argument-nested receiver is already
    // boxed by kotlinc itself. Scoped to concrete members only, same as the return/param siblings
    // above -- an abstract member has no forwarder to bridge.
    val receiverType = extensionReceiver?.type
    val directBridgeReceiver = !isAbstract &&
        (receiverType?.isDirectResult == true || receiverType?.isBridgedGenericValueClass == true)
    val underlying = buildMap {
        if (directBridgeReturn && returnType.isBridgedGenericValueClass) {
            returnType.bridgedUnderlying?.let { put(Scala3DefDef.BRIDGE_RETURN, it) }
        }
        receiverType
            ?.takeIf { directBridgeReceiver && it.isBridgedGenericValueClass }
            ?.bridgedUnderlying
            ?.let { put(Scala3DefDef.BRIDGE_RECEIVER, it) }
        for (index in directBridgeParamIndices) {
            val type = valueParameters[index].type
            if (type.isBridgedGenericValueClass) type.bridgedUnderlying?.let { put(index, it) }
        }
    }
    return DirectResultBridges(directBridgeReturn, directBridgeParamIndices, directBridgeReceiver, underlying)
}

/**
 * The box marker of a suspend function returning a value class over a reference type, else null. Over a
 * primitive root kotlinc always delivers the box, so nothing needs boxing there.
 */
private fun KFunctionDecl.suspendBoxedReturn(): SuspendBoxedReturn? {
    val rootUnderlying = Scala3TypeMapping.tableStakesValueClassUnderlying(returnType)
    return ifOrNull(isSuspend && rootUnderlying != null && !Scala3TypeMapping.valueClassHasPrimitiveRoot(returnType)) {
        SuspendBoxedReturn(rootUnderlying, returnType.isNullable)
    }
}

/** Builds the full-arity DefDef every synthesized overload and alias is copied from. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KFunctionDecl.buildPrimaryDefDef(
    fullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    mappedTypeParams: List<Scala3TypeParam>,
    signature: ErasedPrimarySignature,
    bridges: DirectResultBridges,
    reifiedClassParams: List<NonEmptyString>,
): Scala3DefDef {
    // The pickler-side machinery builds a trailing `using Continuation[T]` clause for this --
    // T is the function's own real (possibly value-class-erased) return type, never the
    // pickler's own `T | CoroutineSuspended` wrap (that stays Scala3TreePickler's job). `$completion`
    // is a fixed, Kettle-synthesized identifier that can never collide with a Kotlin-sourced name
    // (Kotlin identifiers cannot start with `$` followed by a reserved word this way in source, and
    // this is never a real Kotlin-sourced parameter name).
    val trailingUsingParam = ifOrNull(isSuspend) {
        Scala3Param(NES($$"$completion"), Scala3TypeRef.continuation(returnType.toScala3()))
    }

    val valueClassMemberBridge = ownerIsValueClass && (!hasDispatchableTwin || signature.realHostNameMangled)

    return Scala3DefDef(
        name = name,
        returnType = signature.erasedReturn
            ?: (if (isAbstract && returnType.isDirectResult)
                Scala3TypeRef.OBJECT else returnType.toScala3()),
        typeParams = mappedTypeParams,
        receiverParam = signature.receiverParam,
        contextParams = signature.contextParams,
        params = signature.params,
        hasParamClause = hasParameterClause,
        jvmOwnerInternalName = jvmOwnerInternalName,
        jvmOwnerIsStatic = jvmOwnerIsStatic,
        valueClassMangledHost = signature.realHostNameMangled,
        isAbstract = isAbstract,
        jvmMethodName = jvmMethodName,
        targetName = ifOrNull(isPropertyAccessor && !jvmOwnerIsStatic) { jvmMethodName },
        suspendClause = trailingUsingParam?.let { SuspendClause(it, suspendBoxedReturn()) },
        directBridgeReturn = bridges.directBridgeReturn,
        directBridgeParamIndices = bridges.directBridgeParamIndices,
        directBridgeReceiver = bridges.directBridgeReceiver,
        directBridgeUnderlying = bridges.directBridgeUnderlying,
        valueClassMemberBridge = valueClassMemberBridge,
        reifiedClassParams = reifiedClassParams,
    )
}

/** One concrete overload per dropped-defaulted-parameter combination, each forwarding through kotlinc's own `$default` bridge. */
private fun KFunctionDecl.synthesizeDefaultOverloads(
    primary: Scala3DefDef,
    params: List<Scala3Param>,
    receiverParam: Scala3Param?,
    jvmOwnerIsStatic: Boolean,
    directBridgeParamIndices: Set<Int>,
): List<Scala3DefDef> {
    if (receiverParam != null && !jvmOwnerIsStatic) return []
    val forwarders = mutableListOf<Scala3DefDef>()

    // A strict TRAILING run of Kotlin default-valued value
    // parameters gets one extra Scala-callable overload per dropped suffix length.
    val trailingDefaultRun = valueParameters.asReversed().takeWhile { it.hasDefault }.size
    if (trailingDefaultRun > 0) {
        forwarders += (1..trailingDefaultRun).map { dropCount ->
            val keepCount = params.size - dropCount
            val droppedParams = params.subList(keepCount, params.size).toNonEmpty()
            val mask = (keepCount until params.size).sumOf { 1 shl it }
            primary.copy(
                params = params.subList(0, keepCount).toList(),
                isAbstract = false,
                synthesis = Scala3DefaultForward(
                    droppedParams = droppedParams,
                    mask = mask,
                    droppedDirectResultIndices = (keepCount until params.size).filterTo(mutableSetOf()) { it in directBridgeParamIndices },
                ),
                // A dropped-suffix overload's own params list shrinks -- keep only indices
                // that still exist, so Scala3DefDef's own indices-in-range invariant never
                // trips. DIRECT_BOX_BRIDGE never bridges a defaultForward sibling anyway
                // (it forwards through kotlinc's own $default bounce, a different real host
                // ABI entirely) -- this is purely a safety clamp, not a behavior this
                // sibling needs.
                directBridgeParamIndices = directBridgeParamIndices.filter { it < keepCount }.toSet(),
            )
        }
    }

    // Every non-empty subset of the non-trailing defaulted parameters -- alone, or unioned
    // with a trailing-suffix drop -- gets its own overload (the size-1 subsets are the
    // single-drop siblings). Each forwarder's body
    // still bounces through kotlinc's own real `<name>$default` method with the subset's
    // mask; no Scala default-getter is needed for that. A subset drawn only from inside
    // the trailing run stays excluded, apart from the trailing-block shapes below, which
    // keep a function-typed last parameter and so cannot share a suffix sibling's erasure
    // unless the pre-filter drops them (nonTrailingDefaulted's own range already excludes
    // it): on a same-typed signature it would collide on erasure with a trailing-suffix
    // sibling above (e.g. `sum3(a, b = 10, c = 100)`: drop-b-only would erase to the same
    // `(II)I` the drop-c suffix sibling already owns). The baseline siblings (the
    // trailing suffixes above, then each single non-trailing index) are generated first,
    // so a collision in resolveDefaultOverloadCollisions below only ever refuses a NEW
    // candidate, never displaces one of them. Over KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES
    // candidates, only the single-index siblings are generated, silently, with no diagnostic.
    val trailingRunStart = params.size - trailingDefaultRun
    val nonTrailingDefaulted = (0 until trailingRunStart).filter { valueParameters[it].hasDefault }
    val suffixes = [emptySet<Int>()] +
        (1..trailingDefaultRun).map { k -> (params.size - k until params.size).toSet() }

    fun forwarderDropping(dropped: Set<Int>): Scala3DefDef = primary.copy(
        params = params.filterIndexed { i, _ -> i !in dropped },
        isAbstract = false,
        synthesis = Scala3DefaultForward(
            droppedParams = dropped.sorted().map { params[it] }.toNonEmpty(),
            mask = dropped.sumOf { 1 shl it },
            droppedDirectResultIndices = dropped.filterTo(mutableSetOf()) { it in directBridgeParamIndices },
        ),
        // Generalizes the single-index safety clamp above to an arbitrary dropped SET:
        // every bridged index that is itself dropped is excluded, and every surviving
        // index shifts down by however many dropped indices precede it.
        directBridgeParamIndices = directBridgeParamIndices
            .filter { it !in dropped }
            .map { i -> i - dropped.count { it < i } }
            .toSet(),
    )
    for (dropped in defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)) {
        forwarders += forwarderDropping(dropped)
    }

    // Kotlin's trailing-lambda call passes a positional prefix of the defaulted parameters and then the block
    // alone, so each prefix length gets a flat overload that keeps the block. A candidate whose erasure an
    // earlier sibling already owns is dropped silently instead of refused: it adds a call shape, and its
    // absence breaks no existing one.
    val lastParam = valueParameters.lastOrNull()
    if (trailingDefaultRun >= 2 && lastParam != null && lastParam.type.isKotlinFunctionType) {
        val blockIndex = params.size - 1
        val occupied = ([primary] + forwarders).mapTo(mutableSetOf()) { it.jvmOverloadKey }
        for (k in 1 until trailingDefaultRun) {
            val candidate = forwarderDropping((blockIndex - k until blockIndex).toSet())
            if (occupied.add(candidate.jvmOverloadKey)) forwarders += candidate
        }
    }

    return forwarders
}

/** True for Scala 3's prefix-unary method names (`unary_-`, `unary_!`), declared with no parameter clause. */
private val NonEmptyString.isUnaryOperatorAliasName: Boolean get() = startsWith("unary_")

// A Kotlin `operator`-flagged function whose name matches a recognized Scala operator
// convention (measured by javap: the compiled JVM method name is UNCHANGED by `operator`, e.g.
// `plus`/`get`/`invoke` -- Scala instead relies on the METHOD NAME matching its own symbolic/
// `apply`/`update` conventions) gets one extra alias forwarding to the real, unchanged, plain-named
// method. Deliberately excludes `contains` (Scala already calls a plain-named `contains` method
// directly, no alias needed) and `compareTo`/`rangeTo`/`plusAssign`-style compound-assignment
// operators (a different Scala mechanism -- `Ordered`, `Range`, `var`-rebinding -- not a simple
// rename; a separate, larger problem if ever revisited).
// An operator alias forwarding to a name-mangled value-class method is out of
// table-stakes scope (the alias would need the same .class-scan resolution); skip it.
// Still excludes an ABSTRACT member -- unlike a default-value overload's `$default`
// INVOKESTATIC bounce, `OperatorAliasRuntimeBacking.emitBody` always emits a hardcoded,
// unconditional `INVOKEVIRTUAL` to the real method, which is invalid bytecode against an
// interface's own abstract member (needs `INVOKEINTERFACE`) -- unverified, out of this
// alias's own narrow scope. Also excludes a marked bridge member of either shape: an alias would
// INVOKEVIRTUAL a method that only exists after the emitter's own bridge patching runs.
private fun KFunctionDecl.synthesizeOperatorAlias(
    primary: Scala3DefDef,
    valueClassInSignature: Boolean,
): Scala3DefDef? = nullable {
    assume(!isAbstract && isOperator && !valueClassInSignature && !primary.valueClassMemberBridge)
    val aliasName = KotlinToScala3Mapper.OPERATOR_ALIAS_MAP[name].nn()
    // A paramful `def unary_-(): Vec` rejects bare prefix `-v` ("must be called with () argument"; proof:
    // OperatorOverloadAcceptanceTest), so a unary alias drops its parameter clause -- except on an extension,
    // since Scala3DefDef requires a parameter clause whenever a receiver is present.
    return primary.copy(
        name = aliasName,
        synthesis = Scala3OperatorAlias(name),
        jvmMethodName = primary.jvmMethodName?.takeUnless { it.endsWith("-impl") },
        hasParamClause = !aliasName.isUnaryOperatorAliasName || primary.receiverParam != null,
    )
}

// An @JvmName-renamed declaration is reachable in real Kotlin bytecode under a name the
// Kotlin source never spells (http4k's `@JvmName("create") operator fun invoke`). Expose that REAL name as
// an additional, ordinarily-named Scala member pointing at the SAME declaration -- without this, `create`
// is absent from the derived .tasty's own names table and a Scala consumer's `Response.create(...)` fails
// to COMPILE, not merely at runtime (measured). Deliberately NOT gated on `fn.isOperator`:
// @JvmName divergence is independent of the operator modifier. Still excludes an ABSTRACT
// member for the same reason as the operator alias above: this alternate-named alias is
// unverified against an abstract member's real ABI, and out of its own narrow scope.
// Also excludes a marked value-class member bridge (either shape): unlike a genuine, author-
// chosen `@JvmName` divergence, `jvmMethodName` here is kotlinc's OWN internal ABI-mangling
// hash suffix -- a nonsensical, redundant extra Scala member to expose -- and a `.copy()`
// alias inherits `valueClassMemberBridge = true` too, which would mark a SECOND bridge
// candidate whose own name IS the real mangled name; `ValueClassMemberBridgeRuntimeBacking`'s
// resolve() always looks for a FURTHER `<hostName>-<hash>` suffix beyond `hostName`, so that
// second candidate can never resolve (measured against a real kotlin.time.Duration
// proof -- every arithmetic member's alias entry produced a spurious skip).
// Same reasoning applies to `realHostNameMangled` (an ORDINARY function/member whose own
// PARAMETER directly erases to a value class's underlying, e.g. `render`/`twice`/`metersRaw`):
// its `jvmMethodName` is ALSO kotlinc's own mangle, not an author `@JvmName`, and
// `ModuleFacadeRuntimeBacking`'s `KOTLIN_VALUE_CLASS_MANGLED` resolution for THIS alias would
// scan for a further `<hostName>-<hash>` suffix beyond the already-mangled `hostName` --
// exactly the same never-resolves shape, measured via a real derive of `render`: it silently
// skips a redundant, nonexistent alias while the primary, plain-named `render` forwarder
// itself already resolves and executes correctly.
private fun KFunctionDecl.synthesizeJvmNameAlias(primary: Scala3DefDef, realHostNameMangled: Boolean): Scala3DefDef? =
    ifOrNull(!isAbstract && !isPropertyAccessor && !primary.valueClassMemberBridge && !realHostNameMangled) {
        jvmMethodName?.let { realJvmName -> primary.copy(name = realJvmName) }
    }

context(mapper: KotlinToScala3Mapper)
internal fun KPropertyDecl.toScala3(
    ownerFullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean = true,
    ownerIsValueClass: Boolean = false,
    eraseValueClass: Boolean = false,
    abstractAccessorBridged: Boolean = false,
): Scala3ValDef? = nullable {
    context(location) {
        // kotlinc erases a table-stakes value class at a class property's field and accessors.
        val erased = ifOrNull(eraseValueClass) { Scala3TypeMapping.tableStakesValueClassUnderlying(type) }
        val bridgedGetter = erased == null && !isMutable && !isAbstract && !isOverride && !ownerIsValueClass &&
            (jvmGetterName != null || jvmFieldName == null) && type.isBridgedGenericValueClass
        if (erased == null) {
            val boxedGetter = !isMutable && !isAbstract && !isOverride && !ownerIsValueClass && type.isBoxedGenericValueClass
            mapper.refuseAndAbortIfUnrepresentable(type, "property", ownerFullName dot name, bridgedGetter || boxedGetter)
        }
        // Mirrors KFunctionDecl.map's own `valueClassMemberBridge` computation -- a property getter
        // has no params/receiver/suspend shape to gap-check (unlike a method), so this is simply
        // "owned by a value class AND no real instance-dispatchable getter form exists".
        Scala3ValDef(
            name,
            erased ?: type.toScala3(),
            jvmOwnerInternalName = jvmOwnerInternalName,
            jvmOwnerIsStatic = jvmOwnerIsStatic,
            isMutable = isMutable,
            isAbstract = isAbstract,
            jvmGetterName = jvmGetterName,
            jvmFieldName = jvmFieldName,
            // Abstract property: alias to the real JVM accessor name, or overrides go unimplemented.
            // Also extended to a CONCRETE property that itself overrides something (e.g. a kotlinc
            // DELEGATED_MEMBER forwarder implementing an interface member) -- @targetName does not
            // propagate from an abstract declaration to its override, so the override needs the SAME
            // alias or scalac treats the two as unrelated, ambiguous members (measured: delegated
            // `var cursor`). NOT extended to concrete properties in general -- measured regression
            // (Arrow Either/Option, JvmStaticObjectMember, ValueClass, TypeAlias): a concrete property
            // that overrides nothing has no real accessor name to match, so aliasing it to the naive
            // getX convention creates a spurious duplicate/ambiguous overload instead.
            // A fresh abstract property of a top-level class is the exception: dotc makes every Scala
            // override repeat an inherited @targetName (E164), so it stays unaliased and the emitter
            // patches a two-way name bridge onto the class instead (RuntimeBackingSpec's
            // propertyNameBridges). An abstract OVERRIDE keeps the alias -- bridging it could shadow
            // a final accessor kotlinc already generated higher up (AbstractList.size).
            targetName = ifOrNull((isAbstract && !abstractAccessorBridged) || isOverride) { jvmGetterName },
            valueClassMemberBridge = ownerIsValueClass && !hasDispatchableTwin,
            directBridgeGetter = bridgedGetter,
        )
    }
}

context(mapper: KotlinToScala3Mapper, ownerLocation: KSourceLocation)
internal fun KTypeParam.toScala3(
    ownerFullName: NonEmptyString,
    ownerIsClass: Boolean = false,
    ownerIsMethod: Boolean = false,
    forwarderBacked: Boolean = false,
): Scala3TypeParam? = nullable {
    // Real kotlinc always erases a multi-bound type parameter with a class bound first, regardless of
    // `where`-clause declaration order -- interface bounds keep their relative declaration order after
    // it (ground-truth kotlinc+javap check). `sortedBy` is a stable sort, so this only moves a class
    // bound forward; interface-only or class-only bound lists are unaffected.
    val remainingBounds = upperBounds
        .filter { bound ->
            mapper.refuseAndAbortIfUnrepresentable(bound, "type parameter", ownerFullName dot name)
            bound.toScala3().dottedName != NES("java.lang.Object")
        }.sortedBy { it.isInterface }

    // A type parameter with 2+ representable upper bounds becomes a Scala 3
    // intersection bound (`T <: A & B`) -- the first bound in `upperBound`, bounds 2..n in
    // `additionalUpperBounds`. The `0 -> Any` and `1 -> single` behaviours fall straight out: `drop(1)`
    // on a 0- or 1-element list is empty. The per-bound `unrepresentableReason` refusal in the
    // `remainingBounds` filter above still refuses a multi-bound with one unrepresentable bound.
    val mapped = remainingBounds.map { it.toScala3() }

    // A class-level applied bound is pickled with address-based references by the class-level type-parameter
    // writer, whether it is self-referencing, names a sibling type parameter, or is one of several bounds.
    //
    // Several interface-only bounds, one of them applied, stay refused. kotlinc erases such a parameter to
    // the first bound as declared; dotc's `erasedGlb` picks one of the interfaces by its own order, so for a
    // Comparable-first `where T : Comparable<T>, T : Serializable` Scala's constructor and member descriptors
    // name `Serializable` while the host class only has the `Comparable` ones: the derive compiles and a
    // Scala caller then fails with NoSuchMethodError. Reconciling that needs overloads added to the host
    // class; a class bound listed first erases the same way on both sides and ships.
    if (ownerIsClass && remainingBounds.size > 1 && remainingBounds.all { it.isInterface } && mapped.any { it.isApplied }) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND,
            "type parameter",
            ownerFullName dot name,
            "the class type parameter has several interface bounds, one of them applied; kotlinc erases it to the " +
                "first bound while Scala erases the intersection by its own order, so the host class lacks the " +
                "constructor and member descriptors a Scala caller links against",
        )
    }

    // A METHOD-level type parameter whose own upper bound transitively references itself
    // (`fun <T : Comparable<T>> maxOf(...)`) is supported when it has a SINGLE bound: the bound-aware
    // `JvmErasure.descriptorOf`, fed `def.typeParams.associate { it.name to it.upperBound }` at
    // `VarargOverloadDisambiguation`'s method-forwarder call site, erases it to that bound's OWN raw
    // erasure (`Ljava/lang/Comparable;`), matching kotlinc's real
    // `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` descriptor.
    //
    // The MULTI-bound case (`where T : Comparable<T>, T : Serializable`) erases differently on the two
    // sides: kotlinc takes the FIRST bound, dotc's `erasedGlb` picks one interface by its own rule. A member
    // of an owner whose methods get a facade forwarder reconciles that by declaring the Scala erasure on the
    // forwarder ([Scala3TypeParam.scalaErasure]); a class member has no forwarder, so it stays refused.
    //
    // A SIBLING-typed bound (Arrow's `Atomic.update <V, U: V, R>` -- U's bound is V, not U) is NOT
    // self-referential and must NOT be refused; `referencesTypeParam` only matches when `name` itself
    // appears, transitively, inside one of the parameter's own upper bounds' type arguments.
    if (ownerIsMethod && !forwarderBacked && remainingBounds.size > 1 && remainingBounds.any { it.referencesTypeParam(name) }) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER,
            "type parameter",
            ownerFullName dot name,
            "the member's type parameter has MULTIPLE upper bounds and one of them references itself; " +
                "Kotlin erases a multi-bound to its FIRST bound while Scala's TypeErasure.erasedGlb " +
                "picks one by its own rule, and a class member has no forwarder to reconcile the two " +
                "descriptors; only the single-bound case is supported.",
        )
    }

    // A method type parameter bounded by an enclosing class type parameter needs no refusal:
    // Scala3TreePickler.defDef threads its real enclosing Scala3ClassDef through
    // selfAwareConstructorLevelTypeParam, emitting a TYPEREF -> THIS -> TYPEREF <owner> chain.

    // Several interface bounds: dotc picks the lexicographically smallest erased name, kotlinc the first.
    val scalaErasure = ifOrNull(ownerIsMethod && forwarderBacked && remainingBounds.all { it.isInterface }) {
        mapped.minByOrNull { JvmErasure.internalNameOf(it).toString() }
    }?.takeIf { it != mapped.first() }

    return Scala3TypeParam(
        name = name,
        variance = variance.toScala3(),
        upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY,
        additionalUpperBounds = mapped.drop(1),
        scalaErasure = scalaErasure,
    )
}

/** True when this type transitively refers to the type parameter named [paramName] in one of its own type arguments. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.referencesTypeParam(paramName: NonEmptyString): Boolean =
    referencesTypeParamRecursive(this, paramName, mapper)

private val referencesTypeParamRecursive =
    DeepRecursiveFunction3<KTypeRef, NonEmptyString, KotlinToScala3Mapper, Boolean> { (ref, paramName, mapper) ->
        ref.typeArguments.any { arg ->
            (arg.isTypeParameterRef && arg.simpleName == paramName) || callRecursive(arg, paramName, mapper)
        }
    }

/** True when [this@boundReferencesOtherTypeParam] transitively refers to a type parameter other than [paramName] in its type arguments. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.referencesOtherTypeParam(paramName: NonEmptyString): Boolean =
    referencesOtherTypeParamRecursive(this, paramName, mapper)

private val referencesOtherTypeParamRecursive =
    DeepRecursiveFunction3<KTypeRef, NonEmptyString, KotlinToScala3Mapper, Boolean> { (ref, paramName, mapper) ->
        ref.typeArguments.any { arg ->
            (arg.isTypeParameterRef && arg.simpleName != paramName) || callRecursive(arg, paramName, mapper)
        }
    }

internal fun KVariance.toScala3(): Scala3Variance = when (this) {
    KVariance.INVARIANT -> Scala3Variance.INVARIANT
    KVariance.IN -> Scala3Variance.CONTRAVARIANT
    KVariance.OUT -> Scala3Variance.COVARIANT
}
