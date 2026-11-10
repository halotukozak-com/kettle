package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.BreakContext
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.dot
import dev.kettle.util.nn
import dev.kettle.util.nullable
import dev.kettle.util.replace
import dev.kettle.util.substringAfterLast

/**
 * Why Kettle refuses this `inner class`, or null if it is the single-level case that's supported.
 * Ordered most-specific-first so the diagnostic names the real cause, never a generic "inner class"
 * message. Every branch here corresponds to a deliberately-deferred inner-class shape, or to a
 * hazard measured against real Scala 3 tooling.
 */
internal fun innerRefusalReason(owner: KClassDecl, inner: KClassDecl): String? = when {
    // Every isOuterGeneric inner class is promoted (promoteOuterTypeParams, called in
    // mapTopLevelClass BEFORE this refusal pass) before it ever reaches here, so this only guards the
    // structurally-impossible case where an isInner class's own outer-ctor-param-first invariant did
    // not hold -- mirrors mapClassDef's isValueClass backstop.
    inner.isOuterGeneric && inner.primaryConstructorParams.isEmpty() -> {
        "an inner class of a generic outer is missing its folded outer constructor parameter, so the " +
            "outer's captured type parameters could not be promoted onto its own declared list"
    }

    inner.isData -> {
        "an inner `data class` would expose the folded-in outer instance as a data component of the " +
            "synthesized copy/componentN/Mirror surface; not representable"
    }

    owner.isCompanion || owner.kind == KDeclKind.OBJECT -> {
        "an inner class declared inside a companion object or an `object` is not supported"
    }

    inner.nested.any { it.isInner } -> {
        "a multi-level nested inner class (Outer.Middle.Inner) is not supported; only single-level is"
    }

    else -> {
        null
    }
}

/**
 * Promotes [owner]'s own declared type parameters onto [inner]'s own declared `typeParameters` list, so
 * an inner class of a generic outer is constructible through the SAME class-level type-parameter
 * machinery every other class already uses. The folded outer constructor parameter (always
 * [KClassDecl.primaryConstructorParams]'s first entry for an `isInner` class) has its applied type
 * arguments rewritten to name the promoted parameters explicitly.
 *
 * Real kotlinc permits an inner class's own declared type parameter to shadow its outer's name
 * (measured ground truth, not assumed) -- a promoted name colliding with one of [inner]'s own is
 * renamed to a fresh name before being appended, with the rename threaded through the renamed
 * parameter's own upper bounds, any sibling promoted parameter's upper bounds, and the folded outer
 * constructor parameter's applied type arguments.
 */
internal fun promoteOuterTypeParams(owner: KClassDecl, inner: KClassDecl): KClassDecl {
    if (owner.typeParameters.isEmpty()) return inner

    val innerOwnNames = inner.typeParameters.map { it.name }.toSet()
    val usedNames = (innerOwnNames + owner.typeParameters.map { it.name }).map { it.toString() }.toMutableSet()
    val renames = mutableMapOf<NonEmptyString, NonEmptyString>()
    for ((name) in owner.typeParameters) {
        if (name in innerOwnNames) {
            var candidate = "${name}Outer"
            while (candidate in usedNames) {
                candidate += "0"
            }
            usedNames += candidate
            renames[name] = NES(candidate)
        }
    }

    fun KTypeRef.renamed(): KTypeRef {
        val self =
            if (isTypeParameterRef && simpleName in renames) copy(simpleName = renames.getValue(simpleName)) else this
        return self.copy(typeArguments = self.typeArguments.map { it.renamed() })
    }

    val promoted = owner.typeParameters.map { param ->
        param.copy(
            name = renames[param.name] ?: param.name,
            upperBounds = param.upperBounds.map { it.renamed() },
        )
    }

    val outerParam = inner.primaryConstructorParams.first()
    val rewrittenOuterParam = outerParam.copy(
        type = outerParam.type.copy(typeArguments = promoted.map { KTypeRef.typeParameter(it.name) }),
    )

    return inner.copy(
        typeParameters = promoted + inner.typeParameters,
        primaryConstructorParams = listOf(rewrittenOuterParam) + inner.primaryConstructorParams.drop(1),
    )
}

// Kotlin's `internal` visibility has no JVM-level representation for a TYPE itself (only member
// names are mangled), so an internal class/interface is always JVM-public bytecode and admissible
// the same way a Kotlin-public one is. An internal object/enum class is excluded here for the
// orthogonal NESTED_CLASS representability limit, handled separately.
private fun KClassDecl.isJvmPubliclyVisible(): Boolean = visibility == KVisibility.PUBLIC ||
    (visibility == KVisibility.INTERNAL && (kind == KDeclKind.CLASS || kind == KDeclKind.INTERFACE))

