package dev.kettle.mapper

import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.scalaJvmName
import dev.kettle.util.NonEmptyString
import dev.kettle.util.dot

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
    context(KSourceLocation.UNKNOWN) {
        val seenSignatures = mutableSetOf<Triple<NonEmptyString, Scala3TypeRef?, List<Scala3TypeRef>>>()
        val realJvmKeys = filter { it.synthesis == null }.mapTo(mutableSetOf()) { it.realJvmOverloadKey }
        mapNotNull { method ->
            val signature = Triple(method.name, method.receiverParam?.type, method.params.map { it.type })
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
 * The mandatory erased-signature collision guard for synthesized default-argument overloads. Two Scala
 * overloads whose JVM-erased
 * parameter lists are identical cannot both exist on one class; emitting both produces ambiguous or
 * outright invalid bytecode. Removes any SYNTHESIZED default overload (`synthesis is Scala3DefaultForward`)
 * whose [dev.kettle.mapper.jvmOverloadKey] duplicates an earlier entry's, and refuses it with a located
 * diagnostic -- skip with warning, never abort. A declared overload always wins over a synthesized
 * one with the same erasure, regardless of declaration order; two declared overloads are both kept,
 * as before.
 *
 * Deliberately compares JVM ERASURE, not `Scala3TypeRef` structural equality the way
 * [resolveOperatorAliasCollisions] does: two structurally distinct Scala3TypeRefs can erase
 * identically (a type-parameter reference and `Any`, `Box[String]` and `Box[Int]`), and only the
 * erased form determines whether the JVM accepts both methods.
 */
context(mapper: KotlinToScala3Mapper, location: KSourceLocation)
internal fun List<Scala3DefDef>.resolveDefaultOverloadCollisions(ownerFullName: NonEmptyString): List<Scala3DefDef> {
    val declaredKeys = filter { it.synthesis !is Scala3DefaultForward }.mapTo(mutableSetOf()) { it.jvmOverloadKey }

    val seen = mutableSetOf<NonEmptyString>()
    val kept = mutableListOf<Scala3DefDef>()
    for (def in this) {
        val key = def.jvmOverloadKey
        when {
            def.synthesis is Scala3DefaultForward && (key in seen || key in declaredKeys) -> {
                mapper.refuse(
                    UnsupportedConstruct.DEFAULT_ARGUMENT,
                    "function",
                    ownerFullName dot def.name,
                    "omitting its defaulted parameter would produce the JVM signature $key, which another " +
                        "overload of the same name already occupies; that specific overload is skipped and " +
                        "the parameter must be supplied explicitly",
                )
            }

            else -> {
                seen += key
                kept += def
            }
        }
    }
    return kept
}

/**
 * The dropped-index SETS for every default-argument overload beyond the full-arity def itself, shared
 * by the function/method and primary-constructor enumeration sites. [nonTrailingDefaulted] is every
 * defaulted parameter's index outside the trailing run, in ascending order; [suffixes] is the empty
 * set plus every trailing-suffix drop already built by the (unchanged) trailing-run loop.
 *
 * Returns the size-1 subsets of [nonTrailingDefaulted] first (ascending index, T empty) -- these ARE
 * today's single-drop siblings -- followed by every other `S union T` (S a non-empty subset of
 * [nonTrailingDefaulted], T drawn from [suffixes]), sorted by dropped-count ascending then mask
 * ascending, so first-seen-wins collision resolution never displaces an already-shipped sibling for a
 * new one. Over [KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES] candidates, returns exactly the size-1 subsets alone
 * (today's set), silently -- no new overload, no new diagnostic, for a pathological signature.
 */
internal fun defaultOverloadDroppedIndexSets(
    nonTrailingDefaulted: List<Int>,
    suffixes: List<Set<Int>>,
): List<Set<Int>> {
    val d = nonTrailingDefaulted.size
    return when {
        d == 0 -> {
            []
        }

        ((1L shl d) - 1) * suffixes.size > KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES -> {
            nonTrailingDefaulted.map { [it] }
        }

        else -> {
            val followers = (1 until (1 shl d))
                .flatMap { bits ->
                    val subset = (0 until d)
                        .filter { bits and (1 shl it) != 0 }
                        .map { nonTrailingDefaulted[it] }
                        .toSet()
                    suffixes
                        .filterNot { suffix -> subset.size == 1 && suffix.isEmpty() }
                        .map { suffix -> subset + suffix }
                }.sortedWith(compareBy({ it.size }, { dropped -> dropped.sumOf { 1 shl it } }))

            nonTrailingDefaulted.map { setOf(it) } + followers
        }
    }
}

internal fun KFunctionDecl.valueClassMemberBridgeGap(prefix: String): String? = when {
    extensionReceiver != null ->
        "$prefix with an extension receiver; the real form's receiver ordering is not bridged"

    contextParameters.isNotEmpty() ->
        "$prefix with a context parameter; the real form's context-argument ordering is not bridged"

    isSuspend ->
        "$prefix that is a suspend function; its Continuation-carrying real form is not bridged"

    valueParameters.any { it.hasDefault } ->
        $$"$$prefix with a default-valued parameter; kotlinc's <name>-<suffix>$default overload is not bridged"

    valueParameters.any { it.isVararg } ->
        "$prefix with a vararg parameter; the repeated-parameter bridge shape is not bridged"

    returnType.isDirectResult() || valueParameters.any { it.type.isDirectResult() } ->
        "$prefix taking or returning kotlin.Result directly; combining it with the Result box bridge is not bridged"

    else ->
        null
}
