package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.Scala3CopyOverload
import halotukozak.kettle.model.scala3.Scala3CtorDefaultApply
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3DefaultGetter
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.NES

/**
 * Synthesizes the Scala 3 case-class member set from scratch, given only the primary-constructor
 * parameters — never by relabelling Kotlin's `componentN`/`copy`/`equals`/`hashCode`/`toString`.
 *
 * Kotlin's data-class protocol and Scala's case-class protocol are different protocols, not different
 * spellings: Kotlin's shape is missing `Product`, `Mirror`, `canEqual` and the identity-`unapply`
 * convention entirely. `KotlinToScala3Mapper` discards Kotlin's versions at extraction time; this object
 * invents the Scala ones.
 *
 * Stateless and independently testable — the mapper's own traversal never needs to be running for these
 * rules to be exercised.
 */
internal object CaseClassSynthesis {
    /**
     * The ten-plus-N Scala 3 case-class members, in the exact declaration order a real case class picks:
     * `copy`, `equals`, `hashCode`, `toString`, `canEqual`, `productArity`, `productPrefix`,
     * `productElement`, `productElementName`, then `_1` .. `_N`.
     *
     * [synthesizePartialCopy]: when true, the full-arity `copy` is followed by the reduced-arity
     * partial-`copy` overload set ([copyOverloads]). The caller passes `false` for a NESTED data class
     * (`Either.Left`): real scalac's own patternMatcher phase crashes with `MissingType` on a nested case
     * class carrying more than one `copy` DEFDEF (the reduced overload's owner-qualified self-type
     * reference is mis-resolved as a package member once dotc's case-class completer re-derives `copy`).
     * So nested data-class partial `copy` stays unsupported; `p.copy(x = 10)` on a TOP-LEVEL data class is
     * unaffected.
     */
    fun classMembers(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
        synthesizePartialCopy: Boolean = true,
        classTypeParams: List<Scala3TypeParam> = [],
    ): List<Scala3DefDef> {
        val positional = ctorParams.mapIndexed { index, param ->
            Scala3DefDef(name = NES("_${index + 1}"), returnType = param.type, hasParamClause = false)
        }
        val copyParams = ctorParams.map { it.copy(hasDefault = true) }
        val fullArityCopy = Scala3DefDef(ScalaRuntimeMemberNames.COPY, selfType, params = copyParams)
        val copyDefaultGetters = copyParams.mapIndexed { index, param ->
            Scala3DefDef(
                name = ScalaRuntimeMemberNames.defaultGetterName(ScalaRuntimeMemberNames.COPY, index),
                returnType = param.type,
                hasParamClause = false,
                synthesis = Scala3DefaultGetter(ScalaRuntimeMemberNames.COPY, index),
            )
        }
        val protocol = [
            Scala3DefDef(
                NES("equals"),
                Scala3TypeRef.BOOLEAN,
                params = [Scala3Param(NES("that"), Scala3TypeRef.ANY)],
            ),
            Scala3DefDef(NES("hashCode"), Scala3TypeRef.INT, hasParamClause = false),
            Scala3DefDef(ScalaRuntimeMemberNames.TO_STRING, Scala3TypeRef.STRING, hasParamClause = false),
            Scala3DefDef(
                NES("canEqual"),
                Scala3TypeRef.BOOLEAN,
                params = [Scala3Param(NES("that"), Scala3TypeRef.ANY)],
            ),
            Scala3DefDef(NES("productArity"), Scala3TypeRef.INT, hasParamClause = false),
            Scala3DefDef(NES("productPrefix"), Scala3TypeRef.STRING, hasParamClause = false),
            Scala3DefDef(
                ScalaRuntimeMemberNames.PRODUCT_ELEMENT,
                Scala3TypeRef.ANY,
                params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
            ),
            Scala3DefDef(
                NES("productElementName"),
                Scala3TypeRef.STRING,
                params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
            ),
        ]
        val partialCopies = if (synthesizePartialCopy) copyOverloads(selfType, ctorParams, classTypeParams) else []
        return [fullArityCopy] + copyDefaultGetters + partialCopies + protocol + positional
    }

    /**
     * The partial-`copy` overload set. Candidates, in this exact priority order:
     *  1. every TRAILING-suffix drop -- supply the first `(n - k)` parameters, `k = 1..n`. (`k = n` yields
     *     the zero-argument `p.copy()`, which real Scala supports.)
     *  2. every SINGLE-parameter drop at a non-final position -- supply all but index `i`, `i = 0..n-2`.
     *     (`i = n-1` is already candidate 1's `k = 1` case.)
     *
     * Any other omission or named argument is served by the `copy$default$N` getters of the full-arity `copy`.
     *
     * Collision rule (deliberate, and deliberately silent): a candidate whose [halotukozak.kettle.mapper.jvmOverloadKey]
     * duplicates an earlier candidate's -- including the full-arity `copy`'s -- is dropped with no
     * diagnostic. `copy` is entirely Kettle-synthesized, so there is no user-written declaration to refuse;
     * warning here would be noise on the extremely common `data class Point(val x: Int, val y: Int)`
     * (where drop-x and drop-y both erase to `(I)LPoint;`). This differs from the collision guard on
     * user-written default arguments, which does diagnose, because there the user really did write the
     * ambiguous overload.
     * For a data class whose fields share a JVM type only the trailing-suffix drops survive as overloads;
     * `p.copy(y = 20)` on `Point(x, y)` resolves to the full-arity `copy` and its default getter for `x`.
     */
    private fun copyOverloads(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
        classTypeParams: List<Scala3TypeParam>,
    ): List<Scala3DefDef> {
        val n = ctorParams.size
        val trailingDrops = (1..n).map { k -> (0 until n - k).toList() }
        val singleNonFinalDrops = (0 until n - 1).map { i -> (0 until n).filter { it != i } }
        val candidateIndexSets = trailingDrops + singleNonFinalDrops

        val fullArityCopy = Scala3DefDef(ScalaRuntimeMemberNames.COPY, selfType, params = ctorParams)

        // A class type parameter erases to its bound, so `copy(event: E)` and `copy(argument: Any?)` stay apart.
        fun Scala3DefDef.erasedKey() = copy(typeParams = classTypeParams).boundedJvmOverloadKey

        val seen = mutableSetOf(fullArityCopy.erasedKey())
        return candidateIndexSets.mapNotNull { suppliedIndices ->
            val candidate = Scala3DefDef(
                name = ScalaRuntimeMemberNames.COPY,
                returnType = selfType,
                params = suppliedIndices.map { ctorParams[it] },
                synthesis = Scala3CopyOverload(suppliedIndices),
            )
            candidate.takeIf { seen.add(it.erasedKey()) }
        }
    }

