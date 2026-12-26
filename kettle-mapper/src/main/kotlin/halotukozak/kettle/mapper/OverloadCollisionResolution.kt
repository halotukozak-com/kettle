package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.erasesAnyVal
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot

private data class OperatorSignature(
    val name: NonEmptyString,
    val receiverType: Scala3TypeRef?,
    val paramTypes: List<Scala3TypeRef>,
)

/**
 * Drops a synthesized operator-alias [Scala3DefDef] (`synthesis is Scala3OperatorAlias`, never a
 * real, ordinarily-named one) whose (name, receiver type, parameter types) signature collides with an
 * earlier entry already produced for the SAME owner, keeping the earlier entry and refusing the later
 * one as [UnsupportedConstruct.MEMBER_NAME_COLLISION] rather than emitting a duplicate-signature TASTY
 * member (a real scalac double-definition error at the CONSUMER'S compile time, not Kettle's own).
 *
 * The only realistic collision is two DIFFERENT Kotlin operator functions of the same owner mapping to
 * the SAME Scala alias name with the SAME parameter types — e.g. both `get(Int)` and `invoke(Int)`
 * alias to `apply(Int)`. An ordinary, plain-Kotlin-named method can never coincidentally collide with a
 * symbolic alias (`+`, `-`, ...): those characters are not legal Kotlin identifiers. Kotlin itself
 * already rejects two members sharing (name, erased parameter types), so a non-alias entry never needs
 * dropping here for that reason.
 *
 * The one original member it does drop is a member whose name is not a plain identifier and whose
 * JVM-encoded name ([scalaJvmName]) equals the real JVM name of another member with the same erased
 * parameters: the forwarder that makes the encoded name callable would shadow that other member.
 */
context(mapper: KotlinToScala3Mapper)
internal fun List<Scala3DefDef>.resolveOperatorAliasCollisions(ownerFullName: NonEmptyString): List<Scala3DefDef> =
    keepingCurriedTwins { it.resolveOperatorAliasCollisionsUntwinned(ownerFullName) }

context(mapper: KotlinToScala3Mapper)
private fun List<Scala3DefDef>.resolveOperatorAliasCollisionsUntwinned(
    ownerFullName: NonEmptyString
): List<Scala3DefDef> = context(KSourceLocation.UNKNOWN) {
    val seenSignatures = mutableSetOf<OperatorSignature>()
    val realJvmKeys = filter { it.synthesis == null }.mapTo(mutableSetOf()) { it.realJvmOverloadKey }
    val boundedJvmKeys = filter { it.synthesis == null }.mapTo(mutableSetOf()) { it.boundedJvmOverloadKey }
    mapNotNull { method ->
        val signature = OperatorSignature(method.name, method.receiverParam?.type, method.params.map { it.type })
        val alias = method.synthesis
        val encodedKey = method.encodedJvmOverloadKey
        when {
            alias == null && encodedKey != null && encodedKey in realJvmKeys -> mapper.refuse(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                "function",
                ownerFullName dot method.name,
                "is a name that encodes to the same JVM name '${scalaJvmName(method.name)}' as another " +
                    "member with the same erased parameters; it is skipped and the other member is kept",
            )

            alias is Scala3OperatorAlias && method.boundedJvmOverloadKey in boundedJvmKeys -> mapper.refuse(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                "operator alias",
                ownerFullName dot method.name,
                "the Scala alias '${method.name}' for Kotlin operator '${alias.realMethodName}' erases to the " +
                    "same JVM signature as a plain-named member of the same owner; the alias is skipped, " +
                    "the plain-named Kotlin methods are unaffected",
            )

            seenSignatures.add(signature) || alias !is Scala3OperatorAlias -> method

            else -> mapper.refuse(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                "operator alias",
                ownerFullName dot method.name,
                "the Scala alias '${method.name}' for Kotlin operator '${alias.realMethodName}' collides " +
                    "with another already-mapped member of the same signature on the same owner; the " +
                    "alias is skipped, the original plain-named Kotlin method is unaffected",
            )
        }
    }
}

