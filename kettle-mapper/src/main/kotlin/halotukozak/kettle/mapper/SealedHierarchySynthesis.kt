package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3Annotation
import halotukozak.kettle.model.scala3.TermOwnerArg
import halotukozak.kettle.model.scala3.TermPackageArg
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.nullable

/**
 * Synthesizes the Scala 3 sealed-hierarchy shape from a Kotlin sealed class/interface — mirrors
 * [EnumSynthesis]/[CaseClassSynthesis]: stateless, independently testable, no mapper state.
 *
 * Kotlin sealed hierarchies map to a Scala 3 `sealed trait` / `sealed abstract class` plus independent
 * subtype declarations, never to a Scala 3 `enum`: Kotlin imposes none of the constraints a Scala 3 `enum`
 * requires — subtypes may be data classes, plain classes or objects, may live in other files, and may
 * carry arbitrary extra members.
 *
 * The child list is direct children only at every level, straight from Kotlin's own frontend
 * (`IrClass.sealedSubclasses`), so this same function is applied uniformly to a root and to an
 * intermediate sealed node with no "is this the root?" branch anywhere.
 */
internal object SealedHierarchySynthesis {
    /**
     * One `@scala.annotation.internal.Child` per direct subclass, in the order Kotlin reported them.
     *
     * Two argument shapes:
     *  - a class child  -> a TYPE argument
     *  - an object child -> a TERM argument, either top-level (package-qualified) or, for a NESTED
     *    object/data object (`sub.type.simpleName` arrives dotted, e.g. `"Body2.Mem"`), owner-qualified
     *    (`termArgumentOwner`+`termArgumentName`) — the singleton is a member of its outer's companion
     *    object, not a top-level term.
     *
     * Order is not load-bearing — only completeness matters for exhaustiveness.
     *
     * A nested class child's `typeArgument` is built owner-qualified via [Scala3TypeMapping.ownerQualified]
     * the same way, so it pickles through `Scala3TreePickler.typeRef`'s existing `ref.owner != null` branch
     * as `TYPEREF Left -> THIS -> TYPEREF Either$ -> TERMREFpkg arrow.core` — the same by-name shape
     * `Mirror.Product` and the enum case-val `@Child` already use. A top-level child (no dot in
     * `simpleName`) is byte-identical to before — `ownerQualified` degrades to the plain top-level ref, so
     * this is a pure generalisation rather than a new pickler code path.
     */
    fun childAnnotations(subclasses: List<KSealedSubclass>): List<Scala3Annotation> = subclasses.map { sub ->
        when {
            sub.isObject && '.' in sub.type.simpleName -> {
                val qualified = Scala3TypeMapping.ownerQualified(sub.type.packageName, sub.type.simpleName)
                val owner =
                    // a dotted simple name always produces a qualified owner
                    @Suppress("ForbiddenMethodCall")
                    requireNotNull(qualified.owner) {
                        "$qualified came from a dotted simpleName (\"${sub.type.simpleName}\") so ownerQualified " +
                            "must have built an owner"
                    }
                Scala3Annotation(argument = TermOwnerArg(owner, qualified.simpleName))
            }

            sub.isObject -> {
                Scala3Annotation(argument = TermPackageArg(sub.type.packageName, sub.type.simpleName))
            }

            else -> {
                Scala3Annotation(
                    argument = TypeArg(Scala3TypeMapping.ownerQualified(sub.type.packageName, sub.type.simpleName)),
                )
            }
        }
    }

    /**
     * Why this hierarchy must NOT be emitted sealed, or null when it can be.
     *
     * Emitting `SEALED` plus a `@Child` pointing at a declaration Kettle never emits is strictly worse
     * than emitting an ordinary open type: scalac would consider a `match` over the visible children
     * exhaustive, compile it clean, and leave a real `MatchError` waiting at runtime.
     *
     * [childIsEmittable]: a nested (non-`inner`) class child is emittable as a member of its outer's
     * companion (see `Scala3ObjectDef.nestedClasses`), so the real question is not POSITION but
     * WHETHER KETTLE WILL ACTUALLY EMIT this child. Defaults to `{ it.isTopLevel }` so pre-existing call
     * sites (including this file's own unit tests) are unaffected unless they opt in. The mapper passes a real
     * predicate: true for a top-level child, and true for a nested child that was actually hosted, either in the
     * companion of the top-level class being mapped or, for a sealed class that is itself hosted, among the nested
     * declarations already emitted under the same owner chain -- false otherwise, including for a nested
     * OBJECT/ENUM_CLASS child that was not hosted.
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
        val notEmittable = decl.sealedSubclasses.filterNot(childIsEmittable)
        return when {
            decl.sealedSubclasses.isEmpty() -> {
                "it declares no subclasses in this module, so a Scala 3 sealed type would have no cases"
            }

            notEmittable.isNotEmpty() -> {
                "its subclass(es) ${notEmittable.joinToString { it.type.dottedName }} are declared inside " +
                    "another class body, which Kettle does not emit; it is emitted as an ordinary open type " +
                    "instead, so Scala 3 exhaustiveness checking will not apply to it"
            }

            else -> {
                decl.sealedSubclasses.firstNotNullOfOrNull { sub ->
                    childMappingFailureReason(sub)?.let { reason ->
                        "its subclass ${sub.type.dottedName} cannot itself be mapped to Scala 3 ($reason); a " +
                            "Scala 3 consumer must never see a sealed hierarchy whose @Child points at a " +
                            "declaration Kettle does not emit, so it is emitted as an ordinary open type instead"
                    }
                } ?: permittedSubclassesDisagreement(decl)
            }
        }
    }

    /**
     * The precedence rule between `@Metadata`'s own sealed-subclass list and the JVM `PermittedSubclasses`
     * attribute:
     *  - absent (pre-17 bytecode) -> `@Metadata` is authoritative, unchanged
     *  - equal as sets -> unchanged
     *  - different -> refuse to seal, never pick a side: the bytecode list is verifier-enforced and
     *    `@Metadata` is authoritative for Kotlin's own model, so an unresolved disagreement between the two
     *    means Kettle cannot know which list is complete, and over-claiming exhaustiveness is worse than an
     *    ordinary open type.
     */
    private fun permittedSubclassesDisagreement(decl: KClassDecl): String? = nullable {
        assume(decl.permittedSubclasses.isNotEmpty())
        val fromMetadata = decl.sealedSubclasses
            .asSequence()
            .map { it.type.jvmInternalName }
            .toSet()
        val fromBytecode = decl.permittedSubclasses.toSet()
        assume(fromMetadata != fromBytecode)
        val onlyMetadata = (fromMetadata - fromBytecode).sorted()
        val onlyBytecode = (fromBytecode - fromMetadata).sorted()
        return "its @Metadata sealed-subclass list and its JVM PermittedSubclasses attribute disagree " +
            "(only in @Metadata: $onlyMetadata; only in PermittedSubclasses: $onlyBytecode); Kettle cannot tell " +
            "which list is complete, so it is emitted as an ordinary open type instead and Scala 3 " +
            "exhaustiveness checking will not apply to it"
    }

    private val KTypeRef.jvmInternalName
        get() = when (val refShape = shape) {
            is KTypeRef.Named -> refShape.packageName.toString().replace('.', '/') + "/"
            KTypeRef.EmptyPackage, KTypeRef.TypeParam, KTypeRef.Wildcard -> ""
        } + simpleName.toString().replace('.', '$')
}