    /**
     * `apply` and `unapply` for the companion.
     *
     * `unapply` is the IDENTITY shape — `def unapply(x$1: Point): Point`, NEVER `Option[Point]`. Scala 3
     * relies on the irrefutable product-match protocol; only Scala 2's own stdlib case classes use the
     * `Option`-wrapping form, and Kettle never emits those.
     *
     * [typeParams]: for a GENERIC case class, `apply`/`unapply` are companion (object) members and so must
     * declare their own type parameter(s) mirroring the class's — real Scala 3's synthesized companion for
     * a generic case class does exactly this (`def apply[T](value: T): Some[T]`). Empty for a non-generic
     * case class.
     */
    fun companionMembers(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
        typeParams: List<Scala3TypeParam> = [],
    ): List<Scala3DefDef> = [
        Scala3DefDef(ScalaRuntimeMemberNames.APPLY, selfType, typeParams = typeParams, params = ctorParams),
        Scala3DefDef(
            NES("unapply"),
            selfType,
            typeParams = typeParams,
            params = [Scala3Param(NES($$"x$1"), selfType)],
        ),
    ]

    /**
     * The reduced-arity companion `apply` overloads of a data class with defaulted primary-constructor
     * parameters: one per reduced `<init>` overload in [ctorOverloads] that omits parameters of the PRIMARY
     * constructor ([ctorParams]). A reduced overload of a secondary constructor never gets one, because a case
     * class companion's `apply` only ever mirrors the primary constructor.
     */
    fun reducedApplies(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
        typeParams: List<Scala3TypeParam>,
        ctorOverloads: List<Scala3DefDef>,
    ): List<Scala3DefDef> = ctorOverloads.mapNotNull { ctor ->
        val forward = (ctor.synthesis as? Scala3DefaultForward)?.takeIf { ctor.name.isConstructor }
        forward?.takeIf { ctor.reducesPrimary(ctorParams, it) }?.let {
            Scala3DefDef(
                ScalaRuntimeMemberNames.APPLY,
                selfType,
                typeParams = typeParams,
                params = ctor.params,
                synthesis = Scala3CtorDefaultApply(it),
            )
        }
    }

    // True when re-inserting the dropped parameters at the mask positions rebuilds exactly [ctorParams].
    private fun Scala3DefDef.reducesPrimary(ctorParams: List<Scala3Param>, forward: Scala3DefaultForward): Boolean {
        val droppedCount = forward.droppedParams.size
        if (params.size + droppedCount != ctorParams.size || Integer.bitCount(forward.mask) != droppedCount) {
            return false
        }
        val kept = params.iterator()
        val dropped = forward.droppedParams.iterator()
        val rebuilt = ctorParams.indices.map { index ->
            if (forward.mask and (1 shl index) != 0) dropped.next() else kept.next()
        }
        return rebuilt == ctorParams
    }

    /**
     * The `scala.deriving.Mirror.Product` surface: the companion's extra parent, its `MirroredMonoType`
     * type alias, and `fromProduct`. A real case class's companion extends `AnyRef` AND
     * `scala.deriving.Mirror.Product`, and declares a synthetic `MirroredMonoType` alias to the class plus
     * `fromProduct` — the surface that makes `derives`/`summon[Mirror.Of[...]]` work on the Scala side.
     * Mirrors [EnumSynthesis]'s `Mirror.Sum` half.
     *
     * `writeReplace` on the real companion is deliberately NOT emitted here: it's unnecessary for a
     * consumer to typecheck against (see `Scala3TreePickler`'s KDoc). Don't add it back without evidence
     * a consumer actually needs it.
     */
    fun mirrorParent(): Scala3TypeRef = Scala3TypeRef.MIRROR_PRODUCT

    fun mirrorTypeAlias(selfType: Scala3TypeRef): Scala3TypeAlias = Scala3TypeAlias(NES("MirroredMonoType"), selfType)

    fun mirrorMembers(selfType: Scala3TypeRef): List<Scala3DefDef> = [
        Scala3DefDef(
            ScalaRuntimeMemberNames.FROM_PRODUCT,
            selfType,
            params = [Scala3Param(NES($$"x$0"), Scala3TypeRef.PRODUCT)],
        ),
    ]
}