/**
 * Resolves a value-class overload pair that Scala cannot tell apart. Kotlin keeps `f(Long)` and
 * `f(Duration)` apart by mangling the value-class host (`f-<hash>`), but a table-stakes value class is erased
 * to its underlying type on the Scala side, so both overloads reach scalac with one signature and the facade
 * can forward only one of them.
 *
 * When a primary def whose real host is name-mangled ([Scala3DefDef.valueClassMangledHost]) has the same
 * [jvmOverloadKey] as an ordinary def of the same owner, the ordinary (typically `Long`) overload is kept and
 * the mangled primary is dropped together with everything synthesized from it (default-argument overloads and
 * operator aliases), refused once as [UnsupportedConstruct.MEMBER_NAME_COLLISION]. Deciding at the primary keeps
 * a defaulted function from producing one refusal per dropped parameter, and keeps the surviving forwarder
 * pointed at the plain host. Derivation never fails.
 *
 * A synthesized def stays attached to the primary it directly follows in the list, which is how
 * `toScala3` emits a function's family.
 */
context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
internal fun List<Scala3DefDef>.resolveValueClassOverloadCollisions(ownerFullName: NonEmptyString): List<Scala3DefDef> =
    keepingCurriedTwins { it.resolveValueClassOverloadCollisionsUntwinned(ownerFullName) }

context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
private fun List<Scala3DefDef>.resolveValueClassOverloadCollisionsUntwinned(
    ownerFullName: NonEmptyString
): List<Scala3DefDef> {
    val collidingKeys = filter { it.synthesis == null && !it.valueClassMangledHost }
        .mapTo(mutableSetOf()) { it.jvmOverloadKey } + sharedAnyValKeys()
    var family = TwinFamily.KEPT
    return mapNotNull { def ->
        if (def.synthesis == null) {
            family = def.classifyTwin(collidingKeys)
            if (family == TwinFamily.SKIPPED) mapper.refuseValueClassCollision(ownerFullName, def)
        }
        when {
            family == TwinFamily.SKIPPED -> null

            family == TwinFamily.RENAMED && def.synthesis == null -> def.withAnyValTwinName()

            family == TwinFamily.RENAMED && def.synthesis is Scala3OperatorAlias ->
                mapper.refuseRenamedOperatorAlias(ownerFullName, def)

            else -> def
        }
    }
}

/** What happens to a function, and the overloads synthesized from it, that may share its erased signature. */
private enum class TwinFamily { KEPT, RENAMED, SKIPPED }

private fun Scala3DefDef.classifyTwin(collidingKeys: Set<NonEmptyString>): TwinFamily = when {
    !isValueClassTwinOf(collidingKeys) -> TwinFamily.KEPT
    erasesAnyVal() && jvmOwnerIsStatic -> TwinFamily.RENAMED
    else -> TwinFamily.SKIPPED
}

/** The erased signatures that more than one function over a class derived as `AnyVal` has, whatever their order. */
private fun List<Scala3DefDef>.sharedAnyValKeys(): Set<NonEmptyString> = filter { it.synthesis == null }
    .filter { it.valueClassMangledHost && it.erasesAnyVal() }
    .groupingBy { it.jvmOverloadKey }
    .eachCount()
    .filterValues { it > 1 }
    .keys

private fun Scala3DefDef.isValueClassTwinOf(collidingKeys: Set<NonEmptyString>): Boolean =
    valueClassMangledHost && (!valueClassMemberBridge || erasesAnyVal()) && jvmOverloadKey in collidingKeys

/**
 * Names a top-level function over a Scala `AnyVal` class apart from the overload it shares its erased signature
 * with: scalac links a call by the erased signature alone, so each overload needs its own JVM name, and the
 * forwarder the facade gets carries it.
 */
private fun Scala3DefDef.withAnyValTwinName(): Scala3DefDef {
    val classNames = (listOfNotNull(receiverParam) + contextParams + params)
        .map { it.type }
        .filterIsInstance<Scala3TypeRef.TopLevel>()
        .filter { it.valueErasure != null }
        .map { it.simpleName }
    return copy(targetName = NES("$name$" + classNames.joinToString("$")))
}

context(location: KSourceLocation)
private fun KotlinToScala3Mapper.refuseRenamedOperatorAlias(
    ownerFullName: NonEmptyString,
    def: Scala3DefDef,
): Nothing? = refuse(
    UnsupportedConstruct.MEMBER_NAME_COLLISION,
    "operator alias",
    ownerFullName dot def.name,
    "the alias of an overload over a value class derived as a Scala AnyVal class that shares its erased " +
        "signature with another overload is skipped; call the overload by its name",
)

