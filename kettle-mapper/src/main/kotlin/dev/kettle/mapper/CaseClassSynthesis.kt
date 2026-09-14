package dev.kettle.mapper

import dev.kettle.model.scala3.Scala3CopyOverload
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef

/**
 * Synthesizes the Scala 3 case-class member set from scratch, given only the primary-constructor
 * parameters — never by relabelling Kotlin's `componentN`/`copy`/`equals`/`hashCode`/`toString`.
 *
 * 04-RESEARCH.md's central finding is that Kotlin's data-class protocol and Scala's case-class protocol
 * are DIFFERENT PROTOCOLS, not different spellings: Kotlin's shape is missing `Product`, `Mirror`,
 * `canEqual` and the identity-`unapply` convention entirely. `KotlinToScala3Mapper` discards Kotlin's
 * versions at extraction time (04-03); this object invents the Scala ones.
 *
 * Stateless and independently testable — the mapper's own traversal never needs to be running for these
 * rules to be exercised.
 */
internal object CaseClassSynthesis {
    /**
     * The ten-plus-N Scala 3 case-class members, derived from primary-constructor parameters ONLY, in the
     * exact order 04-01 measured and 04-04 pickles: `copy`, `equals`, `hashCode`, `toString`, `canEqual`,
     * `productArity`, `productPrefix`, `productElement`, `productElementName`, then `_1` .. `_N`.
     *
     * [synthesizePartialCopy] (DEFARG-01, Phase 14): when true, the full-arity `copy` is followed by the
     * reduced-arity partial-`copy` overload set ([copyOverloads]). The caller passes `false` for a NESTED
     * data class (`Either.Left`): real scalac's own patternMatcher phase crashes with `MissingType` on a
     * nested case class carrying more than one `copy` DEFDEF (the reduced overload's owner-qualified
     * self-type reference is mis-resolved as a package member once dotc's case-class completer re-derives
     * `copy`). Fixing that would need `Scala3TreePickler` work outside Phase 14's boundary, so nested
     * data-class partial `copy` stays deferred; `p.copy(x = 10)` on a TOP-LEVEL data class is unaffected.
     */
    fun classMembers(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
        synthesizePartialCopy: Boolean = true,
    ): List<Scala3DefDef> {
        val positional =
            ctorParams.mapIndexed { index, param ->
                Scala3DefDef(
                    name = "_${index + 1}",
                    returnType = param.type,
                    hasParamClause = false,
                )
            }
        val fullArityCopy = Scala3DefDef("copy", selfType, params = ctorParams)
        val protocol =
            listOf(
                Scala3DefDef("equals", Scala3TypeRef.BOOLEAN, params = listOf(Scala3Param("that", Scala3TypeRef.ANY))),
                Scala3DefDef("hashCode", Scala3TypeRef.INT, hasParamClause = false),
                Scala3DefDef("toString", Scala3TypeRef.STRING, hasParamClause = false),
                Scala3DefDef(
                    "canEqual",
                    Scala3TypeRef.BOOLEAN,
                    params = listOf(Scala3Param("that", Scala3TypeRef.ANY)),
                ),
                Scala3DefDef("productArity", Scala3TypeRef.INT, hasParamClause = false),
                Scala3DefDef("productPrefix", Scala3TypeRef.STRING, hasParamClause = false),
                Scala3DefDef(
                    "productElement",
                    Scala3TypeRef.ANY,
                    params = listOf(Scala3Param("n", Scala3TypeRef.INT)),
                ),
                Scala3DefDef(
                    "productElementName",
                    Scala3TypeRef.STRING,
                    params = listOf(Scala3Param("n", Scala3TypeRef.INT)),
                ),
            )
        val partialCopies = if (synthesizePartialCopy) copyOverloads(selfType, ctorParams) else emptyList()
        return listOf(fullArityCopy) + partialCopies + protocol + positional
    }

