@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3EnumRoot
import halotukozak.kettle.model.scala3.Scala3KotlinCompanion
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3PlainClass
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValueClassConstructor
import halotukozak.kettle.model.scala3.Scala3Variance
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable

/** Declares the Kotlin companion's own class as a nested type plus a field-backed `val` of it, so
 *  `Owner.Companion` resolves in type AND value position; erases to the real `Owner$Companion`. The
 *  handle extends whatever the companion itself really extends (`Object` for the overwhelmingly common
 *  unnamed companion, but a companion explicitly declared `: Outer(...)` -- kotlinx-serialization's
 *  `Json.Default : Json(...)` -- really does extend the outer class at the real JVM level too, and the
 *  handle must mirror that so a direct member select like `Json.Default.configuration` resolves via
 *  ordinary inheritance instead of needing an explicit cast). Falls back to `Object`, unchanged, for
 *  any superclass this mapper can't represent as a type -- a handle's own supertype is never worth
 *  aborting the whole derivation over. */
context(mapper: KotlinToScala3Mapper)
internal fun Scala3ObjectDef.withCompanionHandle(
    pkg: NonEmptyString?,
    ownerSimpleName: NonEmptyString,
    companion: KClassDecl,
): Scala3ObjectDef = withCompanionHandle(pkg, Scala3TypeRef.inPackage(pkg, ownerSimpleName), companion)

/**
 * [withCompanionHandle] for an owner that may itself be nested: the handle erases to `<owner>$Companion`. With
 * [carriesInstanceMembers] the handle also declares the companion's instance members, which the real class has, so
 * `Owner.Companion.member` resolves; a static or field-backed member stays on the owner. A class declared in the
 * Kotlin companion is also a member of the handle, as an alias of the `<Companion>$<Name>` class the owner hosts, so
 * `Owner.Companion.Row` resolves next to `Owner.Row`.
 */
context(mapper: KotlinToScala3Mapper)
internal fun Scala3ObjectDef.withCompanionHandle(
    pkg: NonEmptyString?,
    owner: Scala3TypeRef,
    companion: KClassDecl,
    carriesInstanceMembers: Boolean = false,
): Scala3ObjectDef {
    val name = NES(companion.simpleName.toString().substringAfterLast('.'))
    val handle = Scala3TypeRef(null, name, owner = owner)
    return if (nestedClasses.any { it.simpleName == name } || values.any { it.name == name }) {
        this
    } else {
        val ownerPath = JvmErasure.internalNameOf(owner)
        val handleParent =
            companion.superClass?.takeIf { Scala3TypeMapping.unrepresentableReason(it) == null }?.toScala3()
                ?: Scala3TypeRef.OBJECT
        copy(
            nestedClasses = nestedClasses + Scala3ClassDef(
                pkg,
                name,
                classParent = handleParent,
                traitParents = companion.superInterfaces
                    .filter { Scala3TypeMapping.unrepresentableReason(it) == null }
                    .map { it.toScala3() },
                owner = owner,
                kind = if (carriesInstanceMembers) Scala3KotlinCompanion else Scala3PlainClass,
                methods = if (carriesInstanceMembers) methods.filterNot { it.jvmOwnerIsStatic } else [],
                values = if (carriesInstanceMembers) {
                    this.values.filterNot { it.jvmOwnerIsStatic || it.jvmFieldName != null }
                } else {
                    []
                },
                isAbstract = carriesInstanceMembers,
                typeAliases = typeAliases.filter { it.target.simpleName.startsWith("$name$") },
            ),
            values = values + Scala3ValDef(
                name,
                handle,
                jvmOwnerInternalName = JvmInternalName($$"$$ownerPath$$$name"),
                jvmGetterName = null,
                jvmFieldName = name,
            ),
        )
    }
}