context(location: KSourceLocation)
private fun KotlinToScala3Mapper.refuseValueClassCollision(ownerFullName: NonEmptyString, def: Scala3DefDef) {
    refuse(
        UnsupportedConstruct.MEMBER_NAME_COLLISION,
        "function",
        ownerFullName dot def.name,
        "its overload taking a value class erased to the same Scala signature as another overload of the same " +
            "name (for example a kotlin.time.Duration overload beside a Long one) is skipped together with its " +
            "default-argument overloads, and the other overload is kept",
    )
}

/**
 * The mandatory erased-signature collision guard for synthesized default-argument overloads. Two Scala
 * overloads whose JVM-erased parameter lists are identical cannot both exist on one class; emitting both
 * produces ambiguous or outright invalid bytecode. A SYNTHESIZED default overload
 * (`synthesis is Scala3DefaultForward`) whose [halotukozak.kettle.mapper.jvmOverloadKey] is already occupied
 * ends one of six ways:
 *
 * - kept: its key is free;
 * - dropped silently: a DECLARED overload occupies the key and has the same Scala call shape
 *   ([sameScalaCallShape]), so omitting the parameter reaches that declared overload, as it does in Kotlin
 *   where a candidate that needs no default wins;
 * - dropped silently: another synthesized overload has the same Scala call shape and omits fewer defaulted
 *   parameters, which is the candidate Kotlin's overload resolution picks (two declared overloads with defaults,
 *   such as a constructor and its longer sibling, reach the same shorter call);
 * - kept under `@targetName`: the occupant differs in Scala parameter types, so scalac sees two overloads and a
 *   call picks one by argument types. The name is the host's real JVM name when `@JvmName` renamed it, else
 *   `<name>$omit$<mask>` over the omitted parameters, which is a method the derived class or facade adds itself;
 * - kept under `@targetName` with a trailing [OMISSION_MARKER]: an earlier synthesized overload has the same Scala
 *   call shape and omits the same number of parameters (two defaulted `Int` parameters, which only named arguments
 *   tell apart in Kotlin). Scala ranks the alternative that needs an empty repeated parameter below the one that
 *   does not, so a positional call keeps reaching the form Kotlin binds positionally and a call that names the
 *   later parameter reaches the marked one;
 * - kept behind the same marker without a new name when it is a constructor: the marker changes its JVM descriptor;
 * - refused with a located diagnostic -- skip with warning, never abort: the colliding overload already ends in a
 *   repeated parameter, which cannot take the marker, or is a constructor whose marked descriptor is taken too.
 *   `constructor(a, b = 0)` beside a primary `(a)` drops the omission, as Kotlin resolves `C(1)`.
 *
 * A declared overload always wins over a synthesized one with the same erasure, regardless of declaration
 * order; two declared overloads are both kept.
 *
 * The collision itself is decided on JVM ERASURE, not on `Scala3TypeRef` structural equality the way
 * [resolveOperatorAliasCollisions] does: two structurally distinct Scala3TypeRefs can erase
 * identically (a type-parameter reference and `Any`, `Box[String]` and `Box[Int]`), and only the
 * erased form determines whether the JVM accepts both methods.
 */
context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
internal fun List<Scala3DefDef>.resolveDefaultOverloadCollisions(ownerFullName: NonEmptyString): List<Scala3DefDef> =
    keepingCurriedTwins { it.resolveDefaultOverloadCollisionsUntwinned(ownerFullName) }

context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
private fun List<Scala3DefDef>.resolveDefaultOverloadCollisionsUntwinned(
    ownerFullName: NonEmptyString
): List<Scala3DefDef> {
    val resolved = resolveJvmNameOverloadCollisions(ownerFullName)
    val synthesized = resolved.filter { it.synthesis is Scala3DefaultForward }
    val candidates = resolved.filterNot { def -> synthesized.any { it.supersedes(def) } }

    val slots = DefaultOverloadSlots(candidates.filter { it.synthesis !is Scala3DefaultForward })
    val kotlinOrder = candidates.mapNotNull { def ->
        if (def.synthesis is Scala3DefaultForward) slots.place(def, ownerFullName) else def
    }
    return kotlinOrder.withoutScalaOrderCollisions(ownerFullName)
}

