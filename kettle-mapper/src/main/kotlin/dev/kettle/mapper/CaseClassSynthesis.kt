package dev.kettle.mapper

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
     */
    fun classMembers(
        selfType: Scala3TypeRef,
        ctorParams: List<Scala3Param>,
    ): List<Scala3DefDef> {
        val positional =
            ctorParams.mapIndexed { index, param ->
                Scala3DefDef(
                    name = "_${index + 1}",
                    returnType = param.type,
                    hasParamClause = false,
                )
            }
        return listOf(
            Scala3DefDef("copy", selfType, params = ctorParams),
            Scala3DefDef("equals", Scala3TypeRef.BOOLEAN, params = listOf(Scala3Param("that", Scala3TypeRef.ANY))),
            Scala3DefDef("hashCode", Scala3TypeRef.INT, hasParamClause = false),
            Scala3DefDef("toString", Scala3TypeRef.STRING, hasParamClause = false),
            Scala3DefDef("canEqual", Scala3TypeRef.BOOLEAN, params = listOf(Scala3Param("that", Scala3TypeRef.ANY))),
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
        ) + positional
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
    ): List<Scala3DefDef> =
        listOf(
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

    fun mirrorMembers(selfType: Scala3TypeRef): List<Scala3DefDef> =
        listOf(
            Scala3DefDef("fromProduct", selfType, params = listOf(Scala3Param($$"x$0", Scala3TypeRef.PRODUCT))),
        )
}