context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapTopLevelClass(pkg: NonEmptyString?): List<MappedUnit> = nullable {
    when (kind) {
        KDeclKind.OBJECT -> {
            val objectDef = mapObjectDef(pkg, simpleName, this, isSynthetic = false).nn()
            val unit = Scala3SourceUnit(packageName = pkg, rootName = simpleName, objectDef = objectDef)
            [MappedUnit(unit, kettleMustCreateRootClassFile = false)]
        }

        KDeclKind.CLASS, KDeclKind.INTERFACE -> {
            // A nested (non-`inner`) public class/interface becomes a member of the OUTER's
            // companion object (Scala3ObjectDef.nestedClasses), following the companion-object-member
            // model -- never a class-body-nested Scala3ClassDef. Computed
            // BEFORE mapClassDef(decl) so a sealed decl's own childIsEmittable predicate (below) can see
            // which nested children actually mapped. A nested OBJECT/ENUM_CLASS stays out of
            // scope here and is refused as NESTED_CLASS.
            val emittableNested = emittableNestedDecls()
            val nestedSealedChildObjects = sealedChildObjects(emittableNested)
            val mapped = buildCompanionObjectDef(pkg, emittableNested, nestedSealedChildObjects)
            val unit = Scala3SourceUnit(
                packageName = pkg,
                rootName = simpleName,
                classDef = mapped.classDef,
                objectDef = mapped.objectDef,
            )
            [MappedUnit(unit, kettleMustCreateRootClassFile = false)]
        }

        // A Kotlin enum class maps to a Scala 3 enum root (ENUM/SEALED/ABSTRACT, one @Child
        // per case) plus a companion carrying the case vals and Mirror.Sum scaffolding, synthesized by
        // EnumSynthesis exactly as CaseClassSynthesis does for data classes.
        KDeclKind.ENUM_CLASS -> {
            listOfNotNull(this.mapEnumClass(pkg))
        }
    }
}.orEmpty()

/** The nested declarations this class can host in its companion, after refusing unsupported inner classes. */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.emittableNestedDecls(): List<KClassDecl> {
    val nestedDecls = nested
        .asSequence()
        .filterNot { it.isCompanion }
        .filter { it.isJvmPubliclyVisible() }
        // An inner class of a generic outer is promoted here, BEFORE the refusal pass below --
        // the outer's own type parameters become genuinely the inner's own, so a promoted
        // class never reaches `mapper.refuse`.
        .map { if (it.isInner && it.isOuterGeneric) promoteOuterTypeParams(this, it) else it }
        .toList()
    // An `inner class` is routed through the SAME companion-hosted
    // nested-class mechanism as a static nested class — with its outer instance
    // folded into primaryConstructorParams as a leading value parameter by IrModuleExtractor
    // ("Option B"). That is deliberately NOT Scala's own path-dependent
    // `outer.Inner` model (Option A needs SELECTtpt, a node this pickler has never written);
    // it is an honest, documented partial. This branch must be evaluated BEFORE `nestedDecls`
    // is consumed below, so a refused sub-case never reaches the routing that would emit it —
    // and it must never alter the non-`inner` path, whose TASTY triple
    // (TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)) is frozen by
    // ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS and carries Arrow's Either.Left /
    // Ior.Both. The extractor cannot mapper.refuse anything itself (the UnsupportedFeature registry is
    // populated exclusively by `mapper.refuse` here), so it threads flags through instead — the same
    // pattern mapTypeAlias uses for a generic alias.
    val refusedInner = nestedDecls
        .filter { it.isInner }
        .mapNotNull { inner -> innerRefusalReason(this, inner)?.let { inner to it } }
    for ([bad, reason] in refusedInner) {
        context(bad.location) {
            mapper.refuse(
                UnsupportedConstruct.INNER_CLASS,
                "inner class",
                bad.fullName,
                reason,
            )
        }
    }
    return nestedDecls - refusedInner.map { it.first }.toSet()
}

