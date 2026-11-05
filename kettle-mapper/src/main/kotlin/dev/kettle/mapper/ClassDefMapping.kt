@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ClassKind
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3EnumRoot
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3PlainClass
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3ValueClassConstructor
import dev.kettle.model.scala3.Scala3ValueClassRoot
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.util.BreakContext
import dev.kettle.util.Name
import dev.kettle.util.assume
import dev.kettle.util.nn
import dev.kettle.util.nullable
import dev.kettle.util.reason
import dev.kettle.util.replace
import dev.kettle.util.substringAfterLast
import dev.kettle.util.success
import dev.kettle.util.toNonEmpty

/**
 * Why Kettle refuses this `inner class`, or null if it is the single-level case that's supported.
 * Ordered most-specific-first so the diagnostic names the real cause, never a generic "inner class"
 * message. Every branch here corresponds to a deliberately-deferred (v2+) inner-class shape, or to a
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
    val renames = mutableMapOf<Name, Name>()
    for ((name) in owner.typeParameters) {
        if (name in innerOwnNames) {
            var candidate = "${name}Outer"
            while (candidate in usedNames) {
                candidate += "0"
            }
            usedNames += candidate
            renames[name] = Name(candidate)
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

/** Declares the Kotlin companion's own class as a nested type plus a field-backed `val` of it, so
 *  `Owner.Companion` resolves in type AND value position; erases to the real `Owner$Companion`. The
 *  handle extends whatever the companion itself really extends (`Object` for the overwhelmingly common
 *  unnamed companion, but a companion explicitly declared `: Outer(...)` -- kotlinx-serialization's
 *  `Json.Default : Json(...)` -- really does extend the outer class at the real JVM level too, and the
 *  handle must mirror that so a direct member select like `Json.Default.configuration` resolves via
 *  ordinary inheritance instead of needing an explicit cast). Falls back to `Object`, unchanged, for
 *  any superclass this mapper can't represent as a type -- a handle's own supertype is never worth
 *  aborting the whole derivation over. */
internal fun Scala3ObjectDef.withCompanionHandle(
    pkg: Name?,
    ownerSimpleName: Name,
    companion: KClassDecl,
): Scala3ObjectDef {
    val name = Name(companion.simpleName.toString().substringAfterLast('.'))
    val owner = Scala3TypeRef(pkg, ownerSimpleName)
    val handle = Scala3TypeRef(null, name, owner = owner)
    return if (nestedClasses.any { it.simpleName == name } || values.any { it.name == name }) {
        this
    } else {
        val ownerPath = if (pkg == null) ownerSimpleName else "${pkg.replace('.', '/')}/$ownerSimpleName"
        val handleParent =
            companion.superClass?.takeIf { Scala3TypeMapping.unrepresentableReason(it) == null }?.toScala3()
                ?: Scala3TypeRef.OBJECT
        copy(
            nestedClasses = nestedClasses + Scala3ClassDef(
                pkg,
                name,
                classParent = handleParent,
                owner = owner,
            ),
            values = values + Scala3ValDef(
                name,
                handle,
                jvmOwnerInternalName = $$"$$ownerPath$$$name",
                jvmGetterName = null,
                jvmFieldName = name,
            ),
        )
    }
}

// Kotlin's `internal` visibility has no JVM-level representation for a TYPE itself (only member
// names are mangled), so an internal class/interface is always JVM-public bytecode and admissible
// the same way a Kotlin-public one is. An internal object/enum class is excluded here for the
// orthogonal NESTED_CLASS representability limit, handled separately.
private fun KClassDecl.isJvmPubliclyVisible(): Boolean = visibility == KVisibility.PUBLIC ||
    (visibility == KVisibility.INTERNAL && (kind == KDeclKind.CLASS || kind == KDeclKind.INTERFACE))

