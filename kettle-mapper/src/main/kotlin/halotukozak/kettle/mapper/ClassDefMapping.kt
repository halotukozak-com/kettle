@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("ClassDefMappingKt")
@file:JvmMultifileClass

package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassKind
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3PlainClass
import halotukozak.kettle.model.scala3.Scala3Trait
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValueClassRoot
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.toNonEmpty

context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapClassDef(
    pkg: NonEmptyString?,
    childIsEmittable: (KSealedSubclass) -> Boolean = { it.isTopLevel },
    owner: Scala3TypeRef? = null,
    hostedHiddenChildren: Map<NonEmptyString, KSealedSubclass> = emptyMap(),
): Scala3ClassDef? = nullable {
    context(location) {
        val nested = owner != null
        val typeParams = typeParameters.map { it.toScala3(fullName, ownerIsClass = true).nn() }

        val isTrait = kind == KDeclKind.INTERFACE

        val parents = mapParentsAndInterfaces(isTrait)

        val ctorParams = mapCtorParams(nested)

        // Applied when the class is generic (e.g. Arrow's own `data class Some<out T>(val value: T)`)
        // so a synthesized member returning "the class's own type" -- copy's return type, most directly --
        // actually names Some[T], not the un-parametrized (and TASTY-invalid for a generic class) bare
        // `Some`. Non-generic classes (typeParams empty) keep the exact prior bare-reference shape.
        val selfTypeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) }
        val selfType = if (owner != null) {
            Scala3TypeRef(null, simpleName, typeArguments = selfTypeArguments, owner = owner)
        } else {
            Scala3TypeRef.inPackage(pkg, simpleName, typeArguments = selfTypeArguments)
        }

        // A root class's own methods get no module-class forwarder -- CASE_CLASS runtime backing
        // already owns the root class itself; jvmOwnerIsStatic is irrelevant here.
        val methods = mapMemberFunctions(fullName, nested).toMutableList()

        val values = mapMemberProperties(isTrait, nested).aliasGettersClashingWith(methods)

        methods += synthesizeCtorDefaultOverloads(ctorParams.mapped, typeParams, nested)

        if (!derivesSecondaryConstructorsAsFactories(nested)) {
            diagnoseSecondaryConstructors()
        }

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
                classTypeParams = typeParams,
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
            genericValueClassCtorParams = ctorParams.genericBridged,
            erasedSecondaryCtors = erasedSecondaryCtors(),
            isSealed = sealedAnnotations.emitSealed,
            // A value class is forced ABSTRACT regardless of its own (always-false) Kotlin modality --
            // this is the mechanism that keeps a Scala consumer from `new`-ing it directly (its real
            // <init> is JVM-private); the same, already-proven pattern EnumSynthesis uses to keep an
            // enum root un-instantiable while still declaring real constructor parameters.
            isAbstract = (isAbstract || isValueClass) && !isTrait,
            annotations = sealedAnnotations.annotations,
            owner = owner,
            hasPrivateConstructor = kind is Scala3PlainClass && primaryConstructorVisibility == KVisibility.PRIVATE,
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
// per-member inside KFunctionDecl.map, not here. A generic value class carries its type parameters like
// any generic class; its companion `apply` is generic too (see mapValueClassCompanion).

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

private class CtorParams(
    val mapped: List<Scala3Param>,
    val anyErased: Boolean,
    val genericBridged: Map<Int, Scala3TypeRef> = emptyMap(),
)

// A value class's own ctor param stays unerased: mapValueClassCompanion derives box-impl's root type from it.