/** The overloads that already hold each JVM overload key while synthesized default overloads are placed one by one. */
private class DefaultOverloadSlots(declared: List<Scala3DefDef>) {
    private val held = declared
        .groupByTo(mutableMapOf<NonEmptyString, MutableList<Scala3DefDef>>()) { it.jvmOverloadKey }
    private val retargeted = mutableListOf<Scala3DefDef>()
    private val retargetedKeys = mutableSetOf<NonEmptyString>()

    /** The def to emit in place of the synthesized [def], or null when it is dropped or refused. */
    context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
    fun place(def: Scala3DefDef, ownerFullName: NonEmptyString): Scala3DefDef? {
        val key = def.jvmOverloadKey
        val occupants = held.getOrPut(key) { mutableListOf() }
        val sameShape = occupants.filter { it.sameScalaCallShape(def) }
        val placed = when {
            occupants.isEmpty() || def.params.any { it.isOmissionMarker } -> def
            sameShape.any { it.synthesis !is Scala3DefaultForward } -> null
            retargeted.any { it.isSameCallUnderAnotherName(def) } -> null
            else -> placeColliding(def, key, sameShape.isNotEmpty(), ownerFullName)
        }
        if (placed != null) {
            occupants += placed
            if (placed.jvmOverloadKey != key) held.getOrPut(placed.jvmOverloadKey) { mutableListOf() } += placed
        }
        return placed
    }

    /** Declares [def] behind the marker or a new JVM name, or refuses it when neither is free. */
    context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
    private fun placeColliding(
        def: Scala3DefDef,
        key: NonEmptyString,
        sameShape: Boolean,
        ownerFullName: NonEmptyString,
    ): Scala3DefDef? {
        val repeated = def.params.any { it.isVararg }
        val placed = when {
            def.name.isConstructor -> markedConstructor(def, sameShape)
            sameShape && repeated -> null
            else -> retarget(def, key, sameShape)?.also { retargeted += it }
        }
        if (placed == null) {
            if (def.name.isConstructor && !sameShape) {
                mapper.refuseConstructorCollision(ownerFullName, def, key)
            } else {
                mapper.refuseDefaultCollision(ownerFullName, def, key)
            }
        }
        return placed
    }

    /** A constructor cannot be renamed, so the marker alone tells it apart from the one that shares its call shape. */
    private fun markedConstructor(def: Scala3DefDef, sameShape: Boolean): Scala3DefDef? {
        val marked = def.copy(params = def.params + OMISSION_MARKER)
        return marked.takeIf { sameShape && def.params.none { it.isVararg } && held[it.jvmOverloadKey].isNullOrEmpty() }
    }

    private fun retarget(
        def: Scala3DefDef,
        key: NonEmptyString,
        marked: Boolean,
    ): Scala3DefDef? {
        val target = def.jvmMethodName.takeIf { def.hasRenamedHost } ?: def.omissionTargetName()
        val targetKey = NES(target.toString() + key.substring(def.name.length))
        val renamed = def.copy(targetName = target, params = if (marked) def.params + OMISSION_MARKER else def.params)
        return renamed.takeIf { retargetedKeys.add(targetKey) }
    }
}

/**
 * [Scala3DefDef.usingLast] defs declare their parameters in another order than the compiled method, so two that
 * differ there can still be one signature in Scala. A synthesized overload gives way to a declared one; two declared
 * ones are left to `withUniformContextLayout`.
 */
context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
private fun List<Scala3DefDef>.withoutScalaOrderCollisions(ownerFullName: NonEmptyString): List<Scala3DefDef> {
    val seen = filter { it.usingLast && it.synthesis == null }.mapTo(mutableSetOf()) { it.scalaOrderKey }
    return filter { def ->
        val free = !def.usingLast || def.synthesis == null || seen.add(def.scalaOrderKey)
        if (!free) mapper.refuseDefaultCollision(ownerFullName, def, def.scalaOrderKey)
        free
    }
}

