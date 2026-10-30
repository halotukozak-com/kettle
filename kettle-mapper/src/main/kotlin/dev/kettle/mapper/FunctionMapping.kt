package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType
import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.intermediate.UnsupportedFeature
import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.util.Name
import dev.kettle.util.ifOrNull
import dev.kettle.util.nn
import dev.kettle.util.nullable
import dev.kettle.util.onNull
import dev.kettle.util.reason
import dev.kettle.util.toNonEmpty

context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.isDirectResult(): Boolean = dottedName == "kotlin.Result" && !isNullable

/**
 * Maps one Kotlin function to one or more [Scala3DefDef]s, the SINGLE shared mapping point for all
 * three routings (top-level facade, class member, object member): the ordinary, unchanged full-arity
 * one, PLUS one extra SYNTHESIZED overload per dropped-defaulted-parameter combination (below).
 *
 * When [this@mapFunction] carries an [KFunctionDecl.extensionReceiver], it becomes parameter clause 1
 * of the resulting [Scala3DefDef] ([Scala3DefDef.receiverParam]) — validated by the exact same
 * [Scala3TypeMapping.unrepresentableReason] machinery as every other type reference, so a generic
 * (applied) receiver type is rejected here for free, not specially handled. There is deliberately NO
 * grouping of same-receiver functions: measurement showed that Scala 3 itself desugars `extension (x:
 * T) { ... }` clauses into independent DEFDEFs before pickling, so one Kotlin extension function maps
 * to one independent [Scala3DefDef], exactly as any other function. This is also why two same-named
 * extension functions declared on different receiver types are intentionally BOTH emitted as sibling
 * members of their owner — that is exactly the Scala 3 overload shape required, and collapsing them
 * here would silently drop one.
 *
 * [jvmOwnerIsStatic] is passed IN by the caller, because this function cannot tell the three routings
 * apart from [this@mapFunction] alone -- true for a file-facade member (a static on the real Kotlin
 * host class), false for a plain object's member (an INSTANCE method reached through `INSTANCE`), and
 * false-but-irrelevant for a class/enum member (no module-class forwarder is ever built for a root
 * class's own methods).
 *
 * Each SYNTHESIZED overload drops a member of a strict TRAILING run of Kotlin default-valued
 * parameters, Scala-callable with that many fewer trailing arguments — `kettle-tasty-emitter`'s
 * runtime backing gives each a real forwarding body that computes kotlinc's own `<name>$default` mask
 * and `INVOKESTATIC`s it (`DefaultArgumentGroundTruthTest` measures that ABI). Returns `emptyList()` on
 * refusal (mirrors the old `mapFunction(...): Scala3DefDef?` returning null — every call site now
 * `flatMap`s instead of `mapNotNull`s).
 *
 * The trailing run gets one overload per dropped suffix length; a second, more general rule
 * additionally gives every non-empty SUBSET of the defaulted parameters that are NOT in the trailing
 * run its own overload dropping exactly that subset — alone, or combined with a trailing-suffix drop
 * (`fun f(a: Int, b: Int = 1, c: Int, d: Int = 2)` becomes callable as `f(a, c)` / `f(a, c, d = ..)` /
 * `f(a = .., c = ..)`, with `b` and/or `d` holding kotlinc's real defaults). One exclusion: a subset
 * drawn only from inside the trailing run gets no sibling of its own (the trailing-run overloads
 * already cover it, and a sibling would collide on erasure with one of them). The candidate count is
 * capped at `KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES`; over the cap, only the single-parameter subsets are
 * generated, exactly as the trailing-run and single-drop rules alone would have produced, with no new
 * diagnostic.
 *
 * An ABSTRACT member (`fn.isAbstract`) gets the SAME overloads as a concrete one: each reduced-arity
 * overload is pickled as a concrete method backed by kotlinc's own shared `$default` static bridge,
 * while the unchanged full-arity def alone stays deferred. An extension receiver or a context
 * parameter also suppresses the extra overloads (the existing exclusion guard below, inherited
 * unchanged by the subset rule): kotlinc's `$default` leading-parameter shape for those combinations
 * was not part of `DefaultArgumentGroundTruthTest`'s measurement, so rather than guess, Kettle degrades
 * to the pre-existing behaviour (full-arity method only, defaults unrepresented) for exactly those
 * functions. A synthesized overload whose JVM-erased signature collides with an existing overload of
 * the same name is refused per-overload by `resolveDefaultOverloadCollisions` (the module still
 * compiles).
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.map(
    ownerFullName: String,
    jvmOwnerIsStatic: Boolean = true,
    ownerIsValueClass: Boolean = false,
): List<Scala3DefDef> = nullable {
    context(location) {
        val fullName = "$ownerFullName.$name"

        // Previously an UNUSED registry entry -- reified functions were
        // silently mapped as ordinary generic methods with no refusal at all: a `reified` type parameter
        // is achieved ENTIRELY by kotlinc inlining the function's SOURCE at every call site; its own
        // separately-compiled fallback method (kept for Java interop) carries no runtime type info a Scala
        // caller could ever supply, so calling it directly -- unavoidable, since Scala cannot inline Kotlin
        // source -- throws at runtime (measured: a real InvocationTargetException) rather than doing
        // anything useful. Refused here, before any other mapping, so the whole function is excluded from
        // TASTY with a located, categorised warning instead of being silently exposed as a runtime trap.
        if (typeParameters.any { it.isReified }) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.REIFIED_TYPE_PARAMETER,
                "function",
                fullName,
                "has a reified type parameter -- only reachable via kotlinc's own source inlining, which " +
                    "a Scala caller can never trigger; the compiled fallback method has no representable " +
                    "runtime shape",
            )
        }

        // A value class's own static-only member ships behind a patched instance bridge; only the
        // shapes that bridge does not cover stay refused. Gated on ownerIsValueClass (matching this
        // check's two siblings below) because hasDispatchableTwin=false also means "a plain/companion
        // object's own static-only member" since the extractor-side fix widened that fact -- that
        // shape is bridged entirely differently (jvmOwnerIsStatic, no value-class erasure involved) and
        // must never hit this value-class-specific refusal.
        if (ownerIsValueClass && !hasDispatchableTwin) {
            valueClassMemberBridgeGap("is a static-only @JvmInline value class member")?.let { reason ->
                mapper.refuseAndAbort(UnsupportedConstruct.VALUE_CLASS_MEMBER_BRIDGE, "function", fullName, reason)
            }
        }

        // A method-level type parameter is representable -- measurement showed the DEFDEF-level
        // TYPEPARAM's flags match constructorLevelTypeParam's shape exactly (no PRIVATE/LOCAL/variance), so
        // Scala3TreePickler needs no new writer, only this mapper-gate change. Reuse mapTypeParam, which
        // already refuses+diagnoses an unrepresentable bound or a multiple-upper-bounds shape via the
        // UnsupportedFeature registry. Kotlin method type parameters are always KVariance.INVARIANT (declaration-site variance
        // is a class-level construct in Kotlin), so mapVariance needs no special-casing here.
        val mappedTypeParams = typeParameters.map { param ->
            param.map(fullName, ownerIsMethod = true).nn()
        }
        if (isOutOfScope) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE,
                "function",
                fullName,
                "uses parameter kinds $skippedParameterKinds, which Kettle cannot represent",
            )
        }
        if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(name)) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.NON_IDENTIFIER_NAME,
                "function",
                fullName,
                "name is not a plain identifier",
            )
        }

        // A table-stakes `@JvmInline value class` at a DIRECT non-nullable return
        // position erases to its underlying primitive/String; every other value-class shape (generic,
        // nullable, non-primitive underlying, nested) falls through to the unchanged unrepresentableReason
        // refusal.
        val erasedReturn = Scala3TypeMapping.tableStakesValueClassUnderlying(returnType)
        if (erasedReturn == null) {
            mapper.refuseAndAbortIfUnrepresentable(returnType, "function", fullName)
        }

        // Kotlin context parameters become a leading Scala 3 `using` clause. Each is
        // gated by the same representability machinery every other parameter gets -- an unrepresentable
        // context type refuses the whole function with a diagnostic rather than emitting a broken clause.
        // Measurement found EXTENSION_WITH_USING_IS_REPRODUCIBLE == true: the context+extension-receiver
        // combination needs no refusal here -- real scalac's own using-clause TASTY shape for it is exactly
        // what Kettle's existing receiverClause/splitClause/clause pickler machinery already produces once
        // a leading context clause is prepended.
        val contextParams = contextParameters.map { (name, type) ->
            if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(name)) {
                mapper.refuseAndAbort(
                    UnsupportedConstruct.NON_IDENTIFIER_NAME,
                    "contextual function",
                    fullName,
                    "its context parameter name '$name' is not a plain identifier",
                )
            }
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
            erasedReceiver.onNull {
                // Same machinery as every other type reference: a generic (applied) receiver type
                // such as `Either<A, B>` is rejected here, not specially handled — this is a
                // pre-existing limit, not specific to extension functions.
                val receiverReason = Scala3TypeMapping.unrepresentableReason(receiver.type)
                if (receiverReason != null) {
                    mapper.refuseAndAbort(
                        Scala3TypeMapping.unrepresentableConstruct(receiver.type)!!,
                        "extension function",
                        fullName,
                        receiverReason,
                    )
                }
            }
            if (valueParameters.any { it.name == receiver.name }) {
                mapper.refuseAndAbort(
                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                    "extension function",
                    fullName,
                    "its receiver name '${receiver.name}' collides with one of its own parameters",
                )
            }
            Scala3Param(receiver.name, erasedReceiver ?: receiver.type.toScala3())
        }

        var valueClassMangledHost = erasedReturn != null || erasedReceiver != null
        // MEASURED: the real compiled host name is mangled only by a PARAMETER-position erasure --
        // a return-only erasure (`fun mint(raw: Long): UserId`) compiles to a plain, unmangled name.
        // Tracked separately from `valueClassMangledHost` (which stays return-inclusive, driving the
        // unrelated suspend/default-argument refusals below) to pick the correct host-name lookup.
        var realHostNameMangled = erasedReceiver != null
        val params = valueParameters.mapIndexed { index, vp ->
            // Same direct-position erase as the return type above.
            val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(vp.type).onNull {
                mapper.refuseAndAbortIfUnrepresentable(vp.type, "function", fullName)
            }
            if (erased != null) {
                valueClassMangledHost = true
                realHostNameMangled = true
            }
            // A NULLABLE value-class parameter is boxed, not erased -- but real kotlinc still
            // name-mangles it exactly like a direct-position one (measured: `show-YmLhRnQ`). Only a
            // RETURN position skips the mangle (return type never participates in JVM overload
            // resolution), so this check is parameter-scoped, mirroring the erase check above.
            if (erased == null && vp.type.isValueClass && vp.type.isNullable) {
                valueClassMangledHost = true
                realHostNameMangled = true
            }

            if (vp.isVararg && index != valueParameters.lastIndex) {
                mapper.refuseAndAbort(
                    UnsupportedConstruct.OTHER,
                    "function",
                    fullName,
                    "its vararg parameter '${vp.name}' is not the last parameter; Scala 3 requires a " +
                        "repeated parameter to be last in its clause",
                )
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
            val mapped = erased ?: if (isAbstract && vp.type.dottedName == "kotlin.Result" && !vp.type.isNullable) {
                Scala3TypeRef.OBJECT
            } else {
                vp.type.toScala3()
            }
            if (vp.isVararg && mapped.simpleName == "Array" && mapped.typeArguments.singleOrNull()?.let {
                    it.packageName == "scala" && it.simpleName in KotlinToScala3Mapper.SCALA_PRIMITIVE_NAMES
                } == true
            ) {
                mapper.refuseAndAbort(
                    UnsupportedConstruct.OTHER,
                    "function",
                    fullName,
                    "its vararg parameter '${vp.name}' has a JVM-primitive element type; only " +
                        "reference element types are supported",
                )
            }

            Scala3Param(vp.name, mapped, isVararg = vp.isVararg)
        }

        // A DIRECT, non-nullable kotlin.Result<T> reference -- the position real kotlinc compiles
        // to a bare java.lang.Object, never box-impl'd. Computed from the ORIGINAL KTypeRef (still
        // nullability-aware), before .toScala3() drops it -- a nullable or generic-argument-nested
        // Result position (kotlinc already boxes those itself) deliberately stays unmarked. Result
        // is always excluded from tableStakesValueClassUnderlying (erasedReturn/erased above are
        // always null for it), so no interaction with the value-class erase path exists here.
        // Scoped to concrete members only -- an abstract member has no forwarder to bridge.
        val directBridgeReturn = !isAbstract && returnType.dottedName == "kotlin.Result" && !returnType.isNullable
        val directBridgeParamIndices = if (isAbstract) {
            emptySet()
        } else {
            valueParameters
                .asSequence()
                .withIndex()
                .filter { (_, vp) -> vp.type.dottedName == "kotlin.Result" && !vp.type.isNullable }
                .map { it.index }
                .toSet()
        }
        // The receiver is the same direct position, checked against the ORIGINAL extensionReceiver's
        // KTypeRef for the identical reason: a nullable or generic-argument-nested receiver is already
        // boxed by kotlinc itself. Scoped to concrete members only, same as the return/param siblings
        // above -- an abstract member has no forwarder to bridge.
        val receiverType = extensionReceiver?.type
        val directBridgeReceiver =
            !isAbstract && receiverType != null && receiverType.dottedName == "kotlin.Result" &&
                !receiverType.isNullable

        // A value-class-mangled function with a Kotlin default parameter is a documented narrow
        // gap -- the reduced-arity default overload would need its own mangled-name resolution AND kotlinc's
        // `<name>$default` is itself mangled; deferred. Refuse the whole function with a located diagnostic
        // rather than emit a forwarder that cannot resolve.
        if (valueClassMangledHost && valueParameters.any { it.hasDefault }) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.VALUE_CLASS,
                "function",
                fullName,
                "takes or returns a @JvmInline value class AND has a default-valued parameter; the " +
                    "name-mangled reduced-arity overload is not yet representable",
            )
        }

        // The interaction between the trailing Continuation parameter and kotlinc's own
        // `<name>$default` mask-based overload synthesis has not been measured against a real
        // fixture (SUSPEND-02 SC4) -- refusing the whole function rather than emitting an unverified
        // shape, mirroring the valueClassMangledHost+default precedent immediately above.
        if (isSuspend && valueParameters.any { it.hasDefault }) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING,
                "function",
                fullName,
                "is a suspend function AND has a default-valued parameter; the interaction between the " +
                    $$"trailing Continuation parameter and kotlinc's own $default overload synthesis has not " +
                    "been measured against a real fixture (SUSPEND-02 SC4) -- refusing rather than emitting " +
                    "an unverified shape",
            )
        }

        // 51-04's own real end-to-end measurement: SuspendRuntimeBacking.verify (51-03) performs an
        // EXACT host-name/descriptor lookup only for a suspend forwarder, never consulting
        // hostNameResolution/KOTLIN_VALUE_CLASS_MANGLED the way an ordinary forwarder does -- so a
        // value-class-erased suspend function's real, kotlinc-mangled host method name is never found
        // and its forwarder is silently SKIPPED, even though the function's own TASTY signature would
        // otherwise still be emitted (a real, measured NoSuchMethodError-shaped trap). Refused here,
        // before emission, mirroring the suspend+default-argument refusal immediately above.
        if (isSuspend && valueClassMangledHost) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING,
                "function",
                fullName,
                "is a suspend function AND takes or returns a @JvmInline value class; the real compiled " +
                    "host method's name-mangled form is not resolvable by the suspend forwarder's exact " +
                    "host-name lookup (measured: a real, located runtime-backing skip, SUSPEND-02 SC4) -- " +
                    "refusing rather than emitting a signature with no working forwarder behind it",
            )
        }

        // A kotlin.Any return needs nothing special: the real host boxes the value itself and returns
        // an Object. A bare type-parameter return stays refused -- its boxing depends on the call site.
        if (valueClassMangledHost && returnType.isTypeParameterRef) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.VALUE_CLASS,
                "function",
                fullName,
                "takes or returns a @JvmInline value class AND returns a type parameter; whether the " +
                    "returned value class is boxed depends on the call site's type argument",
            )
        }

        // Scala3DefDef's own invariants THROW on a collision; a throw inside the mapper is not a
        // diagnostic, it aborts the whole module. Refuse explicitly, in the mapper's own established
        // mapper.refuse-and-return-null style, before ever constructing the Scala3DefDef.
        if (contextParams.any { cp -> params.any { it.name == cp.name } } ||
            (receiverParam != null && contextParams.any { it.name == receiverParam.name })
        ) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                "contextual function",
                fullName,
                "one of its context parameter names collides with its receiver or one of its own parameters",
            )
        }

        // The trailing `using Continuation[T]` clause 51-01 built the pickler-side machinery for --
        // T is the function's own real (possibly value-class-erased) return type, never the
        // pickler's own `T | CoroutineSuspended` wrap (that stays Scala3TreePickler's job). `$completion`
        // is a fixed, Kettle-synthesized identifier that can never collide with a Kotlin-sourced name
        // (Kotlin identifiers cannot start with `$` followed by a reserved word this way in source, and
        // this is never a real Kotlin-sourced parameter name).
        val trailingUsingParam = ifOrNull(isSuspend) {
            Scala3Param($$"$completion", Scala3TypeRef.continuation(returnType.toScala3()))
        }

        val valueClassMemberBridge = ownerIsValueClass && (!hasDispatchableTwin || realHostNameMangled)
        if (valueClassMemberBridge && hasDispatchableTwin) {
            valueClassMemberBridgeGap("is a name-mangled @JvmInline value class member")?.let { reason ->
                mapper.refuseAndAbort(UnsupportedConstruct.VALUE_CLASS_MEMBER_BRIDGE, "function", fullName, reason)
            }
        }

        val primary = Scala3DefDef(
            name = name,
            returnType = erasedReturn
                ?: (
                    if (isAbstract && returnType.dottedName == "kotlin.Result" && !returnType.isNullable) {
                        Scala3TypeRef.OBJECT
                    } else {
                        returnType.toScala3()
                    }
                ),
            typeParams = mappedTypeParams,
            receiverParam = receiverParam,
            contextParams = contextParams,
            params = params,
            hasParamClause = true,
            jvmOwnerInternalName = jvmOwnerInternalName,
            jvmOwnerIsStatic = jvmOwnerIsStatic,
            valueClassMangledHost = realHostNameMangled,
            isAbstract = isAbstract,
            jvmMethodName = jvmMethodName,
            suspendClause = trailingUsingParam?.let(::SuspendClause),
            directBridgeReturn = directBridgeReturn,
            directBridgeParamIndices = directBridgeParamIndices,
            directBridgeReceiver = directBridgeReceiver,
            valueClassMemberBridge = valueClassMemberBridge,
        )

        // Default-value overloads: no context parameter, and EITHER no extension receiver OR a
        // JVM-static owner. An ABSTRACT member is now INCLUDED here too -- each synthesized
        // overload is pickled concrete (`isAbstract = false` below), backed by kotlinc's own
        // shared `$default` static bridge; only `primary` (the unchanged full-arity def) stays
        // deferred. `params`/`fn.valueParameters` are the same length and order (the loop above
        // builds `params` by iterating `fn.valueParameters` 1:1), so index-aligning them is safe.
        if (contextParams.isNotEmpty()) {
            return listOf(primary)
        }
        val forwarders = mutableListOf<Scala3DefDef>()

        if (receiverParam == null || jvmOwnerIsStatic) {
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
                        synthesis = Scala3DefaultForward(droppedParams = droppedParams, mask = mask),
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
            // with a trailing-suffix drop -- gets its own overload (the size-1 subsets ARE the
            // single-drop siblings this loop used to build on its own). Each forwarder's body
            // still bounces through kotlinc's own real `<name>$default` method with the subset's
            // mask; no Scala default-getter is needed for that. A subset drawn only from inside
            // the trailing run stays excluded, apart from the trailing-block shapes below, which
            // keep a function-typed last parameter and so cannot share a suffix sibling's erasure
            // unless the pre-filter drops them (nonTrailingDefaulted's own range already excludes
            // it): on a same-typed signature it would collide on erasure with a trailing-suffix
            // sibling above (e.g. `sum3(a, b = 10, c = 100)`: drop-b-only would erase to the same
            // `(II)I` the drop-c suffix sibling already owns). Already-shipped siblings (the
            // trailing suffixes above, then each single non-trailing index) are generated first,
            // so a collision in resolveDefaultOverloadCollisions below only ever refuses a NEW
            // candidate, never displaces one of them. Over KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES
            // candidates, only the single-index siblings are generated, exactly as before --
            // silently, with no new diagnostic.
            val trailingRunStart = params.size - trailingDefaultRun
            val nonTrailingDefaulted = (0 until trailingRunStart).filter { valueParameters[it].hasDefault }
            val suffixes =
                listOf(emptySet<Int>()) +
                    (1..trailingDefaultRun).map { k -> (params.size - k until params.size).toSet() }

            fun forwarderDropping(dropped: Set<Int>): Scala3DefDef = primary.copy(
                params = params.filterIndexed { i, _ -> i !in dropped },
                isAbstract = false,
                synthesis = Scala3DefaultForward(
                    droppedParams = dropped.sorted().map { params[it] }.toNonEmpty(),
                    mask = dropped.sumOf { 1 shl it },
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
            if (trailingDefaultRun >= 2 && lastParam != null && lastParam.type.isKotlinFunctionType()) {
                val blockIndex = params.size - 1
                val occupied = (listOf(primary) + forwarders).mapTo(mutableSetOf()) { jvmOverloadKey(it) }
                for (k in 1 until trailingDefaultRun) {
                    val candidate = forwarderDropping((blockIndex - k until blockIndex).toSet())
                    if (occupied.add(jvmOverloadKey(candidate))) forwarders += candidate
                }
            }
        }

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
        // interface's own abstract member (needs `INVOKEINTERFACE`) -- unverified, out of DEFARG-04's
        // own narrow scope. Also excludes a marked bridge member of either shape: an alias would
        // INVOKEVIRTUAL a method that only exists after the emitter's own bridge patching runs.
        if (!isAbstract && isOperator && !valueClassMangledHost && !valueClassMemberBridge) {
            KotlinToScala3Mapper.OPERATOR_ALIAS_MAP[name]?.let { aliasName ->
                // Scala 3's prefix-unary convention (`-v`, `!v`) requires the method be declared with NO
                // parameter clause AT ALL -- `def unary_-: Vec`, never `def unary_-(): Vec` -- ground-truth
                // measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary alias
                // rejects bare prefix syntax ("method unary_- ... must be called with () argument"),
                // forcing callers to write `v.unary_-()` explicitly instead. This mirrors the SAME
                // hasParamClause = false idiom CaseClassSynthesis/EnumSynthesis already use for their own
                // genuinely-nullary synthesized members (toString/hashCode/productArity/...) -- every OTHER
                // Kotlin-derived member, including this SAME function's own primary plain-named copy, keeps
                // hasParamClause = true unconditionally (Kotlin call syntax always uses explicit parens,
                // even for a zero-arg method).
                // EXCEPT when `primary` itself is a Kotlin EXTENSION function (receiverParam != null):
                // Scala3DefDef's own invariant requires hasParamClause = true whenever a receiver is
                // present -- a real kotlin-stdlib crash (operator fun T.unaryMinus() declared as an
                // extension) hit this exact combination (BISECT probe, minimal fix only).
                val isUnaryAlias = aliasName.startsWith("unary_")
                forwarders += primary.copy(
                    name = aliasName,
                    synthesis = Scala3OperatorAlias(Name(name)),
                    hasParamClause = !isUnaryAlias || primary.receiverParam != null,
                )
            }
        }

        // An @JvmName-renamed declaration is reachable in real Kotlin bytecode under a name the
        // Kotlin source never spells (http4k's `@JvmName("create") operator fun invoke`). Expose that REAL name as
        // an additional, ordinarily-named Scala member pointing at the SAME declaration -- without this, `create`
        // is absent from the derived .tasty's own names table and a Scala consumer's `Response.create(...)` fails
        // to COMPILE, not merely at runtime (measured). Deliberately NOT gated on `fn.isOperator`:
        // @JvmName divergence is independent of the operator modifier. Still excludes an ABSTRACT
        // member for the same reason as the operator alias above: this alternate-named alias is
        // unverified against an abstract member's real ABI, and out of DEFARG-04's own narrow scope.
        // Also excludes a marked value-class member bridge (either shape): unlike a genuine, author-
        // chosen `@JvmName` divergence, `jvmMethodName` here is kotlinc's OWN internal ABI-mangling
        // hash suffix -- a nonsensical, redundant extra Scala member to expose -- and a `.copy()`
        // alias inherits `valueClassMemberBridge = true` too, which would mark a SECOND bridge
        // candidate whose own name IS the real mangled name; `ValueClassMemberBridgeRuntimeBacking`'s
        // resolve() always looks for a FURTHER `<hostName>-<hash>` suffix beyond `hostName`, so that
        // second candidate can never resolve (measured: 62.1-03's own real kotlin.time.Duration
        // proof -- every arithmetic member's alias entry produced a spurious skip).
        // Same reasoning applies to `realHostNameMangled` (an ORDINARY function/member whose own
        // PARAMETER directly erases to a value class's underlying, e.g. `render`/`twice`/`metersRaw`):
        // its `jvmMethodName` is ALSO kotlinc's own mangle, not an author `@JvmName`, and
        // `ModuleFacadeRuntimeBacking`'s `KOTLIN_VALUE_CLASS_MANGLED` resolution for THIS alias would
        // scan for a further `<hostName>-<hash>` suffix beyond the already-mangled `hostName` --
        // exactly the same never-resolves shape, measured via a real derive of `render`: it silently
        // skips a redundant, nonexistent alias while the primary, plain-named `render` forwarder
        // itself already resolves and executes correctly.
        if (!isAbstract && !valueClassMemberBridge && !realHostNameMangled) {
            jvmMethodName?.let { realJvmName ->
                forwarders += primary.copy(name = realJvmName)
            }
        }

        // Refuse any synthesized overload whose JVM-erased signature collides with an earlier
        // entry of the same name (e.g. `fun clash(a, b = 1, c, d = 2)` -- drop-d and drop-b both erase to
        // `(III)`). Done here, with this function's own precise `fn.location`, so a single-declaration
        // collision names the function's real source line; the same pass is also chained at every mapped-
        // function call site to catch a cross-declaration collision.
        (listOf(primary) + forwarders).resolveDefaultOverloadCollisions(ownerFullName)
    }
}.orEmpty()

context(mapper: KotlinToScala3Mapper)
internal fun KPropertyDecl.map(
    ownerFullName: String,
    jvmOwnerIsStatic: Boolean = true,
    ownerIsValueClass: Boolean = false,
    eraseValueClass: Boolean = false,
    abstractAccessorBridged: Boolean = false,
): Scala3ValDef? = nullable {
    context(location) {
        // kotlinc erases a table-stakes value class at a class property's field and accessors.
        val erased = ifOrNull(eraseValueClass) { Scala3TypeMapping.tableStakesValueClassUnderlying(type) }.onNull {
            mapper.refuseAndAbortIfUnrepresentable(type, "property", "$ownerFullName.$name")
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
            // `prop.isAbstract` was NOT read anywhere in this mapper before this
            // change -- thread it into the constructed Scala3ValDef.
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
        )
    }
}

context(mapper: KotlinToScala3Mapper, ownerLocation: KSourceLocation)
internal fun KTypeParam.map(
    ownerFullName: String,
    ownerIsClass: Boolean = false,
    ownerIsMethod: Boolean = false,
): Scala3TypeParam? = nullable {
    // Real kotlinc always erases a multi-bound type parameter with a class bound first, regardless of
    // `where`-clause declaration order -- interface bounds keep their relative declaration order after
    // it (ground-truth kotlinc+javap check). `sortedBy` is a stable sort, so this only moves a class
    // bound forward; interface-only or class-only bound lists are unaffected.
    val remainingBounds = upperBounds
        .filter { bound ->
            mapper.refuseAndAbortIfUnrepresentable(bound, "type parameter", "$ownerFullName.$name")
            bound.toScala3().dottedName != "java.lang.Object"
        }.sortedBy { it.isInterface }

    // A type parameter with 2+ representable upper bounds becomes a Scala 3
    // intersection bound (`T <: A & B`) -- the first bound in `upperBound`, bounds 2..n in
    // `additionalUpperBounds`. The `0 -> Any` and `1 -> single` behaviours fall straight out: `drop(1)`
    // on a 0- or 1-element list is empty. The per-bound `unrepresentableReason` refusal in the
    // `remainingBounds` filter above still refuses a multi-bound with one unrepresentable bound.
    val mapped = remainingBounds.map { it.toScala3() }

    // A single self-referencing class bound (`Sorter<T : Comparable<T>>`) is pickled with address-based
    // references; several bounds, or a bound naming another type parameter, have no measured TASTY form yet.
    if (ownerIsClass && mapped.any { it.isApplied }) {
        val appliedBound = mapped.first { it.isApplied }
        if (remainingBounds.size > 1 || remainingBounds.any { boundReferencesOtherTypeParam(it, name) }) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND,
                "type parameter",
                "$ownerFullName.$name",
                "class-level bound '$appliedBound' is one of several bounds or references another type parameter; " +
                    "Kettle cannot yet emit this shape for a real Scala consumer",
            )
        }
    }

    // A METHOD-level type
    // parameter whose own upper bound transitively references itself (`fun <T : Comparable<T>>
    // maxOf(...)`) USED to hit a descriptor bug: the module-facade forwarder's erasure table erased the
    // bounded method type-param to `Object` in its descriptor, mismatching kotlinc's real, bound-erased
    // method. This was fixed for the SINGLE-bound case: a `typeParamBounds: Map<String, Scala3TypeRef>`
    // threaded into the bound-aware `JvmErasure.descriptorOf`, via `def.typeParams.associate { it.name to
    // it.upperBound }` at `VarargOverloadDisambiguation`'s method-forwarder call site, now erases a single bound
    // to that bound's OWN raw erasure (`Ljava/lang/Comparable;`), matching kotlinc's real
    // `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` descriptor -- confirmed by
    // fresh kotlinc+javap ground truth. The single-bound case is therefore SUPPORTED; the guard below
    // is narrowed, not deleted, to `remainingBounds.size > 1`.
    //
    // The MULTI-bound case (`where T : Comparable<T>, T : Serializable`) remains refused -- NOT because
    // of Object erasure anymore, but because Kotlin erases a multi-bound method type parameter to its
    // FIRST bound while Scala's `TypeErasure.erasedGlb` uses a lexicographic tie-break
    // (`Comparable & Serializable` -> `Serializable` in Scala, `Comparable` in Kotlin) -- a real,
    // still-unfixed descriptor divergence, descoped to v2; do NOT fix `TypeErasure.erasedGlb`'s
    // ordering here. `FBoundedMethodTypeParamNarrowingTest` pins this exact boundary -- do not widen
    // or delete this guard without updating that test's own KDoc first.
    //
    // A SIBLING-typed bound (Arrow's `Atomic.update <V, U: V, R>` -- U's bound is V, not U) is NOT
    // self-referential and must NOT be refused; `boundReferencesTypeParam` below only matches when
    // `param.name` itself appears, transitively, inside one of `param`'s own upper bounds' type
    // arguments -- untouched by this narrowing.
    if (ownerIsMethod && remainingBounds.size > 1 && remainingBounds.any { boundReferencesTypeParam(it, name) }) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER,
            "type parameter",
            "$ownerFullName.$name",
            "the method type parameter has MULTIPLE upper bounds and one of them references itself; " +
                "Kotlin erases a multi-bound to its FIRST bound while Scala's TypeErasure.erasedGlb " +
                "uses a lexicographic tie-break, so Kettle's forwarder descriptor cannot match " +
                "kotlinc's erased signature for this case; only the single-bound case is supported.",
        )
    }

    // An enclosing-class-type-parameter-bound mapper.refuse (ENCLOSING_CLASS_TYPE_PARAM_BOUND) used to live
    // here. It was removed once the pickler crash it guarded against was fixed -- Scala3TreePickler
    // .defDef now threads its real enclosing Scala3ClassDef through selfAwareConstructorLevelTypeParam,
    // so a method type parameter bounded by an enclosing class type parameter emits a real
    // TYPEREF -> THIS -> TYPEREF <owner> chain. The corresponding UnsupportedConstruct enum entry is
    // RETAINED but unused, per UnsupportedFeature.kt's retained-but-unused convention.

    return Scala3TypeParam(
        name = name,
        variance = this.variance.toScala3(),
        upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY,
        additionalUpperBounds = mapped.drop(1),
    )
}

/** True when [bound] transitively refers to the type parameter named [paramName] in one of its own type arguments. */
context(mapper: KotlinToScala3Mapper)
internal fun boundReferencesTypeParam(bound: KTypeRef, paramName: String): Boolean = bound.typeArguments.any { arg ->
    (arg.isTypeParameterRef && arg.simpleName == paramName) || boundReferencesTypeParam(arg, paramName)
}

/** True when [bound] transitively refers to a type parameter other than [paramName] in its type arguments. */
context(mapper: KotlinToScala3Mapper)
internal fun boundReferencesOtherTypeParam(bound: KTypeRef, paramName: String): Boolean =
    bound.typeArguments.any { arg ->
        (arg.isTypeParameterRef && arg.simpleName != paramName) || boundReferencesOtherTypeParam(arg, paramName)
    }

context(mapper: KotlinToScala3Mapper)
internal fun KVariance.toScala3(): Scala3Variance = when (this) {
    KVariance.INVARIANT -> Scala3Variance.INVARIANT
    KVariance.IN -> Scala3Variance.CONTRAVARIANT
    KVariance.OUT -> Scala3Variance.COVARIANT
}