/**
 * Maps the primary-constructor parameters, erasing value-class-typed ones unless this class is itself one. A
 * non-null generic value class keeps its boxed type in a class that [bridgesGenericCtorParams] accepts: the
 * runtime backing adds the constructor of that shape, unboxing into kotlinc's private erased one.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
private fun KClassDecl.mapCtorParams(nested: Boolean): CtorParams {
    var anyCtorParamErased = false
    val bridgeable = bridgesGenericCtorParams(nested)
    val bridged = mutableMapOf<Int, Scala3TypeRef>()
    val mappedCtorParams = primaryConstructorParams.mapIndexed { index, (name, type) ->
        // kotlinc types such a parameter as Object; a class whose constructor takes kotlin.Result gets a public
        // constructor over the boxed Result that unboxes into kotlinc's erased one.
        val resultBridged = bridgesResultCtorParam(type, nested)
        if (!isValueClass && type.isResult && !resultBridged) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.VALUE_CLASS,
                "class",
                fullName,
                "a primary constructor parameter of type kotlin.Result has no bridge to its erased JVM type",
            )
        }
        val genericBridged = bridgesCtorParam(type, bridgeable) || resultBridged
        val erased = if (isValueClass ||
            genericBridged
        ) {
            null
        } else {
            type.erasedValueClassReference()
        }
        if (erased == null) {
            mapper.refuseAndAbortIfUnrepresentable(type, "class", fullName, genericValueClassBridged = genericBridged)
        }
        if (erased != null && !erased.isNullableAnyVal) anyCtorParamErased = true
        if (genericBridged) {
            bridged[index] = type.bridgedUnderlying.takeUnless { resultBridged } ?: Scala3TypeRef.OBJECT
        }
        Scala3Param(name, erased ?: type.toScala3())
    }
    return CtorParams(mappedCtorParams, anyCtorParamErased, bridged)
}

/**
 * True when a constructor parameter of [type] keeps its boxed type and is unboxed by the runtime backing: a generic
 * value class in a class that [bridgesGenericCtorParams] accepts, or a non-generic one in a value class, whose
 * constructor kotlinc erases to the root underlying type.
 */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.bridgesCtorParam(type: KTypeRef, bridgeable: Boolean): Boolean =
    (bridgeable && type.isBridgedGenericValueClass) || (isValueClass && type.isBridgedNonGenericValueClass)

/** A plain, non-data class whose primary constructor Scala can see takes a non-null `kotlin.Result` as a boxed parameter. */
private fun KClassDecl.bridgesResultCtorParam(type: KTypeRef, nested: Boolean): Boolean = type.isDirectResult &&
    !nested && kind == KDeclKind.CLASS && !isValueClass && !isData && !isAbstract && !isSealed && !isInner &&
    primaryConstructorVisibility.isVisibleToScala

private fun KClassDecl.bridgesGenericCtorParams(nested: Boolean): Boolean =
    !nested && kind == KDeclKind.CLASS && !isValueClass && !isAbstract && !isSealed && !isInner &&
        primaryConstructorVisibility == KVisibility.PUBLIC

// A defaulted PRIMARY-constructor parameter gets a real, reduced-arity Scala constructor overload --
// appended to Scala3ClassDef.methods as an ordinary Scala3DefDef named CONSTRUCTOR_NAME ("<init>"),
// through the exact SAME generic defDef() pickler writer an auxiliary Scala constructor already
// rides (measured: AUX_MATCHES_ORDINARY_DEFDEF == true) -- NEVER a DefaultConstructorMarker/int-mask
// parameter in Kettle's OWN emitted TASTY. The
// overload's BODY (CtorDefaultForwarderRuntimeBacking, kettle-tasty-emitter) calls INTO kotlinc's
// real marker+mask <init>; that is bytecode Kettle authors, not TASTY Kettle emits.
//
// A value class gets none: its real constructor is the static constructor-impl$default, not a marker+mask <init>.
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
    classTypeParams: List<Scala3TypeParam>,
    nested: Boolean,
): List<Scala3DefDef> {
    val primary = ctorDefDef(mappedCtorParams, classTypeParams)
    val ctorOverloads = buildList {
        if (!nested && !isValueClass && primaryConstructorVisibility != KVisibility.PRIVATE &&
            primaryConstructorParams.any { it.hasDefault }
        ) {
            addAll(primary.defaultOverloads(primaryConstructorParams, mappedCtorParams))
        }
        val outerParam = primaryConstructorParams.firstOrNull().takeIf { isInner }
        for (secondary in secondaryConstructors.filter { it.derivesOverloads(this@synthesizeCtorDefaultOverloads) }) {
            // An inner class's real constructor takes the outer instance first, as its primary one does.
            val mapped = listOfNotNull(outerParam?.let { Scala3Param(it.name, it.type.toScala3()) }) +
                secondary.mappedParams()
            val declared = listOfNotNull(outerParam) + secondary.params
            val hasRepeatedTwin =
                secondary.params.lastOrNull()?.isVararg == true && secondary.params.none { it.hasDefault }
            this += ctorDefDef(mapped, classTypeParams).copy(hasRepeatedTwin = hasRepeatedTwin)
            addAll(
                ctorDefDef(mapped, classTypeParams)
                    .defaultOverloads(declared, mapped, secondary = true, leadingOuter = outerParam != null),
            )
        }
    }
    // The primary constructor occupies its own JVM signature but is not a member of `methods`, so it
    // joins the collision check and is dropped again afterwards.
    return if (ctorOverloads.isEmpty()) {
        []
    } else {
        ([primary] + ctorOverloads).resolveDefaultOverloadCollisions(fullName).drop(1)
    }
}