/**
 * Maps a Kotlin `enum class` to a Scala 3 enum root plus its companion. [EnumSynthesis] holds the
 * synthesis rules themselves and the exact member table they produce.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapEnumClass(pkg: NonEmptyString?): MappedUnit? = nullable {
    val enumDecls = mapEnumDecls(pkg, owner = null).nn()
    val unit = Scala3ClassAndObjectUnit(
        packageName = pkg,
        rootName = simpleName,
        classDef = enumDecls.classDef,
        objectDef = enumDecls.objectDef,
    )
    MappedUnit(unit, kettleMustCreateRootClassFile = false)
}

internal class EnumDecls(val classDef: Scala3ClassDef, val objectDef: Scala3ObjectDef)

/**
 * The enum root and its companion. [owner] is the outer class's companion reference when the enum is
 * declared inside a class body; the entries and member types then name the enum owner-qualified.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapEnumDecls(pkg: NonEmptyString?, owner: Scala3TypeRef?): EnumDecls? = nullable {
    context(location) {
        val typeParams = typeParameters.map { it.toScala3(fullName, ownerIsClass = true).nn() }

        // An enum class is never a value class -- its own ctor param always erases.
        val mappedCtorParams = primaryConstructorParams.map { (name, type) ->
            val erased = type.erasedValueClassReference()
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
            .flatMap { it.toEnumMemberDefs(fullName) }
            .toList()
            .resolveOperatorAliasCollisions(fullName)
            .resolveValueClassOverloadCollisions(fullName)
            .resolveDefaultOverloadCollisions(fullName)

        val values = properties
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .mapNotNull { it.toScala3(fullName, jvmOwnerIsStatic = false, eraseValueClass = true) }
            .toList()

        val selfType = if (owner ==
            null
        ) {
            Scala3TypeRef.inPackage(pkg, simpleName)
        } else {
            Scala3TypeRef(null, simpleName, owner = owner)
        }
        // Every entry maps to a plain companion val. An entry body adds nothing Scala can name: members
        // declared only there are unreachable without reflection and overrides dispatch through the real class.
        val entryNames = enumEntries.map { it.name }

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
            owner = owner,
        )

        val companion = companion

        // The enum's companion is backed by ENUM runtime backing, not MODULE_FACADE -- same
        // "irrelevant" reasoning as decl.functions above.
        val companionMethods = companion
            ?.functions
            ?.asSequence()
            ?.filter { it.visibility == KVisibility.PUBLIC }
            ?.flatMap { it.toEnumMemberDefs(companion.fullName) }
            ?.toList()
            ?.resolveOperatorAliasCollisions(companion.fullName)
            ?.let {
                context(companion.location) {
                    it
                        .resolveValueClassOverloadCollisions(companion.fullName)
                        .resolveDefaultOverloadCollisions(companion.fullName)
                }
            }.orEmpty() + EnumSynthesis.companionMembers(selfType)

        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = simpleName,
            traitParents = [Scala3TypeRef.MIRROR_SUM],
            methods = companionMethods,
            enumCases = EnumSynthesis.enumCases(selfType, entryNames),
            typeAliases = [Scala3TypeAlias(NES("MirroredMonoType"), selfType)],
        )

        EnumDecls(classDef, withHostedDeclarations(objectDef, pkg, selfType))
    }
}

context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.toEnumMemberDefs(ownerFullName: NonEmptyString): List<Scala3DefDef> =
    toScala3(ownerFullName, jvmOwnerIsStatic = false, seqForwarded = false, memberOwner = MemberOwner.ENUM)

/**
 * Builds the companion for a data class: [CaseClassSynthesis.companionMembers] (`apply`/`unapply`) plus
 * the `Mirror.Product` surface ([CaseClassSynthesis.mirrorParent]/`mirrorTypeAlias`/`mirrorMembers`)
 * merged into the Kotlin companion's own mapped members if one exists, or a freshly synthesized
 * companion if it does not. A name collision (the user's own `apply`/`unapply`) means the user's
 * definition wins and a diagnostic is reported rather than emitting two members of the same name.
 *
 * For a GENERIC data class (e.g. Arrow's own `data class Some<out T>(val value: T)`), `apply`/
 * `unapply` are companion (object) members, so — unlike `copy` (a CLASS member, already correctly
 * resolving the class's own type parameter through `Scala3TreePickler`'s existing owner-qualified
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
    pkg: NonEmptyString?,
    decl: KClassDecl,
    classDef: Scala3ClassDef,
    companion: KClassDecl?,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        val selfType = Scala3TypeRef.inPackage(
            pkg,
            decl.simpleName,
            typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) },
        )
        val surface = caseClassCompanionSurface(selfType, classDef.ctorParams, classDef.typeParams, classDef.methods)
        if (companion == null) {
            Scala3ObjectDef(
                pkg,
                decl.simpleName,
                traitParents = surface.mirrorTraitParents,
                methods = surface.synthesized,
                typeAliases = surface.mirrorTypeAliases,
            )
        } else {
            mergeSynthesizedIntoCompanion(
                mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false).nn(),
                surface.synthesized,
                "data class",
                decl.fullName,
                surface.mirrorTraitParents,
                surface.mirrorTypeAliases,
                distinctSignaturesCoexist = true,
            ) { name -> "case-class $name" }
        }
    }
}

/**
 * Builds the companion for a value class: a synthesized `apply(<underlying>: U): V` construction entry
 * point -- the ONLY construction path a derived value class's real ABI supports (its real `<init>` is
 * JVM-private; the real static `box-impl` allocator is what `apply` forwards to, patched in by
 * `kettle-tasty-emitter`'s `ValueClassRuntimeBacking` at emission time).
 *
 * Present when [decl]'s primary constructor is public, or `internal` in a named package -- real, measured
 * bytecode shows `box-impl` stays public even for a `private`-constructor value class, so Kettle's own
 * IR/metadata-level visibility signal is the ONLY thing that can enforce this boundary. An `internal`
 * constructor yields a `private[<package>] apply`: Scala has no module-level visibility, so the package is
 * the nearest boundary (a Scala caller in another package of the same Kotlin module is rejected, a caller in
 * a sub-package of the declaring package is accepted). For any other visibility no `apply` is synthesized and
 * a located diagnostic is recorded, but the class itself still derives and ships -- only its construction
 * path is refused.
 *
 * Merges into an existing Kotlin companion's own mapped members exactly like
 * [mapDataClassCompanion]'s own `apply`/`unapply` synthesis: a user's own `apply` with the same erased
 * parameters wins, with a diagnostic, and this synthesized one is dropped; a distinct signature coexists.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mapValueClassCompanion(
    pkg: NonEmptyString?,
    decl: KClassDecl,
    classDef: Scala3ClassDef,
    companion: KClassDecl?,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        // A generic value class's `apply` is generic over the class's own type parameters: kotlinc's box-impl and
        // constructor-impl erase them uniformly to the bound, so the factory is a plain generic forwarder.
        val selfType = if (classDef.isAnyValClass) {
            Scala3TypeRef.TopLevel(
                checkNotNull(pkg) { "${decl.fullName} is an AnyVal class without a package" },
                decl.simpleName,
                valueErasure = classDef.ctorParams.single().type,
            )
        } else {
            Scala3TypeRef.inPackage(
                pkg,
                decl.simpleName,
                typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) },
            )
        }
        // kotlinc's box-impl takes the nested chain's root type, not the declared value-class param type.
        val underlying = classDef.ctorParams.singleOrNull()?.let { param ->
            val rootType = decl.primaryConstructorParams
                .singleOrNull()
                ?.type
                ?.takeIf { it.isValueClass }
                ?.let(Scala3TypeMapping::tableStakesValueClassUnderlying)
            if (rootType == null) param else param.copy(type = rootType)
        }
        val synthesized = if (underlying == null) {
            []
        } else if (decl.primaryConstructorVisibility == KVisibility.PUBLIC ||
            (decl.primaryConstructorVisibility == KVisibility.INTERNAL && pkg != null)
        ) {
            [
                Scala3DefDef(
                    name = ScalaRuntimeMemberNames.APPLY,
                    returnType = selfType,
                    typeParams = classDef.typeParams,
                    params = [Scala3Param(underlying.name, underlying.type)],
                    synthesis = Scala3ValueClassConstructor,
                    privateWithin = pkg.takeIf { decl.primaryConstructorVisibility == KVisibility.INTERNAL },
                ),
            ]
        } else {
            // A private constructor is no gap: Kotlin offers no construction to its callers either.
            if (decl.primaryConstructorVisibility == KVisibility.INTERNAL) {
                mapper.refuse(
                    UnsupportedConstruct.VALUE_CLASS,
                    "class",
                    decl.fullName,
                    "its primary constructor is internal and the class is in the empty package, so Scala has " +
                        "no package to scope the construction entry point to",
                )
            }
            []
        }
        val withSecondary = synthesized + decl.secondaryConstructorFactories(pkg)
        if (companion == null) {
            ifOrNull(withSecondary.isNotEmpty() || (classDef.isAnyValClass && classDef.methods.isNotEmpty())) {
                Scala3ObjectDef(pkg, decl.simpleName, methods = withSecondary)
            }
        } else {
            val mapped = mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false).nn()
            mergeSynthesizedIntoCompanion(
                mapped,
                withSecondary,
                "value class",
                decl.fullName,
                distinctSignaturesCoexist = true,
            ) { "value-class construction entry point" }
        }
    }
}

/**
 * One companion `apply` per public secondary constructor of a non-generic value class, with its omitted-default
 * overloads: kotlinc compiles such a constructor to the static `constructor-impl` (name-mangled when a parameter is
 * itself a value class) of the root class, which returns the underlying value that the factory boxes. The
 * constructor is mapped as the function it compiles to, then re-homed as `apply` the way a same-named top-level
 * factory is.
 */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.secondaryConstructorFactories(pkg: NonEmptyString?): List<Scala3DefDef> {
    val underlying = primaryConstructorParams.singleOrNull()?.type
    if (underlying == null || typeParameters.isNotEmpty()) return []
    val self = KTypeRef(
        pkg,
        simpleName,
        isValueClass = true,
        valueClassUnderlying = underlying,
        inEmptyPackage = pkg == null,
    )
    val root = if (pkg == null) {
        JvmInternalName(simpleName.toString())
    } else {
        JvmInternalName("${pkg.toString().replace('.', '/')}/$simpleName")
    }
    val factories = secondaryConstructors
        .filter { it.visibility == KVisibility.PUBLIC }
        .flatMap { secondary ->
            context(secondary.location) {
                KFunctionDecl(
                    name = simpleName,
                    returnType = self,
                    valueParameters = secondary.params,
                    location = secondary.location,
                ).toScala3(fullName)
            }.map {
                it.copy(
                    name = ScalaRuntimeMemberNames.APPLY,
                    jvmMethodName = JvmNames.CONSTRUCTOR_IMPL,
                    hostSourceName = ifOrNull(it.valueClassMangledHost) { JvmNames.CONSTRUCTOR_IMPL },
                    jvmOwnerInternalName = root,
                    jvmOwnerIsStatic = true,
                )
            }
        }
    return context(location) { factories.resolveDefaultOverloadCollisions(fullName) }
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
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
internal fun Scala3ClassDef.nestedCaseCompanion(pkg: NonEmptyString?, existing: Scala3ObjectDef?): Scala3ObjectDef {
    val owner =
        // a nested case companion is only synthesized for a class that has an owner
        @Suppress("ForbiddenMethodCall")
        requireNotNull(owner) {
            "$simpleName has no owner; Task 1's invariant was violated"
        }
    val selfType = Scala3TypeRef(
        null,
        simpleName,
        typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) },
        owner = owner,
    )
    val surface = caseClassCompanionSurface(selfType, ctorParams, typeParams)
    return if (existing == null) {
        Scala3ObjectDef(
            pkg,
            simpleName,
            traitParents = surface.mirrorTraitParents,
            methods = surface.synthesized,
            typeAliases = surface.mirrorTypeAliases,
        )
    } else {
        mergeSynthesizedIntoCompanion(
            existing,
            surface.synthesized,
            "data class",
            selfType.dottedName,
            surface.mirrorTraitParents,
            surface.mirrorTypeAliases,
            distinctSignaturesCoexist = true,
        ) { name -> "case-class $name" }
    }
}