/**
 * A trailing `Nothing*` parameter. Scala ranks an alternative that needs it (an empty repeated parameter) below
 * one that does not, so a positional call keeps reaching the form Kotlin binds positionally, while a call that
 * names the omitted-form's own parameter reaches this one.
 */
private val OMISSION_MARKER = Scala3Param(
    NES("omitted"),
    Scala3TypeRef.array(Scala3TypeRef.NOTHING),
    isVararg = true,
    isOmissionMarker = true,
)

private fun Scala3DefDef.droppedCount(): Int = (synthesis as Scala3DefaultForward).droppedParams.size

/** True when [other] is a default overload that Kotlin resolves to `this` instead: same call, fewer omitted parameters. */
private fun Scala3DefDef.supersedes(other: Scala3DefDef): Boolean = other.synthesis is Scala3DefaultForward &&
    jvmOverloadKey == other.jvmOverloadKey &&
    droppedCount() < other.droppedCount() &&
    sameScalaCallShape(other)

/**
 * The JVM name a default overload takes when it erases like another overload but differs in Scala parameter
 * types: the omitted parameters' bit mask keeps it apart from the Kotlin names and from every other omission.
 */
private fun Scala3DefDef.omissionTargetName(): NonEmptyString =
    NES("$name\$omit\$${(synthesis as Scala3DefaultForward).mask}")

private val Scala3DefDef.hasRenamedHost: Boolean
    get() = jvmMethodName != null && jvmMethodName != name

/**
 * True for the forwarder reaching the same host method with the same parameters under another Scala name, which
 * is the operator alias of a default overload that was just retargeted and would repeat its JVM name.
 */
private fun Scala3DefDef.isSameCallUnderAnotherName(other: Scala3DefDef): Boolean = name != other.name &&
    jvmMethodName == other.jvmMethodName &&
    receiverParam == other.receiverParam && contextParams == other.contextParams && params == other.params

/**
 * Resolves two declared overloads that Kotlin keeps apart only through `@JvmName` (a `@JvmName("x")` overload
 * beside a plain one): they reach scalac with one erased signature, and the facade holds one forwarder per
 * Scala name and erased signature, so a call to either would reach the same host method.
 *
 * A primary whose real JVM name was renamed by the author keeps its ordinary-named alias under that real name
 * ([synthesizeJvmNameAlias]). When its [jvmOverloadKey] and parameter layout ([ParameterLayout]) are already
 * held by an unrenamed overload or by an earlier renamed one, it is resolved one of two ways:
 *
 * - both overloads keep the Kotlin name and the renamed one gets `@targetName(<jvmName>)`, so scalac sees two
 *   overloads and a call links to the real JVM method. This includes overloads that differ only in the result type
 *   of a function-typed parameter (the stdlib's `sumOf((T) -> Int)` beside `sumOf((T) -> Long)`, kotlinx-coroutines'
 *   `debounce((T) -> Long)` beside `@JvmName("debounceDuration") debounce((T) -> Duration)`): a call with a typed
 *   lambda picks one, an untyped lambda is ambiguous in Scala. A facade or object forwarder takes the target name as
 *   its own JVM name, and a class member is called directly under it. Kotlin rejects `@JvmName` on an open,
 *   abstract or overriding member, so a renamed member is always final and never has to repeat an inherited
 *   `@targetName` (E164). Its alias named after the real JVM name is dropped, as it would repeat that forwarder,
 *   and so is its operator alias, as it would clash with the operator alias of the plain overload.
 * - an abstract def is dropped, refused once as [UnsupportedConstruct.MEMBER_NAME_COLLISION]; the alias stays and
 *   still reaches it.
 *
 * A pair with a different layout, such as okio's `String.encodeUtf8()` extension beside the
 * `@JvmName`-renamed `encodeUtf8(String)`, is two spellings of one call and stays untouched.
 */