context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapTopLevelClass(pkg: Name?): List<MappedUnit> = nullable {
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
    val refusedInner = nestedDecls.filter { it.isInner && innerRefusalReason(this, it) != null }
    for (bad in refusedInner) {
        context(bad.location) {
            mapper.refuse(
                UnsupportedConstruct.INNER_CLASS,
                "inner class",
                bad.fullName,
                innerRefusalReason(this, bad)!!,
            )
        }
    }
    return nestedDecls - refusedInner.toSet()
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
    val sealedChildSimpleNames: Set<Name> = if (isSealed) {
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
            val qualifiedName = Name("$fullName.${bad.simpleName}")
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
    pkg: Name?,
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
                ).toString(),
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
 * Maps a Kotlin `enum class` to a Scala 3 enum root plus its companion. [EnumSynthesis] holds the
 * synthesis rules themselves and the exact member table they produce.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapEnumClass(pkg: Name?): MappedUnit? = nullable {
    context(location) {
        if (enumEntries.isEmpty()) {
            mapper.refuseAndAbort(UnsupportedConstruct.OTHER, "enum class", fullName, "has no entries")
        }
        val typeParams = typeParameters.map { it.toScala3(fullName, ownerIsClass = true).nn() }

        // An enum class is never a value class -- its own ctor param always erases.
        val mappedCtorParams = primaryConstructorParams.map { (name, type) ->
            val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(type)
            if (erased == null) {
                mapper.refuseAndAbortIfUnrepresentable(type, "enum class", fullName)
            }
            Scala3Param(name, erased ?: type.toScala3())
        }

        val mappedInterfaces = superInterfaces.map { ref ->
            mapper.refuseAndAbortIfUnrepresentable(ref, "enum class", fullName)
            ref.toScala3()
        }

        // An enum root's own methods get no module-class forwarder -- CASE_CLASS/ENUM already own real
        // runtime backing for the root class itself; jvmOwnerIsStatic is irrelevant here.
        val methods = functions
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .flatMap { it.toScala3(fullName, jvmOwnerIsStatic = false) }
            .toList()
            .resolveOperatorAliasCollisions(fullName)
            .resolveDefaultOverloadCollisions(fullName)

        val values = properties
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .mapNotNull { it.toScala3(fullName, jvmOwnerIsStatic = false, eraseValueClass = true) }
            .toList()

        val selfType = Scala3TypeRef(pkg, simpleName)
        val entryNames = enumEntries.map { it.name }

        // Every entry is a plain companion val, even one with a body override — the
        // anonymous-class body is dropped and reported, never silently mangled into a nested TYPEDEF.
        for ((name, hasBodyOverride) in enumEntries) {
            if (hasBodyOverride) {
                mapper.refuse(
                    UnsupportedConstruct.OTHER,
                    "enum entry",
                    Name("$fullName.$name"),
                    "its anonymous-class body is dropped; Scala 3 enum cases carry no per-entry members",
                )
            }
        }

        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = simpleName,
            typeParams = typeParams,
            classParent = Scala3TypeRef.OBJECT,
            traitParents = listOf(Scala3TypeRef.REFLECT_ENUM) + mappedInterfaces,
            methods = methods,
            values = values,
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
            ctorParams = mappedCtorParams,
            annotations = EnumSynthesis.childAnnotations(selfType, entryNames),
        )

        val companion = companion

        // The enum's companion is backed by ENUM runtime backing, not MODULE_FACADE -- same
        // "irrelevant" reasoning as decl.functions above.
        val companionMethods = companion
            ?.functions
            ?.asSequence()
            ?.filter { it.visibility == KVisibility.PUBLIC }
            ?.flatMap { it.toScala3(companion.fullName, jvmOwnerIsStatic = false) }
            ?.toList()
            ?.resolveOperatorAliasCollisions(companion.fullName)
            ?.let { context(companion.location) { it.resolveDefaultOverloadCollisions(companion.fullName) } }
            .orEmpty() + EnumSynthesis.companionMembers(selfType)

        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = simpleName,
            traitParents = [Scala3TypeRef.MIRROR_SUM],
            methods = companionMethods,
            enumCases = EnumSynthesis.enumCases(selfType, entryNames),
            typeAliases = [Scala3TypeAlias(Name("MirroredMonoType"), selfType)],
        )

        val unit = Scala3SourceUnit(
            packageName = pkg,
            rootName = simpleName,
            classDef = classDef,
            objectDef = objectDef,
        )
        MappedUnit(unit, kettleMustCreateRootClassFile = false)
    }
}