// A constructor of a generic class is polymorphic over the class's own type parameters, as the primary one is.
private fun ctorDefDef(params: List<Scala3Param>, classTypeParams: List<Scala3TypeParam>) = Scala3DefDef(
    name = CONSTRUCTOR_NAME,
    returnType = Scala3TypeRef.UNIT,
    typeParams = classTypeParams,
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
    secondary: Boolean = false,
    leadingOuter: Boolean = false,
): List<Scala3DefDef> {
    // Kotlin passes the omitted parameters to its `$default` bridge as the bits of one Int mask; a longer constructor gets a second one.
    if (mapped.size > Int.SIZE_BITS) return []
    val trailingDefaultRun = declared.asReversed().takeWhile { it.hasDefault }.size
    val trailingRunStart = mapped.size - trailingDefaultRun
    val nonTrailingDefaulted = (0 until trailingRunStart).filter { declared[it].hasDefault }
    val suffixes = listOf(emptySet<Int>()) + (1..trailingDefaultRun).map { k ->
        (mapped.size - k until mapped.size).toSet()
    }
    return buildList {
        for (dropCount in 1..trailingDefaultRun) {
            val keepCount = mapped.size - dropCount
            this += copy(
                params = mapped.subList(0, keepCount).toList(),
                synthesis = Scala3DefaultForward(
                    droppedParams = mapped.subList(keepCount, mapped.size).toNonEmpty(),
                    mask = (keepCount until mapped.size).sumOf { 1 shl it },
                    targetsSecondaryConstructor = secondary,
                    leadingOuter = leadingOuter,
                ),
            )
        }
        for (dropped in defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)) {
            this += copy(
                params = mapped.filterIndexed { i, _ -> i !in dropped },
                synthesis = Scala3DefaultForward(
                    droppedParams = dropped.sorted().map { mapped[it] }.toNonEmpty(),
                    mask = dropped.sumOf { 1 shl it },
                    targetsSecondaryConstructor = secondary,
                    leadingOuter = leadingOuter,
                ),
            )
        }
    }
}

// A top-level, non-generic value class derives each public secondary constructor as a companion `apply`
// (see mapValueClassCompanion), so none of them is diagnosed as refused here.
private fun KClassDecl.derivesSecondaryConstructorsAsFactories(nested: Boolean): Boolean =
    isValueClass && !nested && typeParameters.isEmpty()

// A secondary constructor is derived when it is public, lives in a non-value class and every parameter type is
// representable and not a nullable or unerasable value class. An inner class's constructor additionally takes no
// value-class parameter, whose erased form its outer-first constructor bridge does not carry.
context(mapper: KotlinToScala3Mapper)
private fun KSecondaryConstructor.derivesOverloads(owner: KClassDecl): Boolean = !owner.isValueClass &&
    visibility == KVisibility.PUBLIC &&
    params.all { Scala3TypeMapping.unrepresentableReason(it.type) == null && it.type.isErasableOrPlain() } &&
    !(owner.isInner && params.any { it.type.isValueClass })

context(mapper: KotlinToScala3Mapper)
private fun KTypeRef.isErasableOrPlain(): Boolean {
    if (!isValueClass) return true
    val erased = erasedValueClassReference()
    return erased != null && !erased.isNullableAnyVal
}

// A value-class-typed parameter keeps the erased type kotlinc's own constructor takes there, as the primary
// constructor's does.
context(mapper: KotlinToScala3Mapper)
private fun KSecondaryConstructor.mappedParams(): List<Scala3Param> =
    params.map { Scala3Param(it.name, it.type.erasedValueClassReference() ?: it.type.toScala3()) }

context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.erasedSecondaryCtors(): List<List<Scala3Param>> = secondaryConstructors
    .filter { secondary -> secondary.derivesOverloads(this) && secondary.params.any { it.type.isValueClass } }
    .map { it.mappedParams() }

// A public secondary constructor with a defaulted parameter that [derivesOverloads] rejects cannot offer its defaults
// to Scala, and the refusal names the first reason that applies. A non-public one is unreachable anyway and a
// constructor without defaults stays silent, so no warning fires on an ordinary one.
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.diagnoseSecondaryConstructors() {
    for (secondary in secondaryConstructors) {
        val cause = secondary
            .takeIf { it.visibility == KVisibility.PUBLIC && it.params.any { p -> p.hasDefault } }
            ?.omittedDefaultsRefusalCause(this)
        if (cause != null) {
            context(secondary.location) {
                mapper.refuse(
                    UnsupportedConstruct.DEFAULT_ARGUMENT,
                    "secondary constructor",
                    fullName,
                    "its defaulted parameters cannot be omitted from Scala: $cause; call the primary constructor, " +
                        "or supply every parameter through a factory function",
                )
            }
        }
    }
}