    /**
     * DEFARG-01: the partial-`copy` overload set. Candidates, in this exact priority order:
     *  1. every TRAILING-suffix drop -- supply the first `(n - k)` parameters, `k = 1..n`. (`k = n` yields
     *     the zero-argument `p.copy()`, which real Scala supports.)
     *  2. every SINGLE-parameter drop at a non-final position -- supply all but index `i`, `i = 0..n-2`.
     *     (`i = n-1` is already candidate 1's `k = 1` case.)
     *
     * Anything beyond these -- an arbitrary SUBSET omission -- needs real Scala default-getters
     * (`HASDEFAULT` + `DEFAULTGETTER`, new `Scala3TreePickler` work) and stays deferred v2+, per
     * `.planning/REQUIREMENTS.md`'s own "Deferred (v2+)" note for this section.
     *
     * Collision rule (deliberate, and deliberately SILENT): a candidate whose [JvmErasure.overloadKey]
     * duplicates an earlier candidate's -- including the full-arity `copy`'s -- is DROPPED with no
     * diagnostic. `copy` is entirely Kettle-synthesized; there is no user-written Kotlin declaration to
     * refuse, so a `kettleWarnings` entry here would be noise about a construct the user never wrote, and
     * would fire on the extremely common `data class Point(val x: Int, val y: Int)` (where drop-x and
     * drop-y both erase to `(I)LPoint;`). Contrast DEFARG-02's collision guard, which DOES diagnose,
     * because there the user really did write `fun f(a, b = 1, c, d = 2)`.
     * Consequence, documented honestly: for a data class whose fields share a JVM type, only the
     * trailing-suffix drops survive -- `p.copy(x = 10)` works on `Point(x, y)`, `p.copy(y = 20)` does not.
     */
    fun copyOverloads(selfType: Scala3TypeRef, ctorParams: List<Scala3Param>): List<Scala3DefDef> {
        val n = ctorParams.size
        val trailingDrops = (1..n).map { k -> (0 until n - k).toList() }
        val singleNonFinalDrops = (0 until n - 1).map { i -> (0 until n).filter { it != i } }
        val candidateIndexSets = trailingDrops + singleNonFinalDrops

        val fullArityCopy = Scala3DefDef("copy", selfType, params = ctorParams)
        val seen = mutableSetOf(JvmErasure.overloadKey(fullArityCopy))
        return candidateIndexSets.mapNotNull { suppliedIndices ->
            val candidate =
                Scala3DefDef(
                    name = "copy",
                    returnType = selfType,
                    params = suppliedIndices.map { ctorParams[it] },
                    copyOverload = Scala3CopyOverload(suppliedIndices),
                )
            candidate.takeIf { seen.add(JvmErasure.overloadKey(it)) }
        }
    }

    /**
     * `apply` and `unapply` for the companion.
     *
     * `unapply` is the IDENTITY shape — `def unapply(x$1: Point): Point`, NEVER `Option[Point]`.
     * 04-RESEARCH.md "State of the Art": Scala 3 relies on the irrefutable product-match protocol; only
     * Scala 2's own stdlib case classes use the `Option`-wrapping form, and Kettle never emits those.
     *
     * [typeParams] (08-06): for a GENERIC case class, `apply`/`unapply` are companion (object) members and
     * so must declare their OWN type parameter(s) mirroring the class's — real Scala 3's own synthesized
     * companion for a generic case class does exactly this (`def apply[T](value: T): Some[T]`). Empty for
     * a non-generic case class, the exact prior shape.
     */
    fun companionMembers(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
        typeParams: List<Scala3TypeParam> = emptyList(),
    ): List<Scala3DefDef> = listOf(
        Scala3DefDef("apply", selfType, typeParams = typeParams, params = ctorParams),
        Scala3DefDef("unapply", selfType, typeParams = typeParams, params = listOf(Scala3Param($$"x$1", selfType))),
    )

    /**
     * The `scala.deriving.Mirror.Product` surface: the companion's extra parent, its `MirroredMonoType`
     * type alias, and `fromProduct`. 04-RESEARCH.md measured, byte-exactly, that a real case class's
     * companion extends `AnyRef` AND `scala.deriving.Mirror.Product`, and declares a `SYNTHETIC`
     * `MirroredMonoType` alias to the class plus `fromProduct` — the surface that makes
     * `derives`/`summon[Mirror.Of[...]]` work on the Scala side. Mirrors [EnumSynthesis]'s `Mirror.Sum`
     * half.
     *
     * `writeReplace` (measured `PRIVATE SYNTHETIC` on the real companion) is deliberately NOT emitted here:
     * 03-01 already measured `writeReplace` and `@SourceFile` as unnecessary for a consumer to typecheck
     * against, and `Scala3TreePickler`'s KDoc records that omission. Do not "complete" this inventory by
     * adding it back without new measured evidence that a consumer actually needs it.
     */
    fun mirrorParent(): Scala3TypeRef = Scala3TypeRef.MIRROR_PRODUCT

    fun mirrorTypeAlias(selfType: Scala3TypeRef): Scala3TypeAlias = Scala3TypeAlias("MirroredMonoType", selfType)

    fun mirrorMembers(selfType: Scala3TypeRef): List<Scala3DefDef> = listOf(
        Scala3DefDef("fromProduct", selfType, params = listOf(Scala3Param($$"x$0", Scala3TypeRef.PRODUCT))),
    )
}
