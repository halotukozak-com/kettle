package dev.kettle.mapper

import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.TermOwnerArg
import dev.kettle.util.Name

/**
 * Synthesizes the Scala 3 enum shape from a Kotlin enum class's entries — mirrors [CaseClassSynthesis]'s
 * shape, stateless and independently testable.
 *
 * Every Kotlin enum entry becomes a companion `val` (Scala 3's "simple case" shape), never a nested case
 * class: Kotlin compiles an enum into exactly one JVM class with static fields, so a nested-case-class
 * TASTY declaration would make `case Color.Red =>` compile to an `isInstanceOf` test that is always false
 * against Kotlin's real bytecode.
 */
internal object EnumSynthesis {
    /** One `@scala.annotation.internal.Child` per case, in ordinal order, pointing at the companion's val. */
    fun childAnnotations(companionType: Scala3TypeRef, entryNames: List<Name>): List<Scala3Annotation> =
        entryNames.map { name ->
            Scala3Annotation(argument = TermOwnerArg(companionType, Name(name.value)))
        }

    /**
     * The companion's `values` / `valueOf` / `fromOrdinal` / `ordinal` scaffolding.
     *
     * `ordinal` is `Mirror.Sum`'s own member, which is why it lives on the companion and not only on the
     * instances.
     */
    fun companionMembers(enumType: Scala3TypeRef): List<Scala3DefDef> = [
        Scala3DefDef(Name("values"), Scala3TypeRef.array(enumType), hasParamClause = false),
        Scala3DefDef(Name("valueOf"), enumType, params = [Scala3Param(Name($$"$name"), Scala3TypeRef.STRING)]),
        Scala3DefDef(Name("fromOrdinal"), enumType, params = [Scala3Param(Name("ordinal"), Scala3TypeRef.INT)]),
        Scala3DefDef(Name("ordinal"), Scala3TypeRef.INT, params = [Scala3Param(Name($$"x$0"), enumType)]),
    ]

    /** One [Scala3EnumCase] per entry, ordinals 0..n-1 in declaration order. */
    fun enumCases(enumType: Scala3TypeRef, entryNames: List<Name>): List<Scala3EnumCase> =
        entryNames.mapIndexed { index, name -> Scala3EnumCase(name, index, enumType) }
}
