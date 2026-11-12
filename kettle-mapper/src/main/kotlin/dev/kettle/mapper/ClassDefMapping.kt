@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ClassKind
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3PlainClass
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3ValueClassRoot
import dev.kettle.util.BreakContext
import dev.kettle.util.NonEmptyString
import dev.kettle.util.assume
import dev.kettle.util.nn
import dev.kettle.util.nullable
import dev.kettle.util.reason
import dev.kettle.util.success
import dev.kettle.util.toNonEmpty

context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapClassDef(
    pkg: NonEmptyString?,
    childIsEmittable: (KSealedSubclass) -> Boolean = { it.isTopLevel },
    nested: Boolean = false,
    hostedHiddenChildren: Map<NonEmptyString, KSealedSubclass> = emptyMap(),
): Scala3ClassDef? = nullable {
    context(location) {
        validateValueClassShape()

        val typeParams = typeParameters.map { it.toScala3(fullName, ownerIsClass = true).nn() }

        val isTrait = kind == KDeclKind.INTERFACE

        val parents = mapParentsAndInterfaces(isTrait)

        val ctorParams = mapCtorParams()

        // Applied when the class is generic (e.g. Arrow's own `data class Some<out T>(val value: T)`)
        // so a synthesized member returning "the class's own type" -- copy's return type, most directly --
        // actually names Some[T], not the un-parametrized (and TASTY-invalid for a generic class) bare
        // `Some`. Non-generic classes (typeParams empty) keep the exact prior bare-reference shape.
        val selfType = Scala3TypeRef(
            pkg,
            simpleName,
            typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) },
        )

        // A root class's own methods get no module-class forwarder -- CASE_CLASS runtime backing
        // already owns the root class itself; jvmOwnerIsStatic is irrelevant here.
        val methods = functions
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .flatMap {
                it.toScala3(fullName, jvmOwnerIsStatic = false, ownerIsValueClass = isValueClass, seqForwarded = false)
            }
            .toList()
            .resolveOperatorAliasCollisions(fullName)
            .resolveDefaultOverloadCollisions(fullName)
            .toMutableList()

        val values = properties
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .mapNotNull {
                it.toScala3(
                    fullName,
                    jvmOwnerIsStatic = false,
                    ownerIsValueClass = isValueClass,
                    eraseValueClass = !isValueClass,
                    // Only a top-level class's own unit gets the emitter's property-name bridge.
                    abstractAccessorBridged = !isTrait && !nested,
                )
            }.toList()

        methods += synthesizeCtorDefaultOverloads(ctorParams.mapped, nested)

        diagnoseSecondaryConstructors(eligibleClass = !nested && !isValueClass)

        // Data classes: synthesize the full Scala 3 case-class member set fresh from the
        // constructor parameters rather than relabelling Kotlin's own componentN/copy/equals/hashCode —
        // the two languages' shapes are different protocols, not
        // different spellings.
        val finalTraitParents = if (isData) {
            listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE) + parents.traitParents
        } else {
            parents.traitParents
        }
        if (isData) {
            methods += CaseClassSynthesis.classMembers(
                selfType,
                ctorParams.mapped,
                synthesizePartialCopy = !nested,
            )
        }
        val caseAccessors = if (isData) ctorParams.mapped.map { Scala3ValDef(it.name, it.type) } else []

        val sealedAnnotations = computeSealedAnnotations(isTrait, childIsEmittable, hostedHiddenChildren)

        // A Kotlin class's shape is exactly one of these -- isTrait/isData/isValueClass are
        // mutually exclusive by Kotlin's own language rules (KClassDecl.isData already requires
        // kind == CLASS || OBJECT, never INTERFACE; an interface or a value class can never be a
        // data class either). [Scala3ClassKind] makes that exclusivity a property of the type Kettle
        // emits, not merely of the Kotlin source it was read from.
        val kind: Scala3ClassKind = when {
            isTrait -> Scala3Trait
            isData -> Scala3CaseClass(caseAccessors)
            isValueClass -> Scala3ValueClassRoot
            else -> Scala3PlainClass
        }

        return Scala3ClassDef(
            packageName = pkg,
            simpleName = simpleName,
            kind = kind,
            typeParams = typeParams,
            classParent = parents.classParent,
            traitParents = finalTraitParents,
            methods = methods,
            values = values,
            ctorParams = ctorParams.mapped,
            // A value class's own ctor param always stays unerased (mapCtorParams above), so
            // ctorParams.anyErased is only ever true here for a non-value class whose own ctor param
            // happens to be value-class-typed -- see Scala3ClassDef.valueClassErasedCtor's own KDoc.
            valueClassErasedCtor = ctorParams.anyErased,
            isSealed = sealedAnnotations.emitSealed,
            // A value class is forced ABSTRACT regardless of its own (always-false) Kotlin modality --
            // this is the mechanism that keeps a Scala consumer from `new`-ing it directly (its real
            // <init> is JVM-private); the same, already-proven pattern EnumSynthesis uses to keep an
            // enum root un-instantiable while still declaring real constructor parameters.
            isAbstract = (isAbstract || isValueClass) && !isTrait,
            annotations = sealedAnnotations.annotations,
        )
    }
}