/**
 * Builds the companion for a data class: [CaseClassSynthesis.companionMembers] (`apply`/`unapply`) plus
 * the `Mirror.Product` surface ([CaseClassSynthesis.mirrorParent]/`mirrorTypeAlias`/`mirrorMembers`)
 * merged into the Kotlin companion's own mapped members if one exists, or a freshly synthesized
 * companion if it does not. A name collision (the user's own `apply`/`unapply`) means the user's
 * definition wins and a diagnostic is reported rather than emitting two members of the same name.
 *
 * For a GENERIC data class (e.g. Arrow's own `data class Some<out T>(val value: T)`), `apply`/
 * `unapply` are companion (object) members, so — unlike `copy` (a CLASS member, already correctly
 * resolving the class's own type parameter through [Scala3TreePickler]'s existing owner-qualified
 * chain) — they need to declare THEIR OWN type parameter(s) mirroring the class's, resolved through
 * the SAME method-type-parameter self-reference machinery already built and proved for that purpose
 * (`Scala3TreePickler.selfAwareTpt`); real Scala 3 companion `apply`/`unapply` for a generic case class
 * are themselves generic for exactly this reason (`def apply[T](value: T): Some[T]`). Declaration-site
 * variance does not apply to a method type parameter, so each is forced INVARIANT.
 *
 * The `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`) is deliberately NOT
 * synthesized for a generic data class: `MirroredMonoType`'s real TASTY shape for a generic type has
 * never been measured against real scalac (only the non-generic case, e.g. `Point`, has been), and
 * per this project's own ground-truth-measurement discipline this does not guess at an
 * unmeasured shape. A Mirror surface for data classes generally is already a deliberately
 * deferred (v2) requirement, so skipping it here for the generic case narrows an already-partial
 * feature rather than regressing something the Arrow support (which never mentions `derives`/`Mirror`)
 * needs.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mapDataClassCompanion(
    pkg: Name?,
    decl: KClassDecl,
    classDef: Scala3ClassDef,
    companion: KClassDecl?,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        val selfType = Scala3TypeRef(
            pkg,
            decl.simpleName,
            typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) },
        )
        val surface = caseClassCompanionSurface(selfType, classDef.ctorParams, classDef.typeParams)
        if (companion == null) {
            return Scala3ObjectDef(
                pkg,
                decl.simpleName,
                traitParents = surface.mirrorTraitParents,
                methods = surface.synthesized,
                typeAliases = surface.mirrorTypeAliases,
            )
        }
        val mapped = mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false).nn()
        return mergeSynthesizedIntoCompanion(
            mapped,
            surface.synthesized,
            "data class",
            decl.fullName,
            surface.mirrorTraitParents,
            surface.mirrorTypeAliases,
        ) { name -> "case-class $name" }
    }
}

/**
 * Builds the companion for a value class: a synthesized `apply(<underlying>: U): V` construction entry
 * point -- the ONLY construction path a derived value class's real ABI supports (its real `<init>` is
 * JVM-private; the real static `box-impl` allocator is what `apply` forwards to, patched in by
 * `kettle-tasty-emitter`'s `ValueClassRuntimeBacking` at emission time).
 *
 * Present only when [decl]'s primary constructor is public -- real, measured bytecode shows `box-impl`
 * stays public even for a `private`-constructor value class, so Kettle's own IR/metadata-level
 * visibility signal is the ONLY thing that can enforce this boundary. When not public, no `apply` is
 * synthesized and a located diagnostic is recorded, but the class itself still derives and ships --
 * only its construction path is refused.
 *
 * Merges into an existing Kotlin companion's own mapped members exactly like
 * [mapDataClassCompanion]'s own `apply`/`unapply` synthesis: a user's own colliding `apply` wins, with
 * a diagnostic, and this synthesized one is dropped.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mapValueClassCompanion(
    pkg: Name?,
    decl: KClassDecl,
    classDef: Scala3ClassDef,
    companion: KClassDecl?,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        val selfType = Scala3TypeRef(pkg, decl.simpleName)
        // kotlinc's box-impl takes the nested chain's root type, not the declared value-class param type.
        val underlying = classDef.ctorParams.singleOrNull()?.let { param ->
            decl.primaryConstructorParams
                .singleOrNull()
                ?.type
                ?.takeIf { it.isValueClass }
                ?.let(Scala3TypeMapping::tableStakesValueClassUnderlying)
                ?.let { root -> param.copy(type = root) }
                ?: param
        }
        val synthesized = if (underlying == null) {
            []
        } else if (decl.primaryConstructorVisibility == KVisibility.PUBLIC) {
            [
                Scala3DefDef(
                    name = Name("apply"),
                    returnType = selfType,
                    params = [Scala3Param(underlying.name, underlying.type)],
                    synthesis = Scala3ValueClassConstructor,
                ),
            ]
        } else {
            mapper.refuse(
                UnsupportedConstruct.VALUE_CLASS,
                "class",
                decl.fullName,
                "its primary constructor is not public; construction is refused even though the class " +
                    "itself is represented -- only a public-constructor @JvmInline value class can be " +
                    "constructed from Scala",
            )
            []
        }
        if (companion == null) {
            return ifOrNull(synthesized.isNotEmpty()) {
                Scala3ObjectDef(pkg, decl.simpleName, methods = synthesized)
            }
        }
        val mapped = mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false).nn()
        return mergeSynthesizedIntoCompanion(mapped, synthesized, "value class", decl.fullName) {
            "value-class construction entry point"
        }
    }
}

/**
 * Builds the companion for a NESTED case class (`Either.Left`, `Ior.Both`), mirroring
 * [mapDataClassCompanion]'s own `isGeneric` gating exactly: `apply`/`unapply` are always synthesized,
 * but the `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`) is synthesized
 * ONLY when [this@nestedCaseCompanion] has zero type parameters — `MirroredMonoType`'s real TASTY shape for a
 * generic type has never been measured against real scalac (only the non-generic case has been),
 * and every Arrow target actually needed (`Either.Left<A>`, `Either.Right<B>`, `Ior.Left<A>`,
 * `Ior.Right<B>`, `Ior.Both<A, B>`) has its own type parameter, so for this scope the Mirror
 * surface is skipped entirely rather than guessed at.
 */
