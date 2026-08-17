package dev.kettle.mapper

import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3TypeRef

/**
 * Synthesizes the Scala 3 enum shape from a Kotlin enum class's entries — mirrors [CaseClassSynthesis]'s
 * shape, stateless and independently testable.
 *
 * Restates 04-02 Decision A: every Kotlin enum entry becomes a companion `val` (the Scala 3 "simple case"
 * shape), never a nested case class. Kotlin compiles an enum into exactly one JVM class with static
 * fields, so a nested-case-class TASTY declaration would make `case Color.Red =>` compile to an
 * `isInstanceOf` test that is always false at runtime against Kotlin's real bytecode.
 */
internal object EnumSynthesis {
    /** One `@scala.annotation.internal.Child` per case, in ordinal order, pointing at the companion's val. */
    fun childAnnotations(
        companionType: Scala3TypeRef,
        entryNames: List<String>,
    ): List<Scala3Annotation> =
        entryNames.map { name ->
            Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, termArgumentOwner = companionType, termArgumentName = name)
        }

    /**
     * The companion's `values` / `valueOf` / `fromOrdinal` / `ordinal` scaffolding.
     *
     * `ordinal` is `Mirror.Sum`'s own member (04-RESEARCH.md measured it on `Color$`), which is why it
     * lives on the companion and not only on the instances.
     */
    fun companionMembers(enumType: Scala3TypeRef): List<Scala3DefDef> =
        listOf(
            Scala3DefDef("values", Scala3TypeRef.array(enumType), hasParamClause = false),
            Scala3DefDef("valueOf", enumType, params = listOf(Scala3Param($$"$name", Scala3TypeRef.STRING))),
            Scala3DefDef("fromOrdinal", enumType, params = listOf(Scala3Param("ordinal", Scala3TypeRef.INT))),
            Scala3DefDef("ordinal", Scala3TypeRef.INT, params = listOf(Scala3Param($$"x$0", enumType))),
        )

    /** One [Scala3EnumCase] per entry, ordinals 0..n-1 in declaration order. */
    fun enumCases(
        enumType: Scala3TypeRef,
        entryNames: List<String>,
    ): List<Scala3EnumCase> = entryNames.mapIndexed { index, name -> Scala3EnumCase(name, index, enumType) }
}