/**
 * Where a hosted sealed node's own children are placed, so a child's reference to that node as its parent names
 * the hosted node rather than the Kotlin top-level declaration that is never emitted.
 */
internal class ParentRewrite(val node: KClassDecl, val hostedRef: Scala3TypeRef) {
    fun apply(ref: Scala3TypeRef): Scala3TypeRef =
        if (ref.owner == null && ref.packageName == node.packageName && ref.simpleName == node.simpleName) {
            Scala3TypeRef(null, hostedRef.simpleName, typeArguments = ref.typeArguments, owner = hostedRef.owner)
        } else {
            ref
        }
}

/**
 * A non-public implementor of a sealed type as the private, member-less class that stands for it in the sealed
 * type's companion ([ownerRef]). The class exists in the Scala view only so that exhaustivity checking counts
 * the hidden case; clients cannot name it, and its Kotlin members stay unexposed. A sealed implementor keeps
 * `sealed`, its own children being those in [hostedChildren]. Null when the child is not a shape this stands in
 * for (an inner or value class, a sealed class with a child that is not hosted), or when a supertype or type
 * parameter of it is not representable.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapHiddenSealedChild(
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
    parentRewrite: ParentRewrite? = null,
    hostedChildren: Map<NonEmptyString, KSealedSubclass> = emptyMap(),
): Scala3ClassDef? = nullable {
    context(location) {
        assume(kind == KDeclKind.CLASS || kind == KDeclKind.INTERFACE)
        assume(!isInner && !isValueClass)
        val supertypes = listOfNotNull(superClass) + superInterfaces
        assume(supertypes.all { Scala3TypeMapping.unrepresentableReason(it) == null })
        assume(typeParameters.all { it.isMappable })
        assume(!isSealed || hierarchyReason(hostedChildren) { false } == null)

        val isTrait = kind == KDeclKind.INTERFACE
        val typeParams = typeParameters.map { it.toScala3(fullName, ownerIsClass = true).nn() }
        val parents = mapParentsAndInterfaces(isTrait)
        return Scala3ClassDef(
            packageName = pkg,
            simpleName = simpleName,
            kind = if (isTrait) Scala3Trait else Scala3PlainClass,
            typeParams = typeParams,
            classParent = parents.classParent?.let { parentRewrite.rewrite(it) },
            traitParents = parents.traitParents.map { parentRewrite.rewrite(it) },
            isSealed = isSealed,
            isAbstract = isAbstract && !isTrait,
            annotations = if (isSealed) childAnnotations(hostedChildren) else [],
            owner = ownerRef,
            isPrivate = true,
        )
    }
}

/** A non-public (data) object implementor of a sealed type as the private, member-less object standing for it. */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapHiddenSealedObject(
    pkg: NonEmptyString?,
    parentRewrite: ParentRewrite? = null,
): Scala3ObjectDef? = nullable {
    context(location) {
        assume(kind == KDeclKind.OBJECT)
        val supertypes = listOfNotNull(superClass) + superInterfaces
        assume(supertypes.all { Scala3TypeMapping.unrepresentableReason(it) == null })

        val parents = mapParentsAndInterfaces(isTrait = false)
        return Scala3ObjectDef(
            packageName = pkg,
            simpleName = simpleName,
            classParent = parents.classParent.nn().let { parentRewrite.rewrite(it) },
            traitParents = parents.traitParents.map { parentRewrite.rewrite(it) },
            isPrivate = true,
        )
    }
}

