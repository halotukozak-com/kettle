@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("FunctionMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.SuspendBoxedReturn
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.nullable

internal class ErasedPrimarySignature(
    val erasedReturn: Scala3TypeRef?,
    val contextParams: List<Scala3Param>,
    val receiverParam: Scala3Param?,
    val valueClassInSignature: Boolean,
    val realHostNameMangled: Boolean,
    val params: List<Scala3Param>,
)

/** The extension receiver as a leading parameter, refusing a receiver type that has no representation. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KFunctionDecl.receiverParam(
    fullName: NonEmptyString,
    ownerIsValueClass: Boolean,
    erasedReceiver: Scala3TypeRef?,
): Scala3Param? = extensionReceiver?.let { receiver ->
    if (erasedReceiver == null) {
        // Same machinery as every other type reference: a generic (applied) receiver type
        // such as `Either<A, B>` is rejected here, not specially handled -- this is a
        // pre-existing limit, not specific to extension functions.
        val receiverInfo = Scala3TypeMapping.unrepresentableInfo(
            receiver.type,
            genericValueClassBridged = representsGenericValueClassReceiver(receiver.type, ownerIsValueClass),
        )
        if (receiverInfo != null) {
            mapper.refuseAndAbort(receiverInfo.construct, "extension function", fullName, receiverInfo.reason)
        }
    }
    val rawReceiver = isAbstract && receiver.type.isDirectResult && namesRuntimeResult(fullName)
    val receiverRef = erasedReceiver ?: if (rawReceiver) rawResult(receiver.type) else receiver.type.toScala3()
    Scala3Param(receiver.name, receiverRef)
}

/**
 * Whether a raw `Result` position can be typed with kettle-runtime's opaque `Result`. kettle-runtime is compiled
 * against the derived kotlin-stdlib, so that cannot name it, and a redeclared `Continuation.resumeWith` has to
 * keep the signature it overrides.
 */
private fun KFunctionDecl.namesRuntimeResult(fullName: NonEmptyString): Boolean =
    !fullName.startsWith("kotlin.") && name != NES("resumeWith")

/**
 * kotlinc mangles the name of every member returning a `Result`; only a top-level function keeps the plain name. An
 * abstract member has a bridge for the non-null, non-suspend shape only, so the others are refused.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KFunctionDecl.isMangledByResultReturn(
    fullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    memberOwner: MemberOwner,
): Boolean {
    val mangled = returnType.isResult && !ownerIsValueClass &&
        (!jvmOwnerIsStatic || memberOwner != MemberOwner.OTHER)
    return mangled
}

/** Maps the return type, context parameters, receiver and value parameters, erasing direct value-class positions. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
internal fun KFunctionDecl.erasePrimarySignature(
    fullName: NonEmptyString,
    seqForwarded: Boolean,
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    reifiedClassParams: List<NonEmptyString>,
    memberOwner: MemberOwner,
): ErasedPrimarySignature {
    // A table-stakes `@JvmInline value class` at a DIRECT non-nullable return
    // position erases to its underlying primitive/String; every other value-class shape (generic,
    // nullable, non-primitive underlying, nested) falls through to the unchanged unrepresentableReason
    // refusal.
    val returnUnderlying = erasedReturnUnderlying(ownerIsValueClass)

    // A suspend function delivers its result boxed through the Continuation, so a value-class return keeps
    // its boxed class instead of the erased underlying type.
    val erasedReturn = returnUnderlying.takeUnless { isSuspend }

    if (erasedReturn == null) {
        mapper.refuseAndAbortIfUnrepresentable(
            returnType,
            "function",
            fullName,
            genericValueClassBridged = representsGenericValueClassReturn(returnType, ownerIsValueClass),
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
        mapper.refuseAndAbortIfUnrepresentable(
            type,
            "contextual function",
            fullName,
            genericValueClassBridged = bridgesContextParameter(type, ownerIsValueClass),
        )
        Scala3Param(name, if (type.isAnyValValueClass()) type.anyValReference() else type.toScala3())
    }

    // Same direct-position erase as a value parameter -- a receiver is an ordinary leading
    // parameter at the real compiled ABI, so a table-stakes value class receiver (Meters, no
    // own type params, no interface) must erase here too, not fall through to class-derivation
    // representability: erasing is the already-proven, forwarder-backed path; boxing a value
    // class into a position kotlinc itself never boxes would typecheck from Scala and throw at
    // runtime, exactly the hazard this whole mechanism exists to avoid.
    val erasedReceiver = extensionReceiver?.let { erasedUnderlying(it.type, ownerIsValueClass) }
    val receiverParam = receiverParam(fullName, ownerIsValueClass, erasedReceiver)

    var valueClassInSignature = returnUnderlying != null || erasedReceiver != null
    val bridgedGenericReceiver = extensionReceiver?.type?.let { bridgesPosition(it, ownerIsValueClass) } == true
    // MEASURED: the real compiled host name is mangled only by a PARAMETER-position erasure --
    // a return-only erasure (`fun mint(raw: Long): UserId`) compiles to a plain, unmangled name.
    // Tracked separately from `valueClassInSignature` (which stays return-inclusive, driving the
    // unrelated suspend/default-argument refusals below) to pick the correct host-name lookup.
    // A suspend member returning a value class is mangled even though its parameters are not: only a
    // top-level (static facade) suspend function keeps the plain name.
    val nullableValueClassReceiver = extensionReceiver?.type?.let {
        it.isBoxedGenericValueClass || (it.isValueClass && it.isNullable)
    } == true
    // A non-static member returning a nullable generic value class is mangled too; the static facade keeps the plain name.
    val nullableValueClassReturn = returnType.isBoxedGenericValueClass && !jvmOwnerIsStatic
    val defaultedBridgedReturn = returnType.isBridgedGenericValueClass && !jvmOwnerIsStatic &&
        valueParameters.any { it.hasDefault }
    val bridgedContext = contextParameters.any { (_, type) -> bridgesContextParameter(type, ownerIsValueClass) }
    var realHostNameMangled = isMangledByResultReturn(fullName, jvmOwnerIsStatic, ownerIsValueClass, memberOwner) ||
        erasedReceiver != null || bridgedGenericReceiver || nullableValueClassReceiver ||
        nullableValueClassReturn || defaultedBridgedReturn || bridgedContext ||
        (isSuspend && returnUnderlying != null && !jvmOwnerIsStatic) ||
        (suspendDeliversBoxed(returnType, ownerIsValueClass) && !jvmOwnerIsStatic) ||
        (!jvmOwnerIsStatic && returnType.isAnyValValueClass()) ||
        contextParameters.any { it.type.isAnyValValueClass() }
    val params = valueParameters.map { vp ->
        // Same direct-position erase as the return type above.
        val erased = erasedParameterUnderlying(vp, ownerIsValueClass)
        if (erased == null) {
            mapper
                .refuseAndAbortIfUnrepresentable(
                    vp.type,
                    "function",
                    fullName,
                    genericValueClassBridged = representsGenericValueClassParameter(vp.type, ownerIsValueClass),
                )
        } else {
            valueClassInSignature = true
            realHostNameMangled = true
        }
        if (bridgesParameter(vp, ownerIsValueClass)) {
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

        // Abstract member, direct Result param: no DirectBoxBridge to hide behind, so the raw value is passed.
        val mapped = erased ?: if (isAbstract && vp.type.isDirectResult) {
            if (namesRuntimeResult(fullName)) rawResult(vp.type) else Scala3TypeRef.OBJECT
        } else if (vp.isAnyParameter) {
            Scala3TypeRef.ANY
        } else {
            vp.type.toScala3()
        }
        val repeated = vp.isVararg && !isAbstract && seqForwarded && repeatsAtItsPosition(vp)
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
 * A non-null, non-vararg `Any` parameter is `scala.Any`: a Scala value class is not an `AnyRef`, so it could not be
 * passed to `Object`. Scala `Any` erases to `Object`, so the JVM descriptor is unchanged. Returns, type arguments,
 * bounds and properties keep `Object`.
 */
private val KValueParam.isAnyParameter: Boolean
    get() = !isVararg && type == KTypeRef.ANY

/**
 * Whether the `vararg` [param] is a repeated parameter at its position in the list. The Seq erasure of a repeated
 * parameter differs from the host array, which a Scala implementor of an abstract member would miss, so callers keep
 * the array there. One in the middle of the list ends its Scala parameter clause and the parameters after it form the
 * next clause; the value-class bridges rebuild only a trailing vararg, so a value class in the signature keeps the
 * array.
 */
private fun KFunctionDecl.repeatsAtItsPosition(param: KValueParam): Boolean =
    param === valueParameters.last() || !hasValueClassInSignature

/** What declares a function that is mapped, where that decides whether a reified variant can be replayed. */
internal enum class MemberOwner { OBJECT, CLASS, NESTED_CLASS, ENUM, OTHER }

private val MemberOwner.holdsClassBody: Boolean
    get() = this == MemberOwner.CLASS || this == MemberOwner.NESTED_CLASS || this == MemberOwner.ENUM

private val KFunctionDecl.hasValueClassInSignature: Boolean
    get() = returnType.isValueClass || extensionReceiver?.type?.isValueClass == true ||
        (valueParameters.map { it.type } + contextParameters.map { it.type }).any { it.isValueClass }

/**
 * The reified type parameters that get a trailing `using` evidence parameter: non-empty exactly when the host body's
 * markers are all simple (see [KFunctionDecl.reifiedMarkersAreSimple]) and the function is a plain top-level
 * function, a `@JvmStatic` member, or a non-suspend member of an object or companion (final by construction, so the
 * facade forwarder replays the host body against the object's instance) whose compiled signature the forwarder can
 * extend. A member of an ordinary class, nested or not, is replayed on the class itself, as an added method (Kotlin allows `inline` only on
 * final members), against its name-mangled host method when a value class occurs in its signature. One that needs a `KTypeOf` is split into a flat method
 * taking the evidence and an `inline` method under the Kotlin name, so only a call of the latter puts
 * `kettle-runtime-reflect` on the classpath. A member that captures its type in an
 * object expression is the exception: its callers need that artifact for the inline method anyway. A context parameter is a leading
 * parameter of the host descriptor and stays a leading `using` clause ahead of the evidence. Everything that would
 * change the host descriptor (suspend, value classes) stays refused. A trailing `vararg` is accepted: the facade takes
 * a `Seq` there and the variant copies it into the array the host body reads. A defaulted parameter is accepted: its
 * `$default` sibling is rewritten the same way.
 * The evidence is a `ClassTag`, except for the parameters [reifiedKTypeVariantParams] names.
 */
internal fun KFunctionDecl.reifiedClassVariantParams(
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    memberOwner: MemberOwner = MemberOwner.OTHER,
): List<NonEmptyString> {
    val hostIsReachable = jvmOwnerIsStatic ||
        (memberOwner == MemberOwner.OBJECT && !isSuspend) ||
        memberOwner.holdsClassBody
    val eligible = hostHoldsReifiedMarker == true && reifiedMarkersAreSimple && hostIsReachable &&
        !ownerIsValueClass && !isAbstract
    return if (eligible) typeParameters.filter { it.isReified }.map { it.name } else []
}

/**
 * The reason a function with a reified type parameter gets no evidence-taking variant, for the refusal message. The
 * conditions follow [reifiedClassVariantParams]; a body whose markers cannot be rewritten is the general case, where
 * only kotlinc's call-site inlining reifies the parameter.
 */
internal fun KFunctionDecl.reifiedRefusalDetail(
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    memberOwner: MemberOwner,
): String {
    val replayable = hostHoldsReifiedMarker != null && reifiedMarkersAreSimple && !jvmOwnerIsStatic
    val cause = when {
        ownerIsValueClass -> "it is a member of a value class, whose methods run on the unboxed value"

        isAbstract -> "it is abstract, so there is no body to replay with an evidence parameter"

        replayable && isSuspend ->
            "it is a suspend member, whose compiled signature cannot be extended with an evidence parameter"

        replayable && memberOwner != MemberOwner.OBJECT && !memberOwner.holdsClassBody ->
            "it is a member of an interface or local declaration, which has no body to replay on"

        else -> null
    }
    return cause?.let { "has a reified type parameter, which only kotlinc's call-site inlining can reify, and $it" }
        ?: "has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller " +
        "can never trigger; the compiled fallback method has no representable runtime shape"
}

/** The parameters of [reifiedClassParams] whose evidence is a `KTypeOf` because the host body asks for `typeOf`. */
internal fun KFunctionDecl.reifiedKTypeVariantParams(reifiedClassParams: List<NonEmptyString>): List<NonEmptyString> =
    reifiedClassParams.filter { it in reifiedKTypeParameterNames }

internal class DirectResultBridges(
    val directBridgeReturn: Boolean,
    val directBridgeParamIndices: Set<Int>,
    val directBridgeReceiver: Boolean,
    val directBridgeContextIndices: Set<Int>,
    val directBridgeUnderlying: Map<Int, Scala3TypeRef>,
    val directBridgeReturnNullable: Boolean,
    val directBridgeNullableParamIndices: Set<Int>,
)

context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.computeDirectResultBridges(ownerIsValueClass: Boolean): DirectResultBridges {
    fun KTypeRef.isBridged() = bridgesPosition(this, ownerIsValueClass)
    // A DIRECT, non-nullable kotlin.Result<T> reference -- the position real kotlinc compiles
    // to a bare java.lang.Object, never box-impl'd. Computed from the ORIGINAL KTypeRef (still
    // nullability-aware), before .toScala3() drops it -- a nullable or generic-argument-nested
    // Result position (kotlinc already boxes those itself) deliberately stays unmarked. Result
    // is always excluded from tableStakesValueClassUnderlying (erasedReturn/erased above are
    // always null for it), so no interaction with the value-class erase path exists here.
    // An abstract member is bridged only at a generic value class position or a `Result` return.
    val directBridgeReturn = bridgesReturn(returnType, ownerIsValueClass) || returnType.isDirectResult ||
        (!isAbstract && returnType.isNullableBridgedGenericValueClass)
    val directBridgeReturnNullable = directBridgeReturn && returnType.isNullableBridgedGenericValueClass
    val directBridgeParamIndices = valueParameters
        .asSequence()
        .withIndex()
        .filter { [_, vp] -> (!isAbstract && vp.type.isDirectResult) || bridgesParameter(vp, ownerIsValueClass) }
        .map { it.index }
        .toSet()
    val directBridgeNullableParamIndices = directBridgeParamIndices
        .filter { valueParameters[it].type.isNullableBridgedGenericValueClass }
        .toSet()
    val directBridgeContextIndices = contextParameters
        .withIndex()
        .filter { [_, param] -> bridgesContextParameter(param.type, ownerIsValueClass) }
        .map { it.index }
        .toSet()
    // The receiver is the same direct position, checked against the ORIGINAL extensionReceiver's
    // KTypeRef for the identical reason: a nullable or generic-argument-nested receiver is already
    // boxed by kotlinc itself. An abstract member bridges only a generic value class receiver, like its return
    // and parameter siblings above; it has no forwarder for `Result`.
    val receiverType = extensionReceiver?.type
    val directBridgeReceiver = (!isAbstract && receiverType?.isDirectResult == true) ||
        receiverType?.isBridged() == true
    val underlying = buildMap {
        if (directBridgeReturnNullable || (directBridgeReturn && bridgesReturn(returnType, ownerIsValueClass))) {
            returnType.bridgedUnderlying?.let { put(Scala3DefDef.BRIDGE_RETURN, it) }
        }
        receiverType
            ?.takeIf { directBridgeReceiver && it.isBridged() }
            ?.bridgedUnderlying
            ?.let { put(Scala3DefDef.BRIDGE_RECEIVER, it) }
        for (index in directBridgeContextIndices) {
            contextParameters[index]
                .type.bridgedUnderlying
                ?.let { put(Scala3DefDef.contextBridgeKey(index), it) }
        }
        for (index in directBridgeParamIndices) {
            val param = valueParameters[index]
            if (bridgesParameter(param, ownerIsValueClass)) param.type.bridgedUnderlying?.let { put(index, it) }
        }
    }
    return DirectResultBridges(
        directBridgeReturn,
        directBridgeParamIndices,
        directBridgeReceiver,
        directBridgeContextIndices,
        underlying,
        directBridgeReturnNullable,
        directBridgeNullableParamIndices,
    )
}

/**
 * The box marker of a suspend function returning a value class over a reference type, else null. Over a
 * primitive root kotlinc always delivers the box, so nothing needs boxing there.
 */
context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.suspendBoxedReturn(): SuspendBoxedReturn? {
    if (returnType.isBridgedGenericValueClass) {
        val underlying = returnType.valueClassUnderlying?.takeIf { !it.isTypeParameterRef && !it.isValueClass }
        return ifOrNull(!Scala3TypeMapping.valueClassHasPrimitiveRoot(returnType)) {
            SuspendBoxedReturn(underlying?.toScala3() ?: Scala3TypeRef.OBJECT, nullableReturn = false)
        }
    }
    val rootUnderlying = Scala3TypeMapping.tableStakesValueClassUnderlying(returnType)
    return ifOrNull(isSuspend && rootUnderlying != null && !Scala3TypeMapping.valueClassHasPrimitiveRoot(returnType)) {
        SuspendBoxedReturn(rootUnderlying, returnType.isNullable)
    }
}

/**
 * True when the return type pickles as `T | Null`: a nullable reference-typed return. A suspend function, a
 * value class and a direct `Result` already map to a different JVM shape, so they keep their plain type.
 */
private fun KFunctionDecl.hasUnionNullReturn(signature: ErasedPrimarySignature): Boolean =
    returnType.isNullable && !isSuspend && signature.erasedReturn == null &&
        !returnType.isValueClass && !returnType.isDirectResult

/** Builds the full-arity DefDef every synthesized overload and alias is copied from. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
internal fun KFunctionDecl.buildPrimaryDefDef(
    fullName: NonEmptyString,
    jvmOwnerIsStatic: Boolean,
    ownerIsValueClass: Boolean,
    mappedTypeParams: List<Scala3TypeParam>,
    signature: ErasedPrimarySignature,
    bridges: DirectResultBridges,
    reifiedClassParams: List<NonEmptyString>,
    reifiedKTypeParams: List<NonEmptyString>,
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

    val bridgesGenericValueClass = genericValueClassBridgeable(ownerIsValueClass) &&
        (
            valueParameters.any { bridgesParameter(it, ownerIsValueClass) } ||
                listOfNotNull(returnType, extensionReceiver?.type).any { bridgesPosition(it, ownerIsValueClass) }
        )
    // An override of an interface member keeps its real instance twin, but that twin returns the interface type,
    // so a member bridging a generic value class still needs its own box-typed method patched in.
    val valueClassMemberBridge = ownerIsValueClass &&
        (!hasDispatchableTwin || signature.realHostNameMangled || bridgesGenericValueClass)

    return Scala3DefDef(
        name = name,
        returnType = signature.erasedReturn ?: returnType.toScala3(),
        typeParams = mappedTypeParams,
        receiverParam = signature.receiverParam,
        contextParams = signature.contextParams,
        params = signature.params,
        hasParamClause = hasParameterClause,
        jvmOwnerInternalName = jvmOwnerInternalName,
        jvmOwnerIsStatic = jvmOwnerIsStatic,
        valueClassMangledHost = signature.realHostNameMangled,
        isAbstract = isAbstract,
        isProtected = visibility == KVisibility.PROTECTED,
        isFinal = (isFinal && !isAbstract) ||
            refusesScalaOverride(ownerIsValueClass, signature.realHostNameMangled, bridges),
        jvmMethodName = jvmMethodName,
        targetName = ifOrNull(isPropertyAccessor && !jvmOwnerIsStatic) { jvmMethodName },
        suspendClause = trailingUsingParam?.let { SuspendClause(it, suspendBoxedReturn()) },
        directBridgeReturn = bridges.directBridgeReturn,
        directBridgeReturnNullable = bridges.directBridgeReturnNullable,
        directBridgeParamIndices = bridges.directBridgeParamIndices,
        directBridgeNullableParamIndices = bridges.directBridgeNullableParamIndices,
        directBridgeReceiver = bridges.directBridgeReceiver,
        directBridgeContextIndices = bridges.directBridgeContextIndices,
        directBridgeUnderlying = bridges.directBridgeUnderlying,
        valueClassMemberBridge = valueClassMemberBridge,
        anyValDispatch = !ownerIsValueClass && dispatchesAnyValOverride(),
        reifiedClassParams = reifiedClassParams,
        reifiedKTypeParams = reifiedKTypeParams,
        reifiedDelegateDescriptor = reifiedDelegateDescriptor.takeIf { reifiedClassParams.isNotEmpty() },
        reifiedDelegatesToOverload = reifiedDelegatesToOverload && reifiedClassParams.isNotEmpty(),
        reifiedCapturedSuperclasses = reifiedCapturedSuperclasses.mapValues { (_, internalName) ->
            val path = internalName.toString()
            Scala3TypeRef(NES(path.substringBeforeLast('/').replace('/', '.')), NES(path.substringAfterLast('/')))
        },
        nullableReturn = hasUnionNullReturn(signature),
    )
}

/**
 * An open concrete member keeps its Kotlin body under the name-mangled host method that Kotlin callers invoke. Where
 * that method can be made to dispatch to a Scala override of the typed one ([dispatchesToOverride]), the override
 * works. Otherwise the member is pickled `final`, so the override is a compile error instead of a silent wrong result.
 */
context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.refusesScalaOverride(
    ownerIsValueClass: Boolean,
    hostNameMangled: Boolean,
    bridges: DirectResultBridges,
): Boolean {
    if (isFinal || isAbstract || ownerIsValueClass || isPropertyAccessor) {
        return false
    }
    val kotlinCallsAnotherMethod = hostNameMangled || bridgesReturn(returnType, ownerIsValueClass) ||
        returnType.isNullableBridgedGenericValueClass
    return kotlinCallsAnotherMethod && !dispatchesToOverride(bridges) && !dispatchesAnyValOverride()
}

/**
 * Whether the runtime backing rewrites the host method of this open member: it needs a bridge between the typed and
 * the host method, public visibility (the dispatch looks both up reflectively), and neither `suspend` nor `vararg`.
 */
private fun KFunctionDecl.dispatchesToOverride(bridges: DirectResultBridges): Boolean =
    visibility == KVisibility.PUBLIC && !isSuspend && valueParameters.none { it.isVararg } &&
        (
            bridges.directBridgeReturn || bridges.directBridgeReceiver ||
                bridges.directBridgeParamIndices.isNotEmpty() || bridges.directBridgeContextIndices.isNotEmpty()
        )
