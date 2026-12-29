@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("FunctionMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.erasesAnyVal
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.toNonEmpty

/** One concrete overload per dropped-defaulted-parameter combination, each forwarding through kotlinc's own `$default` bridge. */
internal fun KFunctionDecl.synthesizeDefaultOverloads(
    primary: Scala3DefDef,
    params: List<Scala3Param>,
    receiverParam: Scala3Param?,
    jvmOwnerIsStatic: Boolean,
    directBridgeParamIndices: Set<Int>,
): List<Scala3DefDef> {
    if (receiverParam != null && !jvmOwnerIsStatic) return []
    // Kotlin passes the omitted parameters to its `$default` bridge as the bits of one Int mask; a longer function gets a second one.
    if (params.size > Int.SIZE_BITS) return []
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
                    droppedDirectResultIndices = (keepCount until params.size).filterTo(mutableSetOf()) {
                        it in
                            directBridgeParamIndices
                    },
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
    // `(II)I` the drop-c suffix sibling already owns). The trailing suffixes are generated
    // first and the other sets keep earlier parameters first, so a collision in
    // resolveDefaultOverloadCollisions below keeps the overload a positional Kotlin call
    // means. Over KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES candidates, only the
    // single-index siblings are generated, silently, with no diagnostic.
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

    return splitAroundRepeated(forwarders, params, valueParameters, ::forwarderDropping)
}

/**
 * [forwarders] with each overload rewritten that drops a defaulted parameter before the repeated one, when the
 * repeated element type fits that parameter: `f(x, d, rest*)` and `f(x, rest*)` both take `f(1, 2)`. Such an
 * overload takes the repeated parameter in a list of its own, `f(x)(rest*)(block)`, and is joined by `f(x)(block)`,
 * which leaves the repeated parameter out and passes it empty to the host. Measured: with all three, every
 * positional call resolves, also with several such parameters. A named call that omits one of two same-typed
 * parameters still reaches only the overload that keeps the earlier one. [dropping] builds the overload that drops
 * the given parameter indices.
 */
private fun splitAroundRepeated(
    forwarders: List<Scala3DefDef>,
    params: List<Scala3Param>,
    valueParameters: List<KValueParam>,
    dropping: (Set<Int>) -> Scala3DefDef,
): List<Scala3DefDef> {
    val repeated = params.indexOfFirst { it.isVararg }
    val element = params
        .getOrNull(repeated)
        ?.type
        ?.typeArguments
        ?.singleOrNull() ?: return forwarders

    val result = mutableListOf<Scala3DefDef>()
    for (forwarder in forwarders) {
        val dropped = droppedIndices(forwarder, params.size)
        val ambiguous = repeated !in dropped &&
            dropped.any { clashes(params[it], valueParameters[it], element, it < repeated) }
        if (ambiguous) {
            val position = repeated - dropped.count { it < repeated }
            result += forwarder.copy(splitBefore = [position])
            val withoutRepeated = dropping(dropped + repeated)
            result += withoutRepeated.copy(
                splitBefore = listOfNotNull(position.takeIf { it > 0 && it < withoutRepeated.params.size }),
            )
        } else {
            result += forwarder
        }
    }
    return result
}

private fun droppedIndices(forwarder: Scala3DefDef, count: Int): Set<Int> {
    val mask = (forwarder.synthesis as? Scala3DefaultForward)?.mask ?: 0
    return (0 until count).filterTo(mutableSetOf()) { mask and (1 shl it) != 0 }
}

/** Whether omitting [value] frees a position that the repeated [element] type would fill. */
private fun clashes(
    param: Scala3Param,
    value: KValueParam,
    element: Scala3TypeRef,
    beforeRepeated: Boolean
): Boolean = beforeRepeated && value.hasDefault && (param.type == element || param.type == Scala3TypeRef.ANY)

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
// An operator alias of a name-mangled value-class method (a bridged generic value class receiver, parameter or
// return) is kept: it carries its primary's markers and is backed by the same kind of entry, found by the real
// method's name. An alias of a method whose value class is erased to its underlying type
// (`valueClassInSignature`) stays out of scope, and so does a value-class member bridge with no bridged position:
// its alias would need a bridge the real member never needed.
// Still excludes an ABSTRACT member -- unlike a default-value overload's `$default`
// INVOKESTATIC bounce, `OperatorAliasRuntimeBacking.emitBody` always emits a hardcoded,
// unconditional `INVOKEVIRTUAL` to the real method, which is invalid bytecode against an
// interface's own abstract member (needs `INVOKEINTERFACE`) -- unverified, out of this
// alias's own narrow scope.
internal fun KFunctionDecl.synthesizeOperatorAlias(
    primary: Scala3DefDef,
    valueClassInSignature: Boolean,
): Scala3DefDef? = nullable {
    assume(!isAbstract && isOperator && (!valueClassInSignature || primary.erasesAnyVal()))
    assume(!primary.valueClassMemberBridge || primary.hasDirectBridge || primary.erasesAnyVal())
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
internal fun KFunctionDecl.synthesizeJvmNameAlias(primary: Scala3DefDef, realHostNameMangled: Boolean): Scala3DefDef? =
    ifOrNull(!isAbstract && !isPropertyAccessor && !primary.valueClassMemberBridge && !realHostNameMangled) {
        // A hyphen is kotlinc's own value-class mangle (`toString-impl`, `getDays-UwyO8pc`): the static helper has a
        // different descriptor than the member, so an alias under that name would declare a method no class file has.
        jvmMethodName?.takeUnless { '-' in it }?.let { realJvmName -> primary.copy(name = realJvmName) }
    }

/**
 * [overloads] followed by their curried twins and by their `suspend` lambda twins, each only when the build switched
 * its feature on.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.withCurriedTwins(
    overloads: List<Scala3DefDef>,
    jvmOwnerIsStatic: Boolean
): List<Scala3DefDef> {
    val curried = if (mapper.features.curriedInline) {
        overloads.mapNotNull { synthesizeCurriedInline(it, jvmOwnerIsStatic) }
    } else {
        emptyList()
    }
    val suspending = if (mapper.features.suspendLambdaOverloads) {
        overloads.filterNot { it.erasesAnyVal() }.mapNotNull { it.synthesizeSuspendLambdaInline(jvmOwnerIsStatic) }
    } else {
        emptyList()
    }
    val suspendingCurried = if (mapper.features.suspendLambdaOverloads) {
        curried.mapNotNull { it.synthesizeSuspendLambdaCurried() }
    } else {
        emptyList()
    }
    return overloads + curried + suspending + suspendingCurried
}

/**
 * The curried `inline` twin of [flat] for a Kotlin trailing lambda: `body("c") { b => ... }` next to the flat
 * `body("c", b => ...)`. [flat] is the primary method or one of its omitted-default overloads, so each reachable
 * shorter call gets its own twin. Only a plain function qualifies: no context or reified parameter, no `suspend`,
 * no `vararg`, at least one parameter before the function one, not abstract, and an
 * extension receiver only on a static owner. The twin keeps the Scala name and is told apart from the flat method
 * by `@targetName`.
 */
internal fun KFunctionDecl.synthesizeCurriedInline(flat: Scala3DefDef, jvmOwnerIsStatic: Boolean): Scala3DefDef? {
    val trailingKotlin = valueParameters.lastOrNull() ?: return null
    val trailing = flat.params.lastOrNull() ?: return null
    // An omitted-default overload may have dropped the lambda itself, leaving another parameter last.
    val endsInLambda = with(Scala3TypeMapping) { trailingKotlin.type.isKotlinFunctionType } &&
        trailing.name == trailingKotlin.name
    val qualifies =
        endsInLambda && flat.params.size >= 2 && flat.params.none { it.isVararg } && flat.splitBefore.isEmpty() &&
            (flat.receiverParam == null || jvmOwnerIsStatic) && flat.isPlainForCurrying
    return flat.takeIf { qualifies }?.copy(
        params = flat.params.dropLast(1),
        synthesis = Scala3CurriedInline(trailing),
        targetName = NES(flat.name.toString() + CURRIED_TARGET_NAME_SUFFIX),
        directBridgeParamIndices = emptySet(),
        directBridgeNullableParamIndices = emptySet(),
        directBridgeReturn = false,
        directBridgeReceiver = false,
        directBridgeContextIndices = emptySet(),
        valueClassMangledHost = false,
        valueClassMemberBridge = false,
    )
}

/** No context or reified parameter, no `suspend`, no value-class bridging, not abstract, and a real host method. */
private val Scala3DefDef.isPlainForCurrying: Boolean
    get() = contextParams.isEmpty() && suspendClause == null &&
        reifiedClassParams.isEmpty() && reifiedTagParams.isEmpty() && !isAbstract && targetName == null &&
        hasParamClause &&
        (synthesis == null || synthesis is Scala3DefaultForward)

private const val CURRIED_TARGET_NAME_SUFFIX: String = "\$curried"