context(mapper: KotlinToScala3Mapper)
private fun KSecondaryConstructor.omittedDefaultsRefusalCause(owner: KClassDecl): String? {
    val unrepresentable = params.firstNotNullOfOrNull { Scala3TypeMapping.unrepresentableReason(it.type) }
    return when {
        owner.isValueClass -> "the constructor belongs to a generic or nested value class"

        unrepresentable != null -> "a parameter type is not representable ($unrepresentable)"

        params.any { !it.type.isErasableOrPlain() } ->
            "a parameter is a nullable or unerasable value class, whose constructor kotlinc compiles with a mangled signature"

        owner.isInner && params.any { it.type.isValueClass } ->
            "the constructor belongs to an inner class and takes a value-class parameter"

        else -> null
    }
}

/**
 * A property getter erases to `getX()`, so a Scala `def x` pickled without an alias is looked up under the
 * JVM name `x()` and meets a same-named function of the class instead. A property whose name matches a
 * parameterless function of the same class is therefore aliased to its real accessor name, which lets
 * `x` and `x()` both resolve.
 */
private fun List<Scala3ValDef>.aliasGettersClashingWith(methods: List<Scala3DefDef>): List<Scala3ValDef> {
    val parameterless = methods.filter { it.jvmOverloadKey == it.name + "()" }.map { it.name }.toSet()
    return map {
        if (it.targetName == null && it.name in parameterless) {
            it.copy(targetName = it.jvmGetterName ?: kotlinGetterName(it.name))
        } else {
            it
        }
    }
}

/** Scala sees a public member and a `protected` one; the latter only from a subclass. */
private val KVisibility.isInheritedByScalaSubclass: Boolean
    get() = this == KVisibility.PUBLIC || this == KVisibility.PROTECTED

context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun KClassDecl.mapMemberProperties(isTrait: Boolean, nested: Boolean): List<Scala3ValDef> {
    val ctorPropertyNames = primaryConstructorParams.map { it.name }.toSet()
    return properties
        .asSequence()
        .filter { it.visibility.isInheritedByScalaSubclass }
        .map { if (isData && it.name in ctorPropertyNames) it.withCaseAccessorType() else it }
        .mapNotNull {
            it.toScala3(
                fullName,
                jvmOwnerIsStatic = false,
                ownerIsValueClass = isValueClass,
                eraseValueClass = !isValueClass,
                // An abstract `var` of an ordinary type gets the emitter's property-name bridge wherever it is declared; an abstract `val`
                // only in a top-level class, since Scala code implements the `val` of a trait or a nested class under
                // the aliased getter name.
                abstractAccessorBridged = it.isPlainVar || (!isTrait && !nested),
                isConstructorProperty = it.name in ctorPropertyNames,
            )
        }
        // A data class is final, so nothing overrides its constructor properties; a target name on one would add a
        // second member next to the case accessor and make a Scala caller see an ambiguous overload.
        .map { if (isData && it.name in ctorPropertyNames) it.copy(targetName = null) else it }
        .toList()
}

/**
 * A data class constructor property is read through the case accessor, which returns the constructor parameter's own
 * type, so a boxed getter of an override of a generic or `Any?` property must not make the property boxed as well.
 */
private fun KPropertyDecl.withCaseAccessorType(): KPropertyDecl =
    copy(type = type.copy(overridesPrimitiveGenericSupertypeMember = false))

/** The public and protected member functions of this class, with their synthesized overloads and aliases. */
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
internal fun KClassDecl.mapMemberFunctions(fullName: NonEmptyString, nested: Boolean): List<Scala3DefDef> = functions
    .asSequence()
    .filter { it.visibility.isInheritedByScalaSubclass }
    .filterNot { kind == KDeclKind.INTERFACE && it.refuseAnyValInterfaceDefault(fullName) }
    .flatMap { declared ->
        val function = declared.openIfMayOverride(this)
        var mapped = function.toScala3(
            fullName,
            jvmOwnerIsStatic = false,
            ownerIsValueClass = isValueClass,
            seqForwarded = false,
            memberOwner = when {
                kind == KDeclKind.INTERFACE -> MemberOwner.OTHER
                nested -> MemberOwner.NESTED_CLASS
                else -> MemberOwner.CLASS
            },
        )
        // The clause layout may treat a final function as open, which must not make it overridable.
        if (declared.isFinal && !declared.isAbstract) mapped = mapped.map { it.copy(isFinal = true) }
        if (function.hasRepeatedTwinIn(this, nested)) mapped.map { it.markedForRepeatedTwin() } else mapped
    }.toList()
    .resolveOperatorAliasCollisions(fullName)
    .resolveValueClassOverloadCollisions(fullName)
    .resolveDefaultOverloadCollisions(fullName)
