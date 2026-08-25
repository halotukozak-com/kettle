package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3TypeRef

/**
 * Synthesizes the Scala 3 sealed-hierarchy shape from a Kotlin sealed class/interface — mirrors
 * [EnumSynthesis]/[CaseClassSynthesis]: stateless, independently testable, no mapper state.
 *
 * Kotlin sealed hierarchies map to a Scala 3 `sealed trait` / `sealed abstract class` plus independent
 * subtype declarations, NEVER to a Scala 3 `enum` (SEALED-01): Kotlin imposes none of the constraints a
 * Scala 3 `enum` requires — subtypes may be data classes, plain classes or objects, may live in other
 * files, and may carry arbitrary extra members.
 *
 * The child list is DIRECT children only at every level, straight from Kotlin's own frontend
 * (`IrClass.sealedSubclasses`), so this same function is applied uniformly to a root and to an
 * intermediate sealed node with no "is this the root?" branch anywhere (SEALED-03).
 */
internal object SealedHierarchySynthesis {
    /**
     * One `@scala.annotation.internal.Child` per direct subclass, in the order Kotlin reported them.
     *
     * Two argument shapes, both measured against real scalac by 05-01:
     *  - a class child  -> a TYPE argument (`CLASS_CHILD_ARGUMENT_TAGS`)
     *  - an object child -> a TOP-LEVEL TERM argument (`OBJECT_CHILD_ARGUMENT_TAGS`)
     *
     * Order is not load-bearing: 05-RESEARCH.md measured that dotc's own `@Child` order is not source
     * order either — only COMPLETENESS matters for exhaustiveness.
     */
    fun childAnnotations(subclasses: List<KSealedSubclass>): List<Scala3Annotation> =
        subclasses.map { sub ->
            if (sub.isObject) {
                Scala3Annotation(
                    Scala3TypeRef.CHILD_ANNOTATION,
                    termArgumentPackage = sub.type.packageName,
                    termArgumentName = sub.type.simpleName,
                )
            } else {
                Scala3Annotation(
                    Scala3TypeRef.CHILD_ANNOTATION,
                    typeArgument = Scala3TypeRef(sub.type.packageName, sub.type.simpleName),
                )
            }
        }

    /**
     * Why this hierarchy must NOT be emitted sealed, or null when it can be.
     *
     * Emitting `SEALED` plus a `@Child` pointing at a declaration Kettle never emits is strictly worse
     * than emitting an ordinary open type: scalac would consider a `match` over the visible children
     * exhaustive, compile it clean, and leave a real `MatchError` waiting at runtime. Kettle emits one
     * `.tasty` per TOP-LEVEL declaration (nested non-companion classes already get a diagnostic and are
     * dropped), so a non-top-level child means the hierarchy cannot be sealed faithfully.
     *
     * [childMappingFailureReason] extends that same safety rule to a TOP-LEVEL child that Kettle still
     * cannot emit for a reason unrelated to its position — e.g. an unrepresentable constructor-parameter
     * type on the child itself. That check needs the caller's own mapping context (the rest of the
     * module, and the same representability rules `mapClassDef`/`mapObjectDef` apply), which this
     * stateless object deliberately does not hold; the default (used by every call site that does not
     * care, including this file's own unit tests) treats every child as mappable.
     */
    fun unrepresentableReason(
        decl: KClassDecl,
        childMappingFailureReason: (KSealedSubclass) -> String? = { null },
    ): String? {
        if (decl.sealedSubclasses.isEmpty()) {
            return "it declares no subclasses in this module, so a Scala 3 sealed type would have no cases"
        }
        val nested = decl.sealedSubclasses.filterNot { it.isTopLevel }
        if (nested.isNotEmpty()) {
            return "its subclass(es) ${nested.joinToString { it.type.dottedName }} are declared inside " +
                "another class body, which Kettle does not emit; it is emitted as an ordinary open type " +
                "instead, so Scala 3 exhaustiveness checking will not apply to it"
        }
        for (sub in decl.sealedSubclasses) {
            val reason = childMappingFailureReason(sub)
            if (reason != null) {
                return "its subclass ${sub.type.dottedName} cannot itself be mapped to Scala 3 ($reason); a " +
                    "Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration " +
                    "Kettle does not emit, so it is emitted as an ordinary open type instead"
            }
        }
        return null
    }
}