internal fun Scala3ClassDef.nestedCaseCompanion(pkg: Name?): Scala3ObjectDef {
    val owner = requireNotNull(owner) {
        "$simpleName has no owner; Task 1's invariant was violated"
    }
    val selfType = Scala3TypeRef(
        null,
        simpleName,
        typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) },
        owner = owner,
    )
    val surface = caseClassCompanionSurface(selfType, ctorParams, typeParams)
    return Scala3ObjectDef(
        pkg,
        simpleName,
        traitParents = surface.mirrorTraitParents,
        methods = surface.synthesized,
        typeAliases = surface.mirrorTypeAliases,
    )
}

private data class CaseClassCompanionSurface(
    val synthesized: List<Scala3DefDef>,
    val mirrorTraitParents: List<Scala3TypeRef>,
    val mirrorTypeAliases: List<Scala3TypeAlias>,
)

/** The synthesized companion members of a case class, plus its Mirror.Product surface when it is not generic. */
private fun caseClassCompanionSurface(
    selfType: Scala3TypeRef,
    ctorParams: List<Scala3Param>,
    typeParams: List<Scala3TypeParam>,
): CaseClassCompanionSurface {
    val isGeneric = typeParams.isNotEmpty()
    val companionTypeParams = typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
    val synthesized = CaseClassSynthesis.companionMembers(
        selfType,
        ctorParams,
        companionTypeParams,
    ) + if (isGeneric) [] else CaseClassSynthesis.mirrorMembers(selfType)
    return CaseClassCompanionSurface(
        synthesized = synthesized,
        mirrorTraitParents = if (isGeneric) [] else [CaseClassSynthesis.mirrorParent()],
        mirrorTypeAliases = if (isGeneric) [] else [CaseClassSynthesis.mirrorTypeAlias(selfType)],
    )
}