context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
private fun List<Scala3DefDef>.resolveJvmNameOverloadCollisions(ownerFullName: NonEmptyString): List<Scala3DefDef> {
    val held = filter { it.synthesis == null && !it.isJvmNameRenamedPrimary }
        .groupByTo(mutableMapOf<Pair<NonEmptyString, ParameterLayout>, MutableList<Scala3DefDef>>()) {
            it.jvmOverloadKey to it.parameterLayout
        }
    val retargeted = mutableListOf<Scala3DefDef>()
    val resolved = mapNotNull { def ->
        if (!def.isJvmNameRenamedPrimary) return@mapNotNull def
        val peers = held.getOrPut(def.jvmOverloadKey to def.parameterLayout) { mutableListOf() }
        val collides = peers.isNotEmpty()
        peers += def
        when {
            !collides -> def

            !def.isAbstract -> {
                retargeted += def
                def.copy(targetName = def.jvmMethodName)
            }

            else -> {
                mapper.refuseJvmNameCollision(ownerFullName, def)
                null
            }
        }
    }
    return resolved.filterNot { candidate -> retargeted.any { candidate.isAliasOf(it) } }
}

/**
 * True for the same-signature alias synthesized from [primary]: the one named after its real JVM name, which would
 * repeat the retargeted forwarder, or its operator alias, which would clash with the operator alias of the plain
 * overload.
 */
private fun Scala3DefDef.isAliasOf(primary: Scala3DefDef): Boolean {
    val sameSignature =
        receiverParam == primary.receiverParam && contextParams == primary.contextParams && params == primary.params
    return sameSignature && when (val alias = synthesis) {
        null -> name == primary.jvmMethodName && jvmMethodName == name
        is Scala3OperatorAlias -> alias.realMethodName == primary.name
        else -> false
    }
}

private data class ParameterLayout(
    val hasReceiver: Boolean,
    val contextCount: Int,
    val paramCount: Int,
)

private val Scala3DefDef.parameterLayout: ParameterLayout
    get() = ParameterLayout(receiverParam != null, contextParams.size, params.size)

private val Scala3DefDef.isJvmNameRenamedPrimary: Boolean
    get() = synthesis == null && !valueClassMangledHost && !valueClassMemberBridge &&
        jvmMethodName != null && jvmMethodName != name

context(location: KSourceLocation)
private fun KotlinToScala3Mapper.refuseJvmNameCollision(ownerFullName: NonEmptyString, def: Scala3DefDef) {
    refuse(
        UnsupportedConstruct.MEMBER_NAME_COLLISION,
        "function",
        ownerFullName dot def.name,
        "it is renamed with @JvmName and erases to the same Scala signature as another overload of the same " +
            "name; the other overload is kept under '${def.name}' and this one stays reachable as " +
            "'${def.jvmMethodName}'",
    )
}

context(location: KSourceLocation)
private fun KotlinToScala3Mapper.refuseDefaultCollision(
    ownerFullName: NonEmptyString,
    def: Scala3DefDef,
    key: NonEmptyString,
) {
    refuse(
        UnsupportedConstruct.DEFAULT_ARGUMENT,
        "function",
        ownerFullName dot def.name,
        "omitting its defaulted parameter would produce the JVM signature $key, which another " +
            "overload of the same name already occupies; scalac cannot keep the two apart, because their " +
            "Scala parameter types are equal and a call with those arguments would be ambiguous, so that " +
            "specific overload is skipped and the parameter must be supplied explicitly",
    )
}

context(location: KSourceLocation)
private fun KotlinToScala3Mapper.refuseConstructorCollision(
    ownerFullName: NonEmptyString,
    def: Scala3DefDef,
    key: NonEmptyString,
) {
    refuse(
        UnsupportedConstruct.DEFAULT_ARGUMENT,
        "function",
        ownerFullName dot def.name,
        "omitting its defaulted parameter would produce the JVM signature $key, which another " +
            "constructor already occupies; a constructor cannot carry @targetName, so that specific " +
            "constructor is skipped and the parameter must be supplied explicitly",
    )
}

/**
 * True when a Scala caller cannot tell `this` and [other] apart: the same number of type parameters, the same
 * suspend-ness, and equal context, receiver and value parameter types once each side's type parameters are
 * renamed by position.
 */
private fun Scala3DefDef.sameScalaCallShape(other: Scala3DefDef): Boolean = typeParams.size == other.typeParams.size &&
    (suspendClause != null) == (other.suspendClause != null) &&
    parameterTypesByPosition() == other.parameterTypesByPosition()

private fun Scala3DefDef.parameterTypesByPosition(): List<Scala3TypeRef?> {
    val names = typeParams.withIndex().associate { (index, param) -> param.name to NES("T$index") }
    return (listOf(receiverParam) + contextParams + params).map { it?.type?.renamed(names) }
}