private fun ParentRewrite?.rewrite(ref: Scala3TypeRef): Scala3TypeRef = this?.apply(ref) ?: ref

// A @JvmInline value class derives as an ordinary Scala3ClassDef through the SAME machinery
// below -- superClass/superInterfaces/methods/properties -- with two adjustments applied
// further down: it is forced ABSTRACT (no Scala consumer can `new` it; the real <init> is
// JVM-private) and an own-declared member with no instance-dispatchable twin is refused
// per-member inside KFunctionDecl.map, not here. A value class declaring its OWN type
// parameter(s) still stays refused at the class level -- its box/unbox ABI is not yet
// derivable in general -- except kotlin.Result, whose own measured shape (single type
// parameter, public box-impl/unbox-impl/constructor-impl) is already fully derivable.
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KClassDecl.validateValueClassShape() {
    if (isValueClass && typeParameters.isNotEmpty() && fullName != KOTLIN_RESULT_DOTTED_NAME) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.VALUE_CLASS,
            "class",
            fullName,
            "declares its own type parameter(s); a generic @JvmInline value class's box/unbox ABI " +
                "is not yet representable",
        )
    }
}

private class ClassParents(val classParent: Scala3TypeRef?, val traitParents: List<Scala3TypeRef>)

/** Maps the superclass and super-interfaces, refusing any unrepresentable one. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KClassDecl.mapParentsAndInterfaces(isTrait: Boolean): ClassParents {
    val classParent: Scala3TypeRef? = ifOrNull(!isTrait) {
        when (val superRef = superClass) {
            null -> {
                Scala3TypeRef.OBJECT
            }

            else -> {
                mapper.refuseAndAbortIfUnrepresentable(superRef, "class", fullName)
                superRef.toScala3()
            }
        }
    }

    val mappedInterfaces = superInterfaces.map { ref ->
        mapper.refuseAndAbortIfUnrepresentable(ref, "class", fullName)
        ref.toScala3()
    }

    // Measured against a real scalac: a trait that itself extends another trait needs
    // java.lang.Object explicit in ITS OWN parents list too, not only when it has no interface parent
    // at all -- omitting it produced "bad parents" from dotc's Erasure phase for `trait Round : Shape`.
    // The no-interface case already carried this; unify both under one rule.
    val traitParents = if (isTrait) [Scala3TypeRef.OBJECT] + mappedInterfaces else mappedInterfaces

    return ClassParents(classParent, traitParents)
}

private class CtorParams(val mapped: List<Scala3Param>, val anyErased: Boolean)

// A value class's own ctor param stays unerased: mapValueClassCompanion derives box-impl's root type from it.

/** Maps the primary-constructor parameters, erasing value-class-typed ones unless this class is itself one. */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KClassDecl.mapCtorParams(): CtorParams {
    var anyCtorParamErased = false
    val mappedCtorParams = primaryConstructorParams.map { (name, type) ->
        val erased = if (isValueClass) null else Scala3TypeMapping.tableStakesValueClassUnderlying(type)
        if (erased == null) mapper.refuseAndAbortIfUnrepresentable(type, "class", fullName)
        if (erased != null) anyCtorParamErased = true
        Scala3Param(name, erased ?: type.toScala3())
    }
    return CtorParams(mappedCtorParams, anyCtorParamErased)
}