// The general "a nested object is not representable" exclusion is narrowed by
// EXACTLY ONE case -- a nested `object`/`data object` that is a SEALED-HIERARCHY CHILD of the class it is
// declared in. Routed through the same companion-hosted mechanism already used for nested `data
// class` children, so `sealed class BodyMode { data object Memory }` (http4k's real shape) stays sealed +
// exhaustive instead of degrading to an ordinary open type with no @Child annotations. Every OTHER nested
// object -- non-sealed owner, not a declared subclass, or a nested enum class -- keeps the pre-existing
// refusal and its pre-existing message.
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.sealedChildObjects(emittableNested: List<KClassDecl>): List<KClassDecl> {
    val sealedChildSimpleNames: Set<NonEmptyString> = if (isSealed) {
        sealedSubclasses
            .asSequence()
            .map { it.type.simpleName.substringAfterLast('.') }
            .toSet()
    } else {
        []
    }
    val nestedSealedChildObjects = emittableNested.filter {
        it.kind == KDeclKind.OBJECT && !it.isCompanion && it.simpleName in sealedChildSimpleNames
    }
    for (bad in emittableNested) {
        if ((bad.kind == KDeclKind.OBJECT || bad.kind == KDeclKind.ENUM_CLASS) &&
            bad !in nestedSealedChildObjects
        ) {
            // `bad.fullName` is bare (a nested KClassDecl's own packageName/simpleName never
            // carry the outer class's segment) -- the outer-qualified form is built here once
            // and used both for the refusal's own declarationName and as the registry key
            // below, so a referencing KTypeRef's dottedName (which IS already outer-qualified)
            // can match it directly.
            val qualifiedName = fullName dot bad.simpleName
            mapper.refusedNestedTypeNames += qualifiedName
            context(bad.location) {
                val kindLabel = if (bad.kind == KDeclKind.OBJECT) "object" else "enum class"
                mapper.refuse(
                    UnsupportedConstruct.NESTED_CLASS,
                    kindLabel,
                    qualifiedName,
                    "a Kotlin $kindLabel nested in a class body is not representable; only a nested " +
                        "(non-inner) class/interface is, via the outer's companion object",
                )
            }
        }
    }
    return nestedSealedChildObjects
}

private data class ClassWithCompanion(val classDef: Scala3ClassDef, val objectDef: Scala3ObjectDef?)

