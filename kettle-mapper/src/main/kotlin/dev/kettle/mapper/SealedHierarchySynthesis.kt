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
     *
     * 08-07: a NESTED class child's `typeArgument` is built owner-qualified via
     * [Scala3TypeMapping.ownerQualified] (`sub.type.simpleName` arrives dotted, e.g. `"Either.Left"`), so it
     * pickles through `Scala3TreePickler.typeRef`'s existing `ref.owner != null` branch as `TYPEREF Left ->
     * THIS -> TYPEREF Either$ -> TERMREFpkg arrow.core` — the SAME by-name shape `Mirror.Product` and the
     * enum case-val `@Child` already use. This is exactly why 08-03-SUMMARY.md's unmeasured
     * `NESTED_CHILD_ARGUMENT_TAGS` (a `SHAREDtype` back-reference dotc happened to emit in that one fixture)
     * is NOT a blocker here: Kettle never writes address back-references (`Scala3TreePickler`'s own
     * invariant 1), it writes the expanded by-name form, and that form is already proven accepted by real
     * scalac for object-member children — `ownerQualified` degrades to the ordinary top-level shape for a
     * non-dotted (top-level) child, so this is a pure generalisation, not a new code path for old children.
     *
     * DATAOBJ-01 (Phase 31): a nested sealed-child `object`/`data object` (`sub.type.simpleName` arrives
     * dotted, e.g. `"Body2.Mem"`, the same shape a nested CLASS child already carries) needs an
     * OWNER-QUALIFIED TERM argument (`termArgumentOwner`+`termArgumentName`) instead of the package-qualified
     * TOP-LEVEL term form — the singleton is now a member of its outer's companion object, not a top-level
     * term. Built via the SAME [Scala3TypeMapping.ownerQualified] dot-chain the non-object (TYPE) branch
     * already uses, so both branches agree on qualification; its `owner`/`simpleName` are split into
     * [Scala3Annotation.termArgumentOwner]/[Scala3Annotation.termArgumentName]. Pickles through
     * `Scala3TreePickler`'s existing `termArgumentOwner -> ownerReference` chain — already proven for
     * enum-case `@Child`s (04-06), so this is a pure generalisation of an already-pickled shape, not a new
     * pickler code path. A TOP-LEVEL object child (`sub.type.simpleName` has no dot) is byte-identical to
     * before this change — `ownerQualified` degrades to the plain top-level ref, so the `else` branch below
     * is untouched.
     */
    fun childAnnotations(subclasses: List<KSealedSubclass>): List<Scala3Annotation> =
        subclasses.map { sub ->
            if (sub.isObject) {
                if (sub.type.simpleName.contains('.')) {
                    val qualified = Scala3TypeMapping.ownerQualified(sub.type.packageName, sub.type.simpleName)
                    Scala3Annotation(
                        Scala3TypeRef.CHILD_ANNOTATION,
                        termArgumentOwner = qualified.owner,
                        termArgumentName = qualified.simpleName,
                    )
                } else {
                    Scala3Annotation(
                        Scala3TypeRef.CHILD_ANNOTATION,
                        termArgumentPackage = sub.type.packageName,
                        termArgumentName = sub.type.simpleName,
                    )
                }
            } else {
                Scala3Annotation(
                    Scala3TypeRef.CHILD_ANNOTATION,
                    typeArgument = Scala3TypeMapping.ownerQualified(sub.type.packageName, sub.type.simpleName),
                )
            }
        }

    /**
     * Why this hierarchy must NOT be emitted sealed, or null when it can be.
     *
     * Emitting `SEALED` plus a `@Child` pointing at a declaration Kettle never emits is strictly worse
     * than emitting an ordinary open type: scalac would consider a `match` over the visible children
     * exhaustive, compile it clean, and leave a real `MatchError` waiting at runtime.
     *
     * [childIsEmittable] (08-07) replaces the old blanket "a non-top-level child always refuses" rule: a
     * nested (non-`inner`) class child IS now emittable, as a member of its outer's companion object (see
     * `Scala3ObjectDef.nestedClasses`), so the real question is no longer POSITION but WHETHER KETTLE WILL
     * ACTUALLY EMIT this child. Defaulted to `{ it.isTopLevel }` — the exact pre-08-07 behaviour — so every
     * pre-existing call site (including this file's own unit tests) is unaffected unless it opts in.
     * `KotlinToScala3Mapper` passes a real predicate: true for a top-level child, and true for a non-top-level
     * child whose owner resolves to the class currently being mapped AND which that class's companion
     * actually carries in its own `nestedClasses` (i.e. the nested child itself mapped cleanly) — false
     * otherwise, including for a nested OBJECT/ENUM_CLASS child, which stays out of 08-07's scope.
     *
     * [childMappingFailureReason] extends the same safety rule to an EMITTABLE child that Kettle still
     * cannot map for a reason unrelated to emittability — e.g. an unrepresentable constructor-parameter
     * type on the child itself. That check needs the caller's own mapping context (the rest of the
     * module, and the same representability rules `mapClassDef`/`mapObjectDef` apply), which this
     * stateless object deliberately does not hold; the default (used by every call site that does not
     * care, including this file's own unit tests) treats every child as mappable.
     */
    fun unrepresentableReason(
        decl: KClassDecl,
        childMappingFailureReason: (KSealedSubclass) -> String? = { null },
        childIsEmittable: (KSealedSubclass) -> Boolean = { it.isTopLevel },
    ): String? {
        if (decl.sealedSubclasses.isEmpty()) {
            return "it declares no subclasses in this module, so a Scala 3 sealed type would have no cases"
        }
        val notEmittable = decl.sealedSubclasses.filterNot(childIsEmittable)
        if (notEmittable.isNotEmpty()) {
            return "its subclass(es) ${notEmittable.joinToString { it.type.dottedName }} are declared inside " +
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