private class CaseClassCompanionSurface(
    val synthesized: List<Scala3DefDef>,
    val mirrorTraitParents: List<Scala3TypeRef>,
    val mirrorTypeAliases: List<Scala3TypeAlias>,
)

/** The synthesized companion members of a case class, plus its Mirror.Product surface when it is not generic. */
private fun caseClassCompanionSurface(
    selfType: Scala3TypeRef,
    ctorParams: List<Scala3Param>,
    typeParams: List<Scala3TypeParam>,
    ctorOverloads: List<Scala3DefDef> = [],
): CaseClassCompanionSurface {
    val isGeneric = typeParams.isNotEmpty()
    val companionTypeParams = typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
    val synthesized = CaseClassSynthesis.companionMembers(
        selfType,
        ctorParams,
        companionTypeParams,
    ) + CaseClassSynthesis.reducedApplies(selfType, ctorParams, companionTypeParams, ctorOverloads) +
        if (isGeneric) [] else CaseClassSynthesis.mirrorMembers(selfType)
    return CaseClassCompanionSurface(
        synthesized = synthesized,
        mirrorTraitParents = if (isGeneric) [] else [CaseClassSynthesis.mirrorParent()],
        mirrorTypeAliases = if (isGeneric) [] else [CaseClassSynthesis.mirrorTypeAlias(selfType)],
    )
}