/**
 * Maps the class with its nested declarations hosted in its companion; nested children map first so the
 * class's sealed check sees which ones mapped.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.buildCompanionObjectDef(
    pkg: NonEmptyString?,
    emittableNested: List<KClassDecl>,
    nestedSealedChildObjects: List<KClassDecl>,
): ClassWithCompanion {
    val nestedClasses = emittableNested
        .asSequence()
        .filter { it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE }
        .mapNotNull { it.mapClassDef(pkg, nested = true) }
        .map { it.copy(owner = Scala3TypeRef(pkg, simpleName)) }
        .toList()
    val nestedObjects = nestedClasses.filter { it.isCase }.map { it.nestedCaseCompanion(pkg) }
    // Each nested sealed-child object is mapped through the EXISTING mapObjectDef -- never
    // mapDataClassCompanion/CaseClassSynthesis, so no apply/unapply/copy/componentN is ever synthesised for
    // it (a Kotlin `data object` has none of them by design). `mapObjectDef` computes `jvmFacadeInternalName`
    // as `<pkg>/<simpleName>`, which is wrong for a nested object (the real Kotlin class is
    // `<pkg>/<Owner>$<Case>`) -- fixed at the call site with the same `$`-joining
    // `JvmErasure.internalNameOf` performs for a nested Scala3TypeRef. A null result (an
    // unrepresentable super-interface, say) is simply left out of the emittable set, so
    // `childIsEmittable` below correctly returns false and the hierarchy degrades gracefully --
    // SealedHierarchySynthesis' entire reason to exist.
    val nestedSealedChildMapped = nestedSealedChildObjects.mapNotNull { childDecl ->
        mapObjectDef(pkg, childDecl.simpleName, childDecl, isSynthetic = false)?.let { mapped ->
            val ownerRef = Scala3TypeRef(pkg, simpleName)
            mapped.copy(
                jvmFacadeInternalName = JvmErasure.internalNameOf(
                    Scala3TypeRef(null, childDecl.simpleName, owner = ownerRef),
                ),
            )
        }
    }
    val nestedSimpleNames = nestedClasses.map { it.simpleName.toString() }.toSet()
    val nestedSealedChildNames = nestedSealedChildMapped.map { it.simpleName.toString() }.toSet()
    val childIsEmittable: (KSealedSubclass) -> Boolean = { sub ->
        val prefix = "$simpleName."
        val bareName = sub.type.simpleName.removePrefix(prefix)
        sub.isTopLevel ||
            (
                sub.type.simpleName
                    .startsWith(prefix) &&
                    (bareName in nestedSimpleNames || bareName in nestedSealedChildNames)
                )
    }

    val classDef = mapClassDef(pkg, childIsEmittable).nn()
    val companion = companion
    var objectDef = when {
        isData -> mapDataClassCompanion(pkg, this, classDef, companion).nn()
        isValueClass -> mapValueClassCompanion(pkg, this, classDef, companion)
        companion != null -> mapObjectDef(pkg, simpleName, companion, isSynthetic = false).nn()
        else -> null
    }
    if (nestedClasses.isNotEmpty() || nestedSealedChildMapped.isNotEmpty()) {
        // A plain `sealed class` with no Kotlin companion at all still needs somewhere to host
        // its nested children -- synthesize an empty-but-real companion rather than dropping
        // them; Arrow's own Either/Ior happen to declare a companion, so this path exists for
        // the general case, not for Arrow specifically. http4k's own `BodyMode` shape
        // has NO nested classes at all, only nested sealed-child objects, so this condition must
        // fire on nestedSealedChildMapped alone too.
        objectDef = (objectDef ?: Scala3ObjectDef(pkg, simpleName)).copy(
            nestedClasses = nestedClasses,
            nestedObjects = nestedObjects + nestedSealedChildMapped,
        )
    }
    if (companion != null) {
        objectDef = objectDef?.withCompanionHandle(pkg, simpleName, companion)
    }
    return ClassWithCompanion(classDef, objectDef)
}

/**
 * [simpleName] is taken separately from [decl] so a companion can be renamed to its owner: the Kotlin
 * companion is named `Companion`, but measured TASTY companionship is same-package +
 * same-base-name + same-file with no link node, so the emitted object must carry the OWNER's name.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mapObjectDef(
    pkg: NonEmptyString?,
    simpleName: NonEmptyString,
    decl: KClassDecl,
    isSynthetic: Boolean,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        val mappedInterfaces = decl.superInterfaces.map { ref ->
            mapper.refuseAndAbortIfUnrepresentable(ref, "object", decl.fullName)
            ref.toScala3()
        }

        // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface,
        // so its superClass becomes the module class's parent; parenting it to java.lang.Object instead
        // would leave the sealed class's `@Child` pointing at a non-subtype, which real scalac rejects.
        // Mirrors mapClassDef's own superClass handling, including its diagnostic-and-bail behaviour.
        val superRef = decl.superClass
        val classParent: Scala3TypeRef = if (superRef == null) {
            Scala3TypeRef.OBJECT
        } else {
            mapper.refuseAndAbortIfUnrepresentable(superRef, "object", decl.fullName)
            superRef.toScala3()
        }

        // A plain Kotlin object's own methods are usually JVM INSTANCE methods on the object's own
        // class, reached through its INSTANCE field -- ModuleFacadeRuntimeBacking's forwarder must then
        // GETSTATIC INSTANCE; INVOKEVIRTUAL, never INVOKESTATIC. A `@JvmStatic` member (function or
        // property getter) is the real exception: it compiles with zero instance-dispatchable twin, so
        // its forwarder must INVOKESTATIC with no receiver at all. Both cases thread through the real,
        // per-declaration fact (`hasDispatchableTwin`/`jvmGetterIsStatic`) instead of a hardcoded value.
        val methods = decl.functions
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .flatMap { it.toScala3(decl.fullName, jvmOwnerIsStatic = !it.hasDispatchableTwin) }
            .toList()
            .resolveOperatorAliasCollisions(decl.fullName)
            .resolveDefaultOverloadCollisions(decl.fullName)

        val values = decl.properties
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .mapNotNull { it.toScala3(decl.fullName, jvmOwnerIsStatic = it.jvmGetterIsStatic) }
            .toList()

        return Scala3ObjectDef(
            packageName = pkg,
            simpleName = simpleName,
            classParent = classParent,
            traitParents = mappedInterfaces,
            methods = methods,
            values = values,
            isSynthetic = isSynthetic,
            // Only a PLAIN top-level object's own class carries jvmFacadeInternalName here -- a companion's
            // real JVM host (e.g. `Widget$Companion`) is a different, unmeasured shape this plan's scope
            // does not cover; leaving it null means ModuleFacadeRuntimeBacking safely SKIPS a companion
            // member rather than guessing a host that is not actually correct.
            jvmFacadeInternalName = when {
                decl.isCompanion -> null
                pkg == null -> simpleName
                else -> NES("${pkg.replace('.', '/')}/$simpleName")
            },
        )
    }
}
