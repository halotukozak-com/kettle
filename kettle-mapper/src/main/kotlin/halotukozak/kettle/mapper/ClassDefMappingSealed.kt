@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("ClassDefMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3Annotation
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason
import halotukozak.kettle.util.success

internal class SealedAnnotations(val emitSealed: Boolean, val annotations: List<Scala3Annotation>)

// The child list comes from Kotlin's own whole-module frontend analysis
// (IrClass.sealedSubclasses, read by IrModuleExtractor) — Kettle runs no discovery pass
// of its own. Applied uniformly to a root and to an intermediate sealed node; there is
// deliberately no root detection here.
//
// [hostedHiddenChildren] maps the Kotlin name of a non-public top-level child to the sealed subclass that
// names the private class standing for it in this type's companion; such a child is emittable, needs no
// mapping check of its own, and its @Child points at the hosted class.
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
internal fun KClassDecl.computeSealedAnnotations(
    isTrait: Boolean,
    childIsEmittable: (KSealedSubclass) -> Boolean,
    hostedHiddenChildren: Map<NonEmptyString, KSealedSubclass>,
): SealedAnnotations {
    val sealedReason = ifOrNull(isSealed) { hierarchyReason(hostedHiddenChildren, childIsEmittable) }

    if (sealedReason != null) {
        mapper.refuse(
            UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE,
            if (isTrait) "sealed interface" else "sealed class",
            fullName,
            sealedReason,
        )
    }
    val emitSealed = isSealed && sealedReason == null
    val annotations = if (emitSealed) {
        childAnnotations(hostedHiddenChildren)
    } else {
        []
    }
    return SealedAnnotations(emitSealed, annotations)
}

/** Why this sealed type cannot be emitted sealed, or null; a child in [hosted] is checked no further. */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.hierarchyReason(
    hosted: Map<NonEmptyString, KSealedSubclass>,
    childIsEmittable: (KSealedSubclass) -> Boolean,
): String? = SealedHierarchySynthesis.unrepresentableReason(
    this,
    { sub -> ifOrNull(sub.type.dottedName !in hosted) { sealedChildMappingFailureReason(sub) } },
    { sub -> sub.type.dottedName in hosted || childIsEmittable(sub) },
)

internal fun KClassDecl.childAnnotations(hosted: Map<NonEmptyString, KSealedSubclass>): List<Scala3Annotation> =
    SealedHierarchySynthesis.childAnnotations(sealedSubclasses.map { hosted[it.type.dottedName] ?: it })

/**
 * Why sealed subclass [sub] would itself fail to map to Scala 3, for a reason UNRELATED to sealedness
 * (its position is already checked by [SealedHierarchySynthesis.unrepresentableReason] itself), or
 * null when it maps cleanly.
 *
 * Sealing a hierarchy around a child Kettle cannot actually emit is exactly as unsafe whether the
 * child is nested (already handled) or simply unrepresentable for some other reason — e.g. an
 * unrepresentable constructor-parameter type. Checked directly against the child's own declared
 * supertypes/constructor-parameter/type-parameter shapes, the same representability rules
 * [mapClassDef]/[mapObjectDef] themselves apply, rather than by a recursive trial mapping — this
 * cannot loop even through a chain of intermediate sealed nodes.
 */
context(mapper: KotlinToScala3Mapper)
internal fun sealedChildMappingFailureReason(sub: KSealedSubclass): String? = reason {
    // A NESTED child's own representability is already checked by childIsEmittable -- it only
    // appears in the outer's nestedClasses (and so only passes childIsEmittable) once mapClassDef has
    // ALREADY mapped it successfully. mapper.topLevelDeclsByFullName is keyed by TOP-LEVEL declarations only
    // (map()'s own module.files.flatMap { it.classes }), so looking a nested child up there would
    // always miss and wrongly mapper.refuse to seal every hierarchy with a genuinely-mappable nested child.
    if (!sub.isTopLevel) success()
    val childDecl = mapper.topLevelDeclsByFullName[sub.type.dottedName]
    assume(childDecl != null) {
        "no public top-level declaration named ${sub.type.dottedName} was found in this module"
    }
    assume(childDecl.visibility == KVisibility.PUBLIC) { "${sub.type.dottedName} is not public" }
    val typeRefs = buildList {
        childDecl.superClass?.let { add(it) }
        addAll(childDecl.superInterfaces)
        addAll(childDecl.primaryConstructorParams.map { it.type })
    }
    val badRefReason = typeRefs.firstNotNullOfOrNull { Scala3TypeMapping.unrepresentableReason(it) }
    assume(badRefReason == null) { badRefReason }
    assume(childDecl.typeParameters.all { it.isMappable }) {
        "one of ${sub.type.dottedName}'s type parameters is not representable"
    }
}

/**
 * Mirrors [toScala3]'s own success condition without reporting diagnostics — used only to predict
 * whether a sealed child's own type parameter would map cleanly.
 *
 * A type parameter with 2+ upper bounds is emitted as a Scala 3 intersection bound, so the only failure
 * mode is an individually-unrepresentable bound, handled by the check below.
 */
internal val KTypeParam.isMappable: Boolean
    get() = !upperBounds.any { Scala3TypeMapping.unrepresentableReason(it) != null }