// A defaulted PRIMARY-constructor parameter gets a real, reduced-arity Scala constructor overload --
// appended to Scala3ClassDef.methods as an ordinary Scala3DefDef named CONSTRUCTOR_NAME ("<init>"),
// through the exact SAME generic defDef() pickler writer an auxiliary Scala constructor already
// rides (measured: AUX_MATCHES_ORDINARY_DEFDEF == true) -- NEVER a DefaultConstructorMarker/int-mask
// parameter in Kettle's OWN emitted TASTY. The
// overload's BODY (CtorDefaultForwarderRuntimeBacking, kettle-tasty-emitter) calls INTO kotlinc's
// real marker+mask <init>; that is bytecode Kettle authors, not TASTY Kettle emits.
//
// Scoped to TOP-LEVEL classes only (!nested), mirroring the equivalent nested-class scoping for
// auxiliary constructors: synthesizing more than one member of the same kind inside a NESTED class's
// TEMPLATE was measured to crash real scalac's patternMatcher for `copy` (a pickler-level
// owner-qualification interaction). The identical TEMPLATE shape risk
// plausibly applies to a second `<init>` DEFDEF and was NOT re-measured here -- staying conservative
// is safer than risking the same crash for a nested class with a defaulted primary-constructor
// parameter. A documented limitation, not a regression: nested classes never had this before either.
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun KClassDecl.synthesizeCtorDefaultOverloads(
    mappedCtorParams: List<Scala3Param>,
    nested: Boolean,
): List<Scala3DefDef> {
    val primary = ctorDefDef(mappedCtorParams)
    val ctorOverloads = mutableListOf<Scala3DefDef>()
    if (!nested && primaryConstructorParams.any { it.hasDefault }) {
        ctorOverloads += primary.defaultOverloads(primaryConstructorParams, mappedCtorParams)
    }
    for (secondary in secondaryConstructors.filter { it.derivesOverloads(eligibleClass = !nested && !isValueClass) }) {
        val mapped = secondary.params.map { Scala3Param(it.name, it.type.toScala3()) }
        ctorOverloads += ctorDefDef(mapped)
        ctorOverloads += ctorDefDef(mapped).defaultOverloads(secondary.params, mapped)
    }
    // The primary constructor occupies its own JVM signature but is not a member of `methods`, so it
    // joins the collision check and is dropped again afterwards.
    return if (ctorOverloads.isEmpty()) {
        []
    } else {
        ([primary] + ctorOverloads).resolveDefaultOverloadCollisions(fullName).drop(1)
    }
}

private fun ctorDefDef(params: List<Scala3Param>) = Scala3DefDef(
    name = CONSTRUCTOR_NAME,
    returnType = Scala3TypeRef.UNIT,
    typeParams = [],
    params = params,
    hasParamClause = true,
    jvmOwnerIsStatic = false,
)