/** Appends [synthesized] members to an existing companion, keeping the user's own member on a name collision and reporting it. */
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun mergeSynthesizedIntoCompanion(
    mapped: Scala3ObjectDef,
    synthesized: List<Scala3DefDef>,
    constructLabel: String,
    declFullName: Name,
    mirrorTraitParents: List<Scala3TypeRef> = [],
    mirrorTypeAliases: List<Scala3TypeAlias> = [],
    describeSkipped: (Name) -> String,
): Scala3ObjectDef {
    val existingNames = mapped.methods.map { it.name }.toSet()
    val toAppend = synthesized.filterNot { member ->
        val collision = member.name in existingNames
        if (collision) {
            mapper.refuse(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                constructLabel,
                declFullName,
                "its companion already declares '${member.name}'; Kettle's synthesized " +
                    "${describeSkipped(member.name)} was not emitted",
            )
        }
        collision
    }
    return mapped.copy(
        traitParents = mapped.traitParents + mirrorTraitParents,
        methods = mapped.methods + toAppend,
        typeAliases = mapped.typeAliases + mirrorTypeAliases,
    )
}

context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapClassDef(
    pkg: Name?,
    childIsEmittable: (KSealedSubclass) -> Boolean = { it.isTopLevel },
    nested: Boolean = false,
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
            .flatMap { it.toScala3(fullName, jvmOwnerIsStatic = false, ownerIsValueClass = isValueClass) }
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

        diagnoseSecondaryConstructors()

        // Data classes: synthesize the full Scala 3 case-class member set fresh from the
        // constructor parameters rather than relabelling Kotlin's own componentN/copy/equals/hashCode —
        // the two languages' shapes are different protocols, not
        // different spellings.
        val finalTraitParents =
            if (isData) {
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

        val sealedAnnotations = computeSealedAnnotations(isTrait, childIsEmittable)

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
    if (isValueClass && typeParameters.isNotEmpty() && fullName != Name("kotlin.Result")) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.VALUE_CLASS,
            "class",
            fullName,
            "declares its own type parameter(s); a generic @JvmInline value class's box/unbox ABI " +
                "is not yet representable",
        )
    }
}

private data class ClassParents(val classParent: Scala3TypeRef?, val traitParents: List<Scala3TypeRef>)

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
    val traitParents = if (isTrait) listOf(Scala3TypeRef.OBJECT) + mappedInterfaces else mappedInterfaces

    return ClassParents(classParent, traitParents)
}

private data class CtorParams(val mapped: List<Scala3Param>, val anyErased: Boolean)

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
private fun KClassDecl.synthesizeCtorDefaultOverloads(mappedCtorParams: List<Scala3Param>, nested: Boolean): List<Scala3DefDef> {
    val ctorOverloads = mutableListOf<Scala3DefDef>()
    if (!nested && primaryConstructorParams.any { it.hasDefault }) {
        val trailingDefaultRun = primaryConstructorParams.asReversed().takeWhile { it.hasDefault }.size
        // `isAbstract` stays at its default `false` here, deliberately --
        // constructors are structurally exempt from dotc's `Deferred` inference
        // (`!name.isConstructorName` in `TreeUnpickler.normalizeFlags`), and a probe that
        // wrote a placeholder rhs on EVERY DEFDEF unconditionally found real scalac accepted it at rung 3.
        val ctorTemplate = Scala3DefDef(
            name = CONSTRUCTOR_NAME,
            returnType = Scala3TypeRef.UNIT,
            typeParams = [],
            params = mappedCtorParams,
            hasParamClause = true,
            jvmOwnerIsStatic = false,
        )
        for (dropCount in 1..trailingDefaultRun) {
            val keepCount = mappedCtorParams.size - dropCount
            ctorOverloads += ctorTemplate.copy(
                params = mappedCtorParams.subList(0, keepCount).toList(),
                synthesis = Scala3DefaultForward(
                    droppedParams = mappedCtorParams.subList(keepCount, mappedCtorParams.size).toNonEmpty(),
                    mask = (keepCount until mappedCtorParams.size).sumOf { 1 shl it },
                ),
            )
        }
        // Every omittable subset of the non-trailing defaulted constructor parameters -- alone,
        // or combined with a trailing-suffix drop -- gets its own <init> overload, mirroring the
        // function/method path's identical subset enumeration above.
        val trailingRunStart = mappedCtorParams.size - trailingDefaultRun
        val nonTrailingDefaulted = (0 until trailingRunStart).filter { primaryConstructorParams[it].hasDefault }
        val suffixes = listOf(emptySet<Int>()) + (1..trailingDefaultRun).map { k ->
            (mappedCtorParams.size - k until mappedCtorParams.size).toSet()
        }
        for (dropped in defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)) {
            ctorOverloads += ctorTemplate.copy(
                params = mappedCtorParams.filterIndexed { i, _ -> i !in dropped },
                synthesis = Scala3DefaultForward(
                    droppedParams = dropped.sorted().map { mappedCtorParams[it] }.toNonEmpty(),
                    mask = dropped.sumOf { 1 shl it },
                ),
            )
        }
    }
    return if (ctorOverloads.isEmpty()) [] else ctorOverloads.resolveDefaultOverloadCollisions(fullName)
}