private fun Scala3TypeRef.renamed(names: Map<NonEmptyString, NonEmptyString>): Scala3TypeRef {
    val args = typeArguments.map { it.renamed(names) }
    return when (this) {
        is Scala3TypeRef.TypeParam -> copy(simpleName = names[simpleName] ?: simpleName, typeArguments = args)

        is Scala3TypeRef.TopLevel -> copy(typeArguments = args)

        is Scala3TypeRef.Nested -> copy(owner = owner.renamed(names), typeArguments = args)

        is Scala3TypeRef.Alias -> copy(aliasExpansion = aliasExpansion.renamed(names), typeArguments = args)

        is Scala3TypeRef.EmptyPackageTopLevel -> copy(typeArguments = args)

        is Scala3TypeRef.EmptyPackageAlias -> copy(aliasExpansion = aliasExpansion.renamed(names), typeArguments = args)

        is Scala3TypeRef.BoundedWildcard -> copy(
            upperBound = upperBound.renamed(names),
            lowerBound = lowerBound.renamed(names),
        )

        is Scala3TypeRef.ModuleSingleton -> this
    }
}

/**
 * The dropped-index SETS for every default-argument overload beyond the full-arity def itself, shared
 * by the function/method and primary-constructor enumeration sites. [nonTrailingDefaulted] is every
 * defaulted parameter's index outside the trailing run, in ascending order; [suffixes] is the empty
 * set plus every trailing-suffix drop already built by the trailing-run loop.
 *
 * Returns every `S union T` (S a non-empty subset of [nonTrailingDefaulted], T drawn from [suffixes]),
 * fewest dropped parameters first. Collision resolution is first-seen-wins, so among sets of one size the
 * order decides which overload survives: the one that keeps the earlier parameter comes first, which is the
 * binding Kotlin gives a positional call (`f(9) { }` sets the first defaulted parameter). Over
 * [KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES] candidates, returns the size-1 subsets alone,
 * silently -- no further overload, no new diagnostic, for a pathological signature.
 */
internal fun defaultOverloadDroppedIndexSets(
    nonTrailingDefaulted: List<Int>,
    suffixes: List<Set<Int>>,
): List<Set<Int>> {
    val d = nonTrailingDefaulted.size
    val singles = nonTrailingDefaulted.asReversed().map { setOf(it) }
    return when {
        d == 0 -> []

        ((1L shl d) - 1) * suffixes.size > KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES -> singles

        else ->
            (1 until (1 shl d))
                .flatMap { bits ->
                    val subset = (0 until d)
                        .filter { bits and (1 shl it) != 0 }
                        .map { nonTrailingDefaulted[it] }
                        .toSet()
                    suffixes.map { suffix -> subset + suffix }
                }.sortedWith(KEEPING_EARLIER_PARAMETERS_FIRST)
    }
}

/** Fewer dropped parameters first; among equals, the set whose earliest differing drop is the later one. */
private val KEEPING_EARLIER_PARAMETERS_FIRST: Comparator<Set<Int>> = Comparator { left, right ->
    if (left.size != right.size) return@Comparator left.size - right.size
    left
        .sorted()
        .zip(right.sorted())
        .firstOrNull { (a, b) -> a != b }
        ?.let { (a, b) -> b - a } ?: 0
}

/**
 * Runs [resolve] without the curried `inline` twins, which leave no JVM method and so occupy no erasure key, then
 * puts back each twin whose flat sibling survived.
 */
private fun List<Scala3DefDef>.keepingCurriedTwins(
    resolve: (List<Scala3DefDef>) -> List<Scala3DefDef>,
): List<Scala3DefDef> {
    val (twins, rest) = partition { it.synthesis is Scala3CurriedInline }
    if (twins.isEmpty()) return resolve(this)
    val resolved = resolve(rest)
    return resolved + twins.filter { twin ->
        val trailing = (twin.synthesis as Scala3CurriedInline).trailing
        resolved.any {
            (it.synthesis == null || it.synthesis is Scala3DefaultForward) && it.name == twin.name &&
                it.receiverParam == twin.receiverParam && it.params == twin.params + trailing
        }
    }
}