/**
 * Appends [synthesized] members to an existing companion, keeping the user's own member on a collision and reporting
 * it. With [distinctSignaturesCoexist] a collision is the same name and erased parameters, so distinct overloads
 * coexist; otherwise any same-named member collides.
 */
context(mapper: KotlinToScala3Mapper, _: KSourceLocation)
private fun mergeSynthesizedIntoCompanion(
    mapped: Scala3ObjectDef,
    synthesized: List<Scala3DefDef>,
    constructLabel: String,
    declFullName: NonEmptyString,
    mirrorTraitParents: List<Scala3TypeRef> = [],
    mirrorTypeAliases: List<Scala3TypeAlias> = [],
    distinctSignaturesCoexist: Boolean = false,
    describeSkipped: (NonEmptyString) -> String,
): Scala3ObjectDef {
    val existingNames = mapped.methods.mapTo(mutableSetOf()) { it.name }
    val existingKeys = mapped.methods.mapTo(mutableSetOf()) { it.jvmOverloadKey }
    val toAppend = synthesized.filterNot { member ->
        val collision = when {
            distinctSignaturesCoexist -> member.jvmOverloadKey in existingKeys
            else -> member.name in existingNames
        }
        collision.onTrue {
            val sameSignature = if (distinctSignaturesCoexist) " with the same erased signature" else ""
            mapper.refuse(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                constructLabel,
                declFullName,
                "its companion already declares '${member.name}'$sameSignature; Kettle's synthesized " +
                    "${describeSkipped(member.name)} was not emitted",
            )
        }
    }
    return mapped.copy(
        traitParents = mapped.traitParents + mirrorTraitParents,
        methods = mapped.methods + toAppend,
        typeAliases = mapped.typeAliases + mirrorTypeAliases,
    )
}