// `isAbstract` stays at its default `false`: constructors are structurally exempt from dotc's `Deferred`
// inference (`!name.isConstructorName` in `TreeUnpickler.normalizeFlags`), and a probe that wrote a
// placeholder rhs on every DEFDEF found real scalac accepting it.
//
// One reduced-arity overload per omittable defaulted parameter set of the constructor [this] describes:
// every trailing-suffix drop, then every omittable subset of the non-trailing defaulted parameters alone
// or combined with a trailing-suffix drop, mirroring the function path's subset enumeration.
private fun Scala3DefDef.defaultOverloads(
    declared: List<KValueParam>,
    mapped: List<Scala3Param>,
): List<Scala3DefDef> {
    val trailingDefaultRun = declared.asReversed().takeWhile { it.hasDefault }.size
    val overloads = mutableListOf<Scala3DefDef>()
    for (dropCount in 1..trailingDefaultRun) {
        val keepCount = mapped.size - dropCount
        overloads += copy(
            params = mapped.subList(0, keepCount).toList(),
            synthesis = Scala3DefaultForward(
                droppedParams = mapped.subList(keepCount, mapped.size).toNonEmpty(),
                mask = (keepCount until mapped.size).sumOf { 1 shl it },
            ),
        )
    }
    val trailingRunStart = mapped.size - trailingDefaultRun
    val nonTrailingDefaulted = (0 until trailingRunStart).filter { declared[it].hasDefault }
    val suffixes = listOf(emptySet<Int>()) + (1..trailingDefaultRun).map { k ->
        (mapped.size - k until mapped.size).toSet()
    }
    for (dropped in defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)) {
        overloads += copy(
            params = mapped.filterIndexed { i, _ -> i !in dropped },
            synthesis = Scala3DefaultForward(
                droppedParams = dropped.sorted().map { mapped[it] }.toNonEmpty(),
                mask = dropped.sumOf { 1 shl it },
            ),
        )
    }
    return overloads
}

// A secondary constructor derives overloads when it is public, has a defaulted parameter, lives in a
// top-level non-value class (a second `<init>` in a nested class's template crashes scalac's pattern matcher) and
// every parameter type is representable and not a value class (its real `<init>` takes the mangled form).
private fun KSecondaryConstructor.derivesOverloads(eligibleClass: Boolean): Boolean = eligibleClass &&
    visibility == KVisibility.PUBLIC &&
    params.any { it.hasDefault } &&
    params.all { Scala3TypeMapping.unrepresentableReason(it.type) == null && !it.type.isValueClass }

// A secondary constructor with a defaulted parameter that [derivesOverloads] rejects cannot offer its
// defaults to Scala. Non-public ones are unreachable anyway and stay silent; a secondary constructor
// without defaults stays unrepresented and silent, so no warning fires on an ordinary one.
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.diagnoseSecondaryConstructors(eligibleClass: Boolean) {
    for (secondary in secondaryConstructors) {
        val refused = secondary.visibility == KVisibility.PUBLIC &&
            secondary.params.any { it.hasDefault } &&
            !secondary.derivesOverloads(eligibleClass)
        if (refused) {
            context(secondary.location) {
                mapper.refuse(
                    UnsupportedConstruct.DEFAULT_ARGUMENT,
                    "secondary constructor",
                    fullName,
                    "its defaulted parameters cannot be omitted from Scala: the constructor is declared in a " +
                        "nested class or takes a value-class or unrepresentable parameter type; call the " +
                        "primary constructor, or supply every parameter through a factory function",
                )
            }
        }
    }
}

private class SealedAnnotations(val emitSealed: Boolean, val annotations: List<Scala3Annotation>)

// The child list comes from Kotlin's own whole-module frontend analysis
// (IrClass.sealedSubclasses, read by IrModuleExtractor) — Kettle runs no discovery pass
// of its own. Applied uniformly to a root and to an intermediate sealed node; there is
// deliberately no root detection here.
//
// [hostedHiddenChildren] maps the Kotlin name of a non-public top-level child to the sealed subclass that
// names the private class standing for it in this type's companion; such a child is emittable, needs no
// mapping check of its own, and its @Child points at the hosted class.
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun KClassDecl.computeSealedAnnotations(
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
private fun KClassDecl.hierarchyReason(
    hosted: Map<NonEmptyString, KSealedSubclass>,
    childIsEmittable: (KSealedSubclass) -> Boolean,
): String? = SealedHierarchySynthesis.unrepresentableReason(
    this,
    { sub -> ifOrNull(sub.type.dottedName !in hosted) { sealedChildMappingFailureReason(sub) } },
    { sub -> sub.type.dottedName in hosted || childIsEmittable(sub) },
)

private fun KClassDecl.childAnnotations(hosted: Map<NonEmptyString, KSealedSubclass>): List<Scala3Annotation> =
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