// A Kotlin secondary
// constructor is entirely invisible to Kettle's emitted model -- KClassDecl.secondaryConstructors
// exists ONLY so this diagnosis can happen; it is never turned into a Scala3DefDef anywhere. The
// refusal is scoped EXACTLY to a secondary constructor that carries a defaulted parameter -- one
// without defaults keeps today's silent, unrepresented behaviour unchanged (widening this would fire
// a new warning on every existing fixture/vendored Arrow declaration with an ordinary secondary
// constructor, turning kettleWarnings.isEmpty() red across the suite).
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.diagnoseSecondaryConstructors() {
    for ((params, location) in secondaryConstructors) {
        if (params.any { it.hasDefault }) {
            context(location) {
                mapper.refuse(
                    UnsupportedConstruct.DEFAULT_ARGUMENT,
                    "secondary constructor",
                    fullName,
                    "its defaulted parameters cannot be omitted from Scala: Kettle emits exactly one " +
                        "constructor per class and secondary constructors are not represented; call the " +
                        "primary constructor, or supply every parameter through a factory function",
                )
            }
        }
    }
}

private data class SealedAnnotations(val emitSealed: Boolean, val annotations: List<Scala3Annotation>)

// The child list comes from Kotlin's own whole-module frontend analysis
// (IrClass.sealedSubclasses, read by IrModuleExtractor) — Kettle runs no discovery pass
// of its own. Applied uniformly to a root and to an intermediate sealed node; there is
// deliberately no root detection here.
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun KClassDecl.computeSealedAnnotations(
    isTrait: Boolean,
    childIsEmittable: (KSealedSubclass) -> Boolean,
): SealedAnnotations {
    val sealedReason = ifOrNull(isSealed) {
        SealedHierarchySynthesis.unrepresentableReason(
            this,
            { sub -> sealedChildMappingFailureReason(sub) },
            childIsEmittable,
        )
    }

    if (sealedReason != null) {
        mapper.refuse(
            UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE,
            if (isTrait) "sealed interface" else "sealed class",
            fullName,
            sealedReason,
        )
    }
    val emitSealed = isSealed && sealedReason == null
    val annotations = if (emitSealed) SealedHierarchySynthesis.childAnnotations(sealedSubclasses) else []
    return SealedAnnotations(emitSealed, annotations)
}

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
 * The old `remaining.size <= 1` cap is gone — a type parameter with 2+ upper
 * bounds is now emitted as a Scala 3 intersection bound, not refused. The only real failure mode left
 * is an individually-unrepresentable bound, handled by the check below.
 */
internal val KTypeParam.isMappable: Boolean
    get() = !upperBounds.any { Scala3TypeMapping.unrepresentableReason(it) != null }

/**
 * [simpleName] is taken separately from [decl] so a companion can be renamed to its owner: the Kotlin
 * companion is named `Companion`, but measured TASTY companionship is same-package +
 * same-base-name + same-file with no link node, so the emitted object must carry the OWNER's name.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mapObjectDef(
    pkg: Name?,
    simpleName: Name,
    decl: KClassDecl,
    isSynthetic: Boolean,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        val mappedInterfaces = decl.superInterfaces.map { ref ->
            mapper.refuseAndAbortIfUnrepresentable(ref, "object", decl.fullName)
            ref.toScala3()
        }

        // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface.
        // Before this was handled it was silently dropped: every module class was parented to
        // java.lang.Object, so a `@Child` on the sealed class would have pointed at an object that is not
        // actually a subtype and real scalac would reject the hierarchy. Mirrors mapClassDef's own
        // superClass handling, including its diagnostic-and-bail behaviour.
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
                pkg == null -> simpleName.toString()
                else -> "${pkg.replace('.', '/')}/$simpleName"
            },
        )
    }
}
