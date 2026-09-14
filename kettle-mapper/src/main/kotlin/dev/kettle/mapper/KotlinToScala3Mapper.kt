package dev.kettle.mapper

// DEFARG-03, aux ctor route: methods-list; secondary ctor scope: refuse (14-DEFARG-VERDICT.md)

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.intermediate.UnsupportedFeature
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3Variance

/**
 * One Scala 3 source unit plus what the emitter needs to know about its class files.
 *
 * [kettleMustCreateRootClassFile] is true only for the `<FileBase>$package` facade: kotlinc emits
 * `TopsKt.class` and never `Tops$package.class`, so Kettle has to author that carrier itself. For every
 * other unit kotlinc produces a class file whose name already matches [Scala3SourceUnit.rootName], which
 * the emitter patches with the TASTY attribute rather than replacing.
 */
data class MappedUnit(
    val unit: Scala3SourceUnit,
    val kettleMustCreateRootClassFile: Boolean,
)

/**
 * Everything one Kotlin module maps to, plus every declaration that could not be mapped.
 *
 * [unsupported] (08-04) exists so an unsupported declaration is DIAGNOSABLE — a category, a declaration
 * identity, a source location, and a reason — rather than a bare string. The compiler plugin reports each
 * rendered line as a warning (03-07). Non-public declarations are omitted without a diagnostic: they are
 * intentionally not part of the exported API surface.
 */
data class MappedModule(
    val units: List<MappedUnit>,
    val unsupported: List<UnsupportedFeature>,
) {
    /** Backward-compatible rendered diagnostics. Every pre-08-04 caller reads this and is unaffected. */
    val diagnostics: List<String> get() = unsupported.map { it.render() }
}

/**
 * Turns the language-neutral [KModule] the IR extractor produces into the [Scala3SourceUnit] values the
 * TASTY pickler consumes. This is the seam ARCHITECTURE.md's five-module pipeline is built around, and the
 * link 03-VERIFICATION.md found missing.
 *
 * Kotlin's and Scala 3's shapes are close enough at this feature tier that most of this is structural
 * re-labelling; the real work is the variance flag, the class/trait/object split, companion renaming, the
 * `$package` facade, and refusing anything `Scala3TreePickler` cannot pickle (see 03-06-PLAN.md
 * `<mapping_rules>`). Nothing here knows about Kotlin IR or about TASTY tag numbers.
 *
 * Phase 4 adds data classes and enum classes, and for these two shapes the work stops being relabelling:
 * [CaseClassSynthesis] invents the Scala 3 case-class member set (`copy`/`equals`/`hashCode`/`productN`/
 * `unapply`/...) fresh from a data class's primary-constructor parameters, and [EnumSynthesis] invents the
 * enum root/companion shape (`@Child` annotations, case vals, `values`/`valueOf`/`fromOrdinal`/`ordinal`,
 * `Mirror.Sum`) fresh from an enum class's entries — Kotlin's own synthetic members are never reused.
 *
 * Phase 5 (05-04) adds [SealedHierarchySynthesis], applied uniformly to a sealed root AND to an
 * intermediate sealed node (no root-detection anywhere): a Kotlin sealed class/interface maps to a Scala 3
 * `sealed trait`/`sealed abstract class` carrying one `@Child` per direct subclass, UNLESS any subclass
 * cannot itself be emitted — nested inside another class body, or otherwise unrepresentable — in which
 * case the hierarchy is emitted as an ordinary open type with a diagnostic, rather than risk a Scala 3
 * consumer trusting a false-safe exhaustive `match`.
 *
 * Phase 8 (08-04): every refusal is recorded through [refuse] as a categorised, located [UnsupportedFeature]
 * rather than a free-text string — the reusable, NOT-Arrow-specific "skip with warning, never abort the
 * module" registry. Behaviour is unchanged: `mapNotNull`-and-continue is still what skips one declaration
 * and lets the rest of the module emit; this only makes WHY diagnosable.
 */
class KotlinToScala3Mapper {
    private companion object {
        /**
         * FIDELITY-02: Kotlin `operator` function name -> the Scala 3 method name a caller needs to invoke
         * via operator/indexing syntax. Measured by javap (real kotlinc 2.4.0): the compiled JVM method
         * name for an `operator fun` is ALWAYS the plain Kotlin name (`plus`, `get`, `invoke`, ...) --
         * `operator` never mangles the bytecode name. Scala 3 instead dispatches purely on the METHOD NAME:
         * a SYMBOLIC name (`+`, `-`, ...) for infix/prefix operator syntax, or the fixed names `apply`/
         * `update` for indexing/call syntax (`a(i)`, `a(i) = v`, `a(x)`). Unary operators use Scala's own
         * `unary_X` convention, distinct from infix `X`.
         */
        val OPERATOR_ALIAS_MAP: Map<String, String> =
            mapOf(
                "plus" to "+",
                "minus" to "-",
                "times" to "*",
                "div" to "/",
                "rem" to "%",
                "unaryPlus" to "unary_+",
                "unaryMinus" to "unary_-",
                "not" to "unary_!",
                "get" to "apply",
                "invoke" to "apply",
                "set" to "update",
            )
    }

    private val unsupported = mutableListOf<UnsupportedFeature>()

    /** Every top-level class in the module being mapped, keyed by [KClassDecl.fullName] — built once per
     * [map] call so [sealedChildMappingFailureReason] can look up a sealed subclass's own declaration,
     * which may live in a different file than its sealed parent. */
    private var topLevelDeclsByFullName: Map<String, KClassDecl> = emptyMap()

    fun map(module: KModule): MappedModule {
        unsupported.clear()
        topLevelDeclsByFullName = module.files.flatMap { it.classes }.associateBy { it.fullName }
        val units = mutableListOf<MappedUnit>()
        module.files.forEach { file -> mapFile(file, units) }
        return MappedModule(units, unsupported.toList())
    }

    private fun mapFile(
        file: KFileDecl,
        units: MutableList<MappedUnit>,
    ) {
        breakable {
            context(KSourceLocation(file.fileName, 0)) {
                // Kotlin's default (unnamed) package has no measured TASTY shape in Phase 3 — every 03-01 fixture
                // pickles a named `TERMREFpkg`, and `NameTableWriter.qualified` rejects a blank dotted name outright.
                // Skip with a diagnostic rather than let the pickler crash and take the whole Kotlin build down with
                // it; a real Kotlin/Scala interop target is expected to declare a package in practice.
                if (file.packageName.isBlank()) {
                    refuseAndAbort(
                        UnsupportedConstruct.UNNAMED_PACKAGE,
                        "file",
                        file.fileName,
                        "declarations in the default (unnamed) package have no measured TASTY representation in Phase 3",
                    )
                }

                file.classes
                    .filter { it.visibility == KVisibility.PUBLIC }
                    .forEach { decl -> mapTopLevelClass(file.packageName, decl, units) }

                if (file.hasTopLevelDeclarations) {
                    // File-facade members are JVM STATICS on the real Kotlin host class (08-02 measured fact) --
                    // ModuleFacadeRuntimeBacking's forwarder must therefore INVOKESTATIC, never GETSTATIC INSTANCE.
                    val methods =
                        file.topLevelFunctions
                            .asSequence()
                            .filter { it.visibility == KVisibility.PUBLIC }
                            .flatMap { mapFunction(file.facadeBaseName, it, jvmOwnerIsStatic = true) }
                            .toList()
                            .let { resolveOperatorAliasCollisions(it, file.facadeBaseName) }
                            .let { resolveDefaultOverloadCollisions(it, file.facadeBaseName) }
                    val values =
                        file.topLevelProperties
                            .asSequence()
                            .filter { it.visibility == KVisibility.PUBLIC }
                            .mapNotNull { mapProperty(file.facadeBaseName, it, jvmOwnerIsStatic = true) }
                            .toList()
                    val typeAliases = file.topLevelTypeAliases.mapNotNull { mapTypeAlias(file.packageName, it) }
                    if (methods.isNotEmpty() || values.isNotEmpty() || typeAliases.isNotEmpty()) {
                        val facadeName = $$"$${file.facadeBaseName}$package"
                        val objectDef =
                            Scala3ObjectDef(
                                packageName = file.packageName,
                                simpleName = facadeName,
                                isSynthetic = true,
                                methods = methods,
                                values = values,
                                typeAliases = typeAliases,
                                jvmFacadeInternalName = file.jvmFacadeInternalName,
                            )
                        val unit =
                            Scala3SourceUnit(
                                packageName = file.packageName,
                                rootName = facadeName,
                                objectDef = objectDef,
                            )
                        units += MappedUnit(unit, kettleMustCreateRootClassFile = true)
                    }
                }
            }
        }
    }

    /**
     * A top-level Kotlin `typealias` -> a Scala 3 `type` member of the file's `$package` module
     * (TYPEALIAS-01/02, Phase 12). The `$package`-module placement — rather than a third top-level PACKAGE
     * child — is the shape real scalac itself produces, frozen by
     * `TypeAliasGroundTruthTest.PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE` (12-01).
     *
     * Returns null (after refusing, with a located diagnostic) for the cases Phase 12 does not support:
     * a GENERIC alias, which needs a Scala 3 type lambda (`LAMBDAtpt`, unmeasured TASTY shape), and an
     * alias whose TARGET is itself unrepresentable — in which case the underlying
     * [Scala3TypeMapping.unrepresentableReason] (a value-class target, a non-identifier nested reference,
     * a higher-kinded target, ...) is propagated verbatim rather than replaced by a generic "type alias"
     * message, so the diagnostic still names the real cause.
     *
     * Alias CYCLES need no path here: kotlinc's own frontend rejects them before IR
     * (`TypeAliasExtractionTest`, 12-02).
     */
    private fun mapTypeAlias(
        pkg: String,
        alias: KTypeAliasDecl,
    ): Scala3TypeAlias? =
        nullable {
            context(alias.location) {
                val fullName = "$pkg.${alias.name}"
                if (alias.typeParameterNames.isNotEmpty()) {
                    refuse(
                        UnsupportedConstruct.TYPE_ALIAS,
                        "type alias",
                        fullName,
                        "a generic type alias needs a Scala 3 type lambda (LAMBDAtpt), whose TASTY shape Kettle has not measured",
                    )
                    throw Break()
                }
                val reason = Scala3TypeMapping.unrepresentableReason(alias.target)
                if (reason != null) {
                    refuse(
                        Scala3TypeMapping.unrepresentableConstruct(alias.target) ?: UnsupportedConstruct.TYPE_ALIAS,
                        "type alias",
                        fullName,
                        reason,
                    )
                    throw Break()
                }
                return Scala3TypeAlias(name = alias.name, target = alias.target.toScala3())
            }
        }

    /**
     * Why Kettle refuses this `inner class`, or null if it is the single-level case Phase 13 supports.
     * Ordered most-specific-first so the diagnostic names the real cause, never a generic "inner class"
     * message. Every branch here corresponds to a bullet in `.planning/REQUIREMENTS.md` § Inner Classes'
     * "Deferred (v2+)" note, or to a hazard measured in 13-INNER-VERDICT.md.
     */
    private fun innerRefusalReason(
        owner: KClassDecl,
        inner: KClassDecl,
    ): String? =
        when {
            inner.isOuterGeneric -> {
                "an inner class of a generic outer captures the outer's type parameters, which Kettle does " +
                    "not represent; only a single-level inner class of a non-generic outer is supported"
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

    private fun mapTopLevelClass(
        pkg: String,
        decl: KClassDecl,
        units: MutableList<MappedUnit>,
    ) {
        when (decl.kind) {
            KDeclKind.OBJECT -> {
                val objectDef = mapObjectDef(pkg, decl.simpleName, decl, isSynthetic = false) ?: return
                val unit = Scala3SourceUnit(packageName = pkg, rootName = decl.simpleName, objectDef = objectDef)
                units += MappedUnit(unit, kettleMustCreateRootClassFile = false)
            }

            KDeclKind.CLASS, KDeclKind.INTERFACE -> {
                // 08-07: a nested (non-`inner`) public class/interface becomes a member of the OUTER's
                // companion object (Scala3ObjectDef.nestedClasses), per 08-03-SUMMARY.md's recommended
                // companion-object-member model -- never a class-body-nested Scala3ClassDef. Computed
                // BEFORE mapClassDef(decl) so a sealed decl's own childIsEmittable predicate (below) can see
                // which nested children actually mapped. A nested OBJECT/ENUM_CLASS stays out of this
                // plan's scope and is refused as NESTED_CLASS, same as before 08-07.
                val nestedDecls =
                    decl.nested.filterNot { it.isCompanion }.filter { it.visibility == KVisibility.PUBLIC }
                // INNER-01 (Phase 13): an `inner class` is routed through the SAME companion-hosted
                // nested-class mechanism as a static nested class (08-07's model) — with its outer instance
                // folded into primaryConstructorParams as a leading value parameter by IrModuleExtractor
                // ("Option B", 13-CONTEXT.md). That is deliberately NOT Scala's own path-dependent
                // `outer.Inner` model (Option A needs SELECTtpt, a node this pickler has never written);
                // it is an honest, documented partial. This branch must be evaluated BEFORE `nestedDecls`
                // is consumed below, so a refused sub-case never reaches the routing that would emit it —
                // and it must never alter the non-`inner` path, whose TASTY triple
                // (TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)) is frozen by
                // ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS and carries Arrow's Either.Left /
                // Ior.Both. The extractor cannot refuse anything itself (the UnsupportedFeature registry is
                // populated exclusively by `refuse` here), so it threads flags through instead — the same
                // pattern mapTypeAlias uses for a generic alias (12-02).
                val refusedInner = nestedDecls.filter { it.isInner && innerRefusalReason(decl, it) != null }
                refusedInner.forEach { bad ->
                    context(bad.location) {
                        refuse(
                            UnsupportedConstruct.INNER_CLASS,
                            "inner class",
                            bad.fullName,
                            innerRefusalReason(decl, bad)!!,
                        )
                    }
                }
                val emittableNested = nestedDecls - refusedInner.toSet()
                // DATAOBJ-01 (Phase 31): the 08-07 "a nested object is not representable" exclusion is narrowed by
                // EXACTLY ONE case -- a nested `object`/`data object` that is a SEALED-HIERARCHY CHILD of the class it is
                // declared in. Routed through the same companion-hosted mechanism 08-07 already uses for nested `data
                // class` children, so `sealed class BodyMode { data object Memory }` (http4k's real shape) stays sealed +
                // exhaustive instead of degrading to an ordinary open type with no @Child annotations. Every OTHER nested
                // object -- non-sealed owner, not a declared subclass, or a nested enum class -- keeps the pre-existing
                // refusal and its pre-existing message. See 31-NESTED-OBJECT-VERDICT.md.
                val sealedChildSimpleNames: Set<String> =
                    if (decl.isSealed) {
                        decl.sealedSubclasses
                            .map { it.type.simpleName.substringAfterLast('.') }
                            .toSet()
                    } else {
                        emptySet()
                    }
                val nestedSealedChildObjects =
                    emittableNested.filter { it.kind == KDeclKind.OBJECT && !it.isCompanion && it.simpleName in sealedChildSimpleNames }
                emittableNested
                    .asSequence()
                    .filter { it.kind == KDeclKind.OBJECT || it.kind == KDeclKind.ENUM_CLASS }
                    .filterNot { it in nestedSealedChildObjects }
                    .forEach { bad ->
                        context(bad.location) {
                            val kindLabel = if (bad.kind == KDeclKind.OBJECT) "object" else "enum class"
                            refuse(
                                UnsupportedConstruct.NESTED_CLASS,
                                kindLabel,
                                bad.fullName,
                                "a Kotlin $kindLabel nested in a class body is not representable; only a nested " +
                                    "(non-inner) class/interface is, via the outer's companion object",
                            )
                        }
                    }
                val nestedClasses =
                    emittableNested
                        .asSequence()
                        .filter { it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE }
                        .mapNotNull { mapClassDef(pkg, it, nested = true) }
                        .map { it.copy(owner = Scala3TypeRef(pkg, decl.simpleName)) }
                        .toList()
                val nestedObjects = nestedClasses.filter { it.isCase }.map { nestedCaseCompanion(pkg, it) }
                // DATAOBJ-01: each nested sealed-child object is mapped through the EXISTING mapObjectDef -- never
                // mapDataClassCompanion/CaseClassSynthesis, so no apply/unapply/copy/componentN is ever synthesised for
                // it (a Kotlin `data object` has none of them by design). `mapObjectDef` computes `jvmFacadeInternalName`
                // as `<pkg>/<simpleName>`, which is wrong for a nested object (the real Kotlin class is
                // `<pkg>/<Owner>$<Case>`) -- fixed at the call site with the same `$`-joining `JvmErasure.internalNameOf`
                // performs for a nested Scala3TypeRef. A null result (an unrepresentable super-interface, say) is simply
                // left out of the emittable set, so `childIsEmittable` below correctly returns false and the hierarchy
                // degrades gracefully -- SealedHierarchySynthesis' entire reason to exist.
                val nestedSealedChildMapped =
                    nestedSealedChildObjects.mapNotNull { childDecl ->
                        mapObjectDef(
                            pkg,
                            childDecl.simpleName,
                            childDecl,
                            isSynthetic = false,
                        )?.let { mapped ->
                            val ownerRef = Scala3TypeRef(pkg, decl.simpleName)
                            mapped.copy(
                                jvmFacadeInternalName =
                                    JvmErasure.internalNameOf(
                                        Scala3TypeRef(
                                            "",
                                            childDecl.simpleName,
                                            owner = ownerRef,
                                        ),
                                    ),
                            )
                        }
                    }
                val nestedSimpleNames = nestedClasses.map { it.simpleName }.toSet()
                val nestedSealedChildNames = nestedSealedChildMapped.map { it.simpleName }.toSet()
                val childIsEmittable: (KSealedSubclass) -> Boolean = { sub ->
                    val prefix = "${decl.simpleName}."
                    val bareName = sub.type.simpleName.removePrefix(prefix)
                    sub.isTopLevel ||
                        (
                            sub.type.simpleName.startsWith(
                                prefix,
                            ) && (bareName in nestedSimpleNames || bareName in nestedSealedChildNames)
                        )
                }

                val classDef = mapClassDef(pkg, decl, childIsEmittable) ?: return
                val companion = decl.companion
                var objectDef =
                    if (decl.isData) {
                        mapDataClassCompanion(pkg, decl, classDef, companion) ?: return
                    } else if (companion != null) {
                        mapObjectDef(
                            pkg,
                            decl.simpleName,
                            companion,
                            isSynthetic = false,
                        ) ?: return
                    } else {
                        null
                    }
                if (nestedClasses.isNotEmpty() || nestedSealedChildMapped.isNotEmpty()) {
                    // A plain `sealed class` with no Kotlin companion at all still needs somewhere to host
                    // its nested children -- synthesize an empty-but-real companion rather than dropping
                    // them; Arrow's own Either/Ior happen to declare a companion, so this path exists for
                    // the general case, not for Arrow specifically. http4k's own `BodyMode` shape (Phase 31)
                    // has NO nested classes at all, only nested sealed-child objects, so this condition must
                    // fire on nestedSealedChildMapped alone too.
                    objectDef =
                        (objectDef ?: Scala3ObjectDef(pkg, decl.simpleName))
                            .copy(
                                nestedClasses = nestedClasses,
                                nestedObjects = nestedObjects + nestedSealedChildMapped,
                            )
                }
                val unit =
                    Scala3SourceUnit(
                        packageName = pkg,
                        rootName = decl.simpleName,
                        classDef = classDef,
                        objectDef = objectDef,
                    )
                units += MappedUnit(unit, kettleMustCreateRootClassFile = false)
            }

            // 04-05: a Kotlin enum class maps to a Scala 3 enum root (ENUM/SEALED/ABSTRACT, one @Child
            // per case) plus a companion carrying the case vals and Mirror.Sum scaffolding, synthesized by
            // EnumSynthesis exactly as CaseClassSynthesis does for data classes.
            KDeclKind.ENUM_CLASS -> {
                mapEnumClass(pkg, decl, units)
            }
        }
    }

    /**
     * Maps a Kotlin `enum class` to a Scala 3 enum root plus its companion. See `<synthesis_spec>` in
     * 04-05-PLAN.md for the exact member table; [EnumSynthesis] holds the synthesis rules themselves.
     */
    private fun mapEnumClass(
        pkg: String,
        decl: KClassDecl,
        units: MutableList<MappedUnit>,
    ) = nullable {
        context(decl.location) {
            if (decl.enumEntries.isEmpty()) {
                refuse(UnsupportedConstruct.OTHER, "enum class", decl.fullName, "has no entries")
                throw Break()
            }
            val typeParams = mutableListOf<Scala3TypeParam>()
            for (param in decl.typeParameters) {
                val mapped = mapTypeParam(decl.fullName, param, ownerIsClass = true)
                assumeNotNull(mapped)
                typeParams += mapped
            }

            val mappedCtorParams = mutableListOf<Scala3Param>()
            for (param in decl.primaryConstructorParams) {
                val reason = Scala3TypeMapping.unrepresentableReason(param.type)
                if (reason != null) {
                    refuse(
                        Scala3TypeMapping.unrepresentableConstruct(param.type)!!,
                        "enum class",
                        decl.fullName,
                        reason,
                    )
                    throw Break()
                }
                mappedCtorParams += Scala3Param(param.name, param.type.toScala3())
            }

            val mappedInterfaces = mutableListOf<Scala3TypeRef>()
            for (ref in decl.superInterfaces) {
                val reason = Scala3TypeMapping.unrepresentableReason(ref)
                if (reason != null) {
                    refuse(
                        Scala3TypeMapping.unrepresentableConstruct(ref)!!,
                        "enum class",
                        decl.fullName,
                        reason,
                    )
                    throw Break()
                }
                mappedInterfaces += ref.toScala3()
            }

            // An enum root's own methods get no module-class forwarder -- CASE_CLASS/ENUM already own real
            // runtime backing for the root class itself (Phase 4); jvmOwnerIsStatic is irrelevant here.
            val methods =
                decl.functions
                    .filter { it.visibility == KVisibility.PUBLIC }
                    .flatMap { mapFunction(decl.fullName, it, jvmOwnerIsStatic = false) }
                    .let { resolveOperatorAliasCollisions(it, decl.fullName) }
                    .let { resolveDefaultOverloadCollisions(it, decl.fullName) }
            val values =
                decl.properties
                    .filter { it.visibility == KVisibility.PUBLIC }
                    .mapNotNull { mapProperty(decl.fullName, it, jvmOwnerIsStatic = false) }

            val selfType = Scala3TypeRef(pkg, decl.simpleName)
            val entryNames = decl.enumEntries.map { it.name }

            // Per 04-02 Decision A every entry is a plain companion val, even one with a body override — the
            // anonymous-class body is dropped and reported, never silently mangled into a nested TYPEDEF.
            decl.enumEntries
                .asSequence()
                .filter { it.hasBodyOverride }
                .forEach { entry ->
                    refuse(
                        UnsupportedConstruct.OTHER,
                        "enum entry",
                        "${decl.fullName}.${entry.name}",
                        "its anonymous-class body is dropped; Scala 3 enum cases carry no per-entry " +
                            "members in Phase 4 (method bodies are Phase 7)",
                    )
                }

            val classDef =
                Scala3ClassDef(
                    packageName = pkg,
                    simpleName = decl.simpleName,
                    typeParams = typeParams,
                    classParent = Scala3TypeRef.OBJECT,
                    traitParents = listOf(Scala3TypeRef.REFLECT_ENUM) + mappedInterfaces,
                    methods = methods,
                    values = values,
                    isEnum = true,
                    isSealed = true,
                    isAbstract = true,
                    ctorParams = mappedCtorParams,
                    caseAccessors = emptyList(),
                    annotations = EnumSynthesis.childAnnotations(selfType, entryNames),
                )

            val companion = decl.companion

            // The enum's companion is backed by ENUM runtime backing (Phase 4), not MODULE_FACADE -- same
            // "irrelevant" reasoning as decl.functions above.
            val companionMethods =
                companion
                    ?.functions
                    ?.asSequence()
                    ?.filter { it.visibility == KVisibility.PUBLIC }
                    ?.flatMap { mapFunction(companion.fullName, it, jvmOwnerIsStatic = false) }
                    ?.toList()
                    ?.let { resolveOperatorAliasCollisions(it, companion.fullName) }
                    ?.let { context(companion.location) { resolveDefaultOverloadCollisions(it, companion.fullName) } }
                    .orEmpty() + EnumSynthesis.companionMembers(selfType)

            val objectDef =
                Scala3ObjectDef(
                    packageName = pkg,
                    simpleName = decl.simpleName,
                    traitParents = listOf(Scala3TypeRef.MIRROR_SUM),
                    methods = companionMethods,
                    enumCases = EnumSynthesis.enumCases(selfType, entryNames),
                    typeAliases = listOf(Scala3TypeAlias("MirroredMonoType", selfType)),
                )

            val unit =
                Scala3SourceUnit(
                    packageName = pkg,
                    rootName = decl.simpleName,
                    classDef = classDef,
                    objectDef = objectDef,
                )
            units += MappedUnit(unit, kettleMustCreateRootClassFile = false)
        }
    }

    /**
     * Builds the companion for a data class: [CaseClassSynthesis.companionMembers] (`apply`/`unapply`) plus
     * the `Mirror.Product` surface ([CaseClassSynthesis.mirrorParent]/`mirrorTypeAlias`/`mirrorMembers`,
     * 04-07) merged into the Kotlin companion's own mapped members if one exists, or a freshly synthesized
     * companion if it does not. A name collision (the user's own `apply`/`unapply`) means the user's
     * definition wins and a diagnostic is reported rather than emitting two members of the same name.
     *
     * 08-06: for a GENERIC data class (e.g. Arrow's own `data class Some<out T>(val value: T)`), `apply`/
     * `unapply` are companion (object) members, so — unlike `copy` (a CLASS member, already correctly
     * resolving the class's own type parameter through [Scala3TreePickler]'s existing owner-qualified
     * chain) — they need to declare THEIR OWN type parameter(s) mirroring the class's, resolved through
     * the SAME method-type-parameter self-reference machinery 08-06 Task 2/3 already built and proved
     * (`Scala3TreePickler.selfAwareTpt`); real Scala 3 companion `apply`/`unapply` for a generic case class
     * are themselves generic for exactly this reason (`def apply[T](value: T): Some[T]`). Declaration-site
     * variance does not apply to a method type parameter (08-06 Task 2), so each is forced INVARIANT.
     *
     * The `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`) is deliberately NOT
     * synthesized for a generic data class: `MirroredMonoType`'s real TASTY shape for a generic type has
     * never been measured against real scalac (04-07 only measured the non-generic case, e.g. `Point`),
     * and per this project's own ground-truth-measurement discipline this plan does not guess at an
     * unmeasured shape. `MIRROR-01` (a Mirror surface for data classes generally) is already a deliberately
     * DEFERRED v2/Phase-10 requirement, so skipping it here for the generic case narrows an already-partial
     * feature rather than regressing something ARROW-02 (which never mentions `derives`/`Mirror`) needs.
     */
    private fun mapDataClassCompanion(
        pkg: String,
        decl: KClassDecl,
        classDef: Scala3ClassDef,
        companion: KClassDecl?,
    ): Scala3ObjectDef? =
        nullable {
            context(decl.location) {
                val isGeneric = classDef.typeParams.isNotEmpty()
                val selfType =
                    Scala3TypeRef(
                        pkg,
                        decl.simpleName,
                        typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) },
                    )
                val companionTypeParams = classDef.typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
                val synthesized =
                    CaseClassSynthesis.companionMembers(selfType, classDef.ctorParams, companionTypeParams) +
                        if (isGeneric) emptyList() else CaseClassSynthesis.mirrorMembers(selfType)
                val mirrorTraitParents = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorParent())
                val mirrorTypeAliases =
                    if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorTypeAlias(selfType))
                if (companion == null) {
                    return Scala3ObjectDef(
                        pkg,
                        decl.simpleName,
                        traitParents = mirrorTraitParents,
                        methods = synthesized,
                        typeAliases = mirrorTypeAliases,
                    )
                }
                val mapped =
                    mapObjectDef(
                        pkg,
                        decl.simpleName,
                        companion,
                        isSynthetic = false,
                    )
                assumeNotNull(mapped)
                val existingNames = mapped.methods.map { it.name }.toSet()
                val toAppend =
                    synthesized.filter { member ->
                        if (member.name in existingNames) {
                            refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "data class",
                                decl.fullName,
                                "its companion already declares '${member.name}'; Kettle's synthesized " +
                                    "case-class ${member.name} was not emitted",
                            )
                            false
                        } else {
                            true
                        }
                    }
                return mapped.copy(
                    traitParents = mapped.traitParents + mirrorTraitParents,
                    methods = mapped.methods + toAppend,
                    typeAliases = mapped.typeAliases + mirrorTypeAliases,
                )
            }
        }

    /**
     * Builds the companion for a NESTED case class (`Either.Left`, `Ior.Both`), mirroring
     * [mapDataClassCompanion]'s own `isGeneric` gating exactly: `apply`/`unapply` are always synthesized,
     * but the `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`) is synthesized
     * ONLY when [nestedClass] has zero type parameters — `MirroredMonoType`'s real TASTY shape for a
     * generic type has never been measured against real scalac (04-07 only measured the non-generic case),
     * and every Arrow target this plan actually needs (`Either.Left<A>`, `Either.Right<B>`, `Ior.Left<A>`,
     * `Ior.Right<B>`, `Ior.Both<A, B>`) has its own type parameter, so for this plan's scope the Mirror
     * surface is skipped entirely rather than guessed at.
     */
    private fun nestedCaseCompanion(
        pkg: String,
        nestedClass: Scala3ClassDef,
    ): Scala3ObjectDef {
        val owner =
            requireNotNull(nestedClass.owner) { "${nestedClass.simpleName} has no owner; Task 1's invariant was violated" }
        val isGeneric = nestedClass.typeParams.isNotEmpty()
        val selfType =
            Scala3TypeRef(
                "",
                nestedClass.simpleName,
                typeArguments = nestedClass.typeParams.map { Scala3TypeRef.typeParam(it.name) },
                owner = owner,
            )
        val companionTypeParams = nestedClass.typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
        val synthesized =
            CaseClassSynthesis.companionMembers(selfType, nestedClass.ctorParams, companionTypeParams) +
                if (isGeneric) emptyList() else CaseClassSynthesis.mirrorMembers(selfType)
        val mirrorTraitParents = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorParent())
        val mirrorTypeAliases = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorTypeAlias(selfType))
        return Scala3ObjectDef(
            pkg,
            nestedClass.simpleName,
            traitParents = mirrorTraitParents,
            methods = synthesized,
            typeAliases = mirrorTypeAliases,
        )
    }

    private fun mapClassDef(
        pkg: String,
        decl: KClassDecl,
        childIsEmittable: (KSealedSubclass) -> Boolean = { it.isTopLevel },
        nested: Boolean = false,
    ): Scala3ClassDef? =
        nullable {
            context(decl.location) {
                // FUTURE-05 (found 2026-08-29): a defensive backstop, currently UNREACHABLE in practice --
                // IrModuleExtractor.extractClass already excludes `irClass.isValue` at EXTRACTION time (08-01,
                // predating this constant and the whole UnsupportedFeature registry: "letting one reach the
                // mapper/emitter produces a confusing internal pickler crash... instead of a diagnosable skip"), so
                // a KClassDecl with isValueClass=true is never actually built today. Kept, not removed, so this
                // stays SAFE and DIAGNOSABLE (rather than a silent `decl.isValueClass`-shaped mapper crash) if that
                // extraction-level exclusion is ever loosened later -- same "keep a currently-unused registry entry
                // documented rather than delete it" convention DEFAULT_ARGUMENT/SUSPEND_FUNCTION already follow.
                // The REAL, currently-active fix is Scala3TypeMapping.unrepresentableReason (see
                // KTypeRef.isValueClass's own KDoc): every OTHER declaration that references a value class as a
                // parameter/return/property type is refused there, WITH a proper diagnostic -- before this fix,
                // such a declaration was silently mapped as if the value class were ordinary and ordinary-mapped,
                // TYPECHECKING fine from Scala while genuinely throwing at runtime (the value class's own silent
                // extraction-time disappearance gave the type mapper no way to know it was unrepresentable).
                if (decl.isValueClass) {
                    refuse(
                        UnsupportedConstruct.VALUE_CLASS,
                        "class",
                        decl.fullName,
                        "is a @JvmInline value class; its real compiled ABI (a private/synthetic constructor, " +
                            "parameter-position name mangling) is not representable",
                    )
                    throw Break()
                }

                val typeParams = mutableListOf<Scala3TypeParam>()
                for (param in decl.typeParameters) {
                    val mapped = mapTypeParam(decl.fullName, param, ownerIsClass = true)
                    assumeNotNull(mapped)
                    typeParams += mapped
                }

                val isTrait = decl.kind == KDeclKind.INTERFACE

                val classParent: Scala3TypeRef? =
                    if (isTrait) {
                        null
                    } else {
                        val superRef = decl.superClass
                        if (superRef == null) {
                            Scala3TypeRef.OBJECT
                        } else {
                            val reason = Scala3TypeMapping.unrepresentableReason(superRef)
                            if (reason != null) {
                                refuse(
                                    Scala3TypeMapping.unrepresentableConstruct(superRef)!!,
                                    "class",
                                    decl.fullName,
                                    reason,
                                )
                                throw Break()
                            }
                            superRef.toScala3()
                        }
                    }

                val mappedInterfaces = mutableListOf<Scala3TypeRef>()
                for (ref in decl.superInterfaces) {
                    val reason = Scala3TypeMapping.unrepresentableReason(ref)
                    if (reason != null) {
                        refuse(
                            Scala3TypeMapping.unrepresentableConstruct(ref)!!,
                            "class",
                            decl.fullName,
                            reason,
                        )
                        throw Break()
                    }
                    mappedInterfaces += ref.toScala3()
                }

                // Measured against a real scalac (03-08): a trait that itself extends another trait needs
                // java.lang.Object explicit in ITS OWN parents list too, not only when it has no interface parent
                // at all -- omitting it produced "bad parents" from dotc's Erasure phase for `trait Round : Shape`.
                // The no-interface case (03-01 Shape 1) already carried this; unify both under one rule.
                val traitParents =
                    if (isTrait) {
                        listOf(Scala3TypeRef.OBJECT) + mappedInterfaces
                    } else {
                        mappedInterfaces
                    }

                val mappedCtorParams = mutableListOf<Scala3Param>()
                for (param in decl.primaryConstructorParams) {
                    val reason = Scala3TypeMapping.unrepresentableReason(param.type)
                    if (reason != null) {
                        refuse(
                            Scala3TypeMapping.unrepresentableConstruct(param.type)!!,
                            "class",
                            decl.fullName,
                            reason,
                        )
                        throw Break()
                    }
                    mappedCtorParams += Scala3Param(param.name, param.type.toScala3())
                }

                // 08-06: applied when the class is generic (e.g. Arrow's own `data class Some<out T>(val value: T)`)
                // so a synthesized member returning "the class's own type" -- copy's return type, most directly --
                // actually names Some[T], not the un-parametrized (and TASTY-invalid for a generic class) bare
                // `Some`. Non-generic classes (typeParams empty) keep the exact prior bare-reference shape.
                val selfType =
                    Scala3TypeRef(
                        pkg,
                        decl.simpleName,
                        typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) },
                    )

                // A root class's own methods get no module-class forwarder -- CASE_CLASS runtime backing (Phase 4)
                // already owns the root class itself; jvmOwnerIsStatic is irrelevant here.
                var methods =
                    decl.functions
                        .asSequence()
                        .filter { it.visibility == KVisibility.PUBLIC }
                        .flatMap { mapFunction(decl.fullName, it, jvmOwnerIsStatic = false) }
                        .toList()
                        .let { resolveOperatorAliasCollisions(it, decl.fullName) }
                        .let { resolveDefaultOverloadCollisions(it, decl.fullName) }
                val values =
                    decl.properties
                        .asSequence()
                        .filter { it.visibility == KVisibility.PUBLIC }
                        .mapNotNull { mapProperty(decl.fullName, it, jvmOwnerIsStatic = false) }
                        .toList()

                // DEFARG-03 (ctor default abi: marker-mask; aux ctor route: methods-list; 14-DEFARG-VERDICT.md): a
                // defaulted PRIMARY-constructor parameter gets a real, reduced-arity Scala constructor overload --
                // appended to Scala3ClassDef.methods as an ordinary Scala3DefDef named CONSTRUCTOR_NAME ("<init>"),
                // through the exact SAME generic defDef() pickler writer an auxiliary Scala constructor already
                // rides (measured: AUX_MATCHES_ORDINARY_DEFDEF == true) -- NEVER a DefaultConstructorMarker/int-mask
                // parameter in Kettle's OWN emitted TASTY (.planning/ROADMAP.md Phase 14 success criterion 4). The
                // overload's BODY (CtorDefaultForwarderRuntimeBacking, kettle-tasty-emitter) calls INTO kotlinc's
                // real marker+mask <init>; that is bytecode Kettle authors, not TASTY Kettle emits.
                //
                // Scoped to TOP-LEVEL classes only (!nested), mirroring DEFARG-01's own nested-class scoping
                // (14-03-SUMMARY.md): synthesizing more than one member of the same kind inside a NESTED class's
                // TEMPLATE was measured to crash real scalac's patternMatcher for `copy` (a pickler-level
                // owner-qualification interaction outside Phase 14's boundary). The identical TEMPLATE shape risk
                // plausibly applies to a second `<init>` DEFDEF and was NOT re-measured here -- staying conservative
                // is safer than risking the same crash for a nested class with a defaulted primary-constructor
                // parameter. A documented limitation, not a regression: nested classes never had this before either.
                val ctorOverloads = mutableListOf<Scala3DefDef>()
                if (!nested && decl.primaryConstructorParams.any { it.hasDefault }) {
                    tailrec fun loop(
                        acc: Int,
                        remaining: List<KValueParam>,
                    ): Int =
                        if (remaining.isEmpty() || !remaining.first().hasDefault) {
                            acc
                        } else {
                            loop(acc + 1, remaining.tail())
                        }

                    val trailingDefaultRun = loop(0, decl.primaryConstructorParams.asReversed())
                    // ABSTRACT-01 (Phase 32): `isAbstract` stays at its default `false` here, deliberately --
                    // constructors are structurally exempt from dotc's `Deferred` inference
                    // (`!name.isConstructorName` in `TreeUnpickler.normalizeFlags`), and 32-RESEARCH.md's own probe
                    // wrote a placeholder rhs on EVERY DEFDEF unconditionally and real scalac accepted it at rung 3.
                    val ctorTemplate =
                        Scala3DefDef(
                            name = CONSTRUCTOR_NAME,
                            returnType = Scala3TypeRef.UNIT,
                            typeParams = emptyList(),
                            params = mappedCtorParams,
                            hasParamClause = true,
                            jvmOwnerInternalName = "",
                            jvmOwnerIsStatic = false,
                        )
                    for (dropCount in 1..trailingDefaultRun) {
                        val keepCount = mappedCtorParams.size - dropCount
                        ctorOverloads +=
                            ctorTemplate.copy(
                                params = mappedCtorParams.subList(0, keepCount).toList(),
                                defaultForward =
                                    Scala3DefaultForward(
                                        droppedParams =
                                            mappedCtorParams
                                                .subList(keepCount, mappedCtorParams.size)
                                                .toList(),
                                        mask = (keepCount until mappedCtorParams.size).sumOf { 1 shl it },
                                    ),
                            )
                    }
                    val trailingRunStart = mappedCtorParams.size - trailingDefaultRun
                    for (index in 0 until trailingRunStart) {
                        if (decl.primaryConstructorParams[index].hasDefault) {
                            ctorOverloads +=
                                ctorTemplate.copy(
                                    params = mappedCtorParams.filterIndexed { i, _ -> i != index },
                                    defaultForward =
                                        Scala3DefaultForward(
                                            droppedParams = listOf(mappedCtorParams[index]),
                                            mask = 1 shl index,
                                        ),
                                )
                        }
                    }
                }
                if (ctorOverloads.isNotEmpty()) {
                    methods = methods + resolveDefaultOverloadCollisions(ctorOverloads, decl.fullName)
                }

                // DEFARG-03 (secondary ctor scope: refuse, 14-DEFARG-VERDICT.md Table C): a Kotlin secondary
                // constructor is entirely invisible to Kettle's emitted model -- KClassDecl.secondaryConstructors
                // exists ONLY so this diagnosis can happen; it is never turned into a Scala3DefDef anywhere. The
                // refusal is scoped EXACTLY to a secondary constructor that carries a defaulted parameter -- one
                // without defaults keeps today's silent, unrepresented behaviour unchanged (widening this would fire
                // a new warning on every existing fixture/vendored Arrow declaration with an ordinary secondary
                // constructor, turning kettleWarnings.isEmpty() red across the suite).
                decl.secondaryConstructors
                    .asSequence()
                    .filter { ctor -> ctor.params.any { it.hasDefault } }
                    .forEach { ctor ->
                        context(ctor.location) {
                            refuse(
                                UnsupportedConstruct.DEFAULT_ARGUMENT,
                                "secondary constructor",
                                decl.fullName,
                                "its defaulted parameters cannot be omitted from Scala: Kettle emits exactly one " +
                                    "constructor per class and secondary constructors are not represented; call the " +
                                    "primary constructor, or supply every parameter through a factory function",
                            )
                        }
                    }

                // Data classes (04-05): synthesize the full Scala 3 case-class member set fresh from the
                // constructor parameters rather than relabelling Kotlin's own componentN/copy/equals/hashCode —
                // 04-RESEARCH.md's central finding is that the two languages' shapes are different protocols, not
                // different spellings.
                val finalTraitParents =
                    if (decl.isData) {
                        listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE) + traitParents
                    } else {
                        traitParents
                    }
                if (decl.isData) {
                    methods =
                        methods +
                        CaseClassSynthesis.classMembers(
                            selfType,
                            mappedCtorParams,
                            synthesizePartialCopy = !nested,
                        )
                }
                val caseAccessors =
                    if (decl.isData) {
                        mappedCtorParams.map { Scala3ValDef(it.name, it.type) }
                    } else {
                        emptyList()
                    }

                // SEALED-01/SEALED-02. The child list comes from Kotlin's own whole-module frontend analysis
                // (IrClass.sealedSubclasses, read by IrModuleExtractor in 05-02) — Kettle runs no discovery pass
                // of its own. Applied uniformly to a root and to an intermediate sealed node; there is
                // deliberately no root detection here (SEALED-03).
                val sealedReason =
                    if (decl.isSealed) {
                        SealedHierarchySynthesis.unrepresentableReason(
                            decl,
                            ::sealedChildMappingFailureReason,
                            childIsEmittable,
                        )
                    } else {
                        null
                    }
                if (sealedReason != null) {
                    refuse(
                        UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE,
                        if (isTrait) "sealed interface" else "sealed class",
                        decl.fullName,
                        sealedReason,
                    )
                }
                val emitSealed = decl.isSealed && sealedReason == null

                return Scala3ClassDef(
                    packageName = pkg,
                    simpleName = decl.simpleName,
                    isTrait = isTrait,
                    typeParams = typeParams,
                    classParent = classParent,
                    traitParents = finalTraitParents,
                    methods = methods,
                    values = values,
                    isCase = decl.isData,
                    ctorParams = mappedCtorParams,
                    caseAccessors = caseAccessors,
                    isSealed = emitSealed,
                    isAbstract = decl.isAbstract && !isTrait,
                    annotations = if (emitSealed) SealedHierarchySynthesis.childAnnotations(decl.sealedSubclasses) else emptyList(),
                )
            }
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
    private fun sealedChildMappingFailureReason(sub: KSealedSubclass): String? {
        // 08-07: a NESTED child's own representability is already checked by childIsEmittable -- it only
        // appears in the outer's nestedClasses (and so only passes childIsEmittable) once mapClassDef has
        // ALREADY mapped it successfully. topLevelDeclsByFullName is keyed by TOP-LEVEL declarations only
        // (map()'s own module.files.flatMap { it.classes }), so looking a nested child up there would
        // always miss and wrongly refuse to seal every hierarchy with a genuinely-mappable nested child.
        if (!sub.isTopLevel) return null
        val childDecl =
            topLevelDeclsByFullName[sub.type.dottedName]
                ?: return "no public top-level declaration named ${sub.type.dottedName} was found in this module"
        if (childDecl.visibility != KVisibility.PUBLIC) {
            return "${sub.type.dottedName} is not public"
        }
        val typeRefs =
            buildList {
                childDecl.superClass?.let { add(it) }
                addAll(childDecl.superInterfaces)
                addAll(childDecl.primaryConstructorParams.map { it.type })
            }
        typeRefs.forEach { ref ->
            val reason = Scala3TypeMapping.unrepresentableReason(ref)
            if (reason != null) return reason
        }
        if (childDecl.typeParameters.any { !typeParamIsMappable(it) }) {
            return "one of ${sub.type.dottedName}'s type parameters is not representable"
        }
        return null
    }

    /**
     * Mirrors [mapTypeParam]'s own success condition without reporting diagnostics — used only to predict
     * whether a sealed child's own type parameter would map cleanly.
     *
     * BOUNDS-01 (Phase 15): the old `remaining.size <= 1` cap is gone — a type parameter with 2+ upper
     * bounds is now emitted as a Scala 3 intersection bound, not refused. The only real failure mode left
     * is an individually-unrepresentable bound, handled by the check below.
     */
    private fun typeParamIsMappable(param: KTypeParam): Boolean =
        !param.upperBounds.any { Scala3TypeMapping.unrepresentableReason(it) != null }

    /**
     * [simpleName] is taken separately from [decl] so a companion can be renamed to its owner: the Kotlin
     * companion is named `Companion`, but measured TASTY companionship (03-01 Shape 5) is same-package +
     * same-base-name + same-file with no link node, so the emitted object must carry the OWNER's name.
     */
    private fun mapObjectDef(
        pkg: String,
        simpleName: String,
        decl: KClassDecl,
        isSynthetic: Boolean,
    ): Scala3ObjectDef? =
        nullable {
            context(decl.location) {
                val mappedInterfaces = mutableListOf<Scala3TypeRef>()
                for (ref in decl.superInterfaces) {
                    val reason = Scala3TypeMapping.unrepresentableReason(ref)
                    if (reason != null) {
                        refuseAndAbort(
                            Scala3TypeMapping.unrepresentableConstruct(ref)!!,
                            "object",
                            decl.fullName,
                            reason,
                        )
                    }
                    mappedInterfaces += ref.toScala3()
                }

                // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface
                // (05-04). Before Phase 5 this was silently dropped: every module class was parented to
                // java.lang.Object, so a `@Child` on the sealed class would have pointed at an object that is not
                // actually a subtype and real scalac would reject the hierarchy. Mirrors mapClassDef's own
                // superClass handling, including its diagnostic-and-bail behaviour.
                val superRef = decl.superClass
                val classParent: Scala3TypeRef =
                    if (superRef == null) {
                        Scala3TypeRef.OBJECT
                    } else {
                        val reason = Scala3TypeMapping.unrepresentableReason(superRef)
                        if (reason != null) {
                            refuse(
                                Scala3TypeMapping.unrepresentableConstruct(superRef)!!,
                                "object",
                                decl.fullName,
                                reason,
                            )
                            throw Break()
                        }
                        superRef.toScala3()
                    }

                // A plain Kotlin object's own methods are JVM INSTANCE methods on the object's own class, reached
                // through its INSTANCE field (08-02 measured fact) -- ModuleFacadeRuntimeBacking's forwarder must
                // therefore GETSTATIC INSTANCE; INVOKEVIRTUAL, never INVOKESTATIC.
                val methods =
                    decl.functions
                        .asSequence()
                        .filter { it.visibility == KVisibility.PUBLIC }
                        .flatMap { mapFunction(decl.fullName, it, jvmOwnerIsStatic = false) }
                        .toList()
                        .let { resolveOperatorAliasCollisions(it, decl.fullName) }
                        .let { resolveDefaultOverloadCollisions(it, decl.fullName) }
                val values =
                    decl.properties
                        .asSequence()
                        .filter { it.visibility == KVisibility.PUBLIC }
                        .mapNotNull { mapProperty(decl.fullName, it, jvmOwnerIsStatic = false) }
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
                    // does not cover; leaving it empty means ModuleFacadeRuntimeBacking safely SKIPS a companion
                    // member rather than guessing a host that is not actually correct.
                    jvmFacadeInternalName =
                        when {
                            decl.isCompanion -> ""
                            pkg.isEmpty() -> simpleName
                            else -> "${pkg.replace('.', '/')}/$simpleName"
                        },
                )
            }
        }

    /**
     * Maps one Kotlin function to one [Scala3DefDef], the SINGLE shared mapping point for all three
     * routings (top-level facade, class member, object member).
     *
     * Phase 6 (06-05): when [fn] carries an [KFunctionDecl.extensionReceiver], it becomes parameter
     * clause 1 of the resulting [Scala3DefDef] ([Scala3DefDef.receiverParam]) — validated by the exact
     * same [Scala3TypeMapping.unrepresentableReason] machinery as every other type reference, so a
     * generic (applied) receiver type is rejected here for free, not specially handled. There is
     * deliberately NO grouping of same-receiver functions: 06-RESEARCH.md Pattern 2 measured that Scala 3
     * itself desugars `extension (x: T) { ... }` clauses into independent DEFDEFs before pickling, so one
     * Kotlin extension function maps to one independent [Scala3DefDef], exactly as any other function.
     * This is also why two same-named extension functions declared on different receiver types are
     * intentionally BOTH emitted as sibling members of their owner — that is exactly the Scala 3 overload
     * shape EXT-02 requires, and collapsing them here would silently drop one.
     *
     * Phase 8 (08-05): [jvmOwnerIsStatic] is passed IN by the caller, because this function cannot tell the
     * three routings apart from [fn] alone -- true for a file-facade member (08-02: a static on the real
     * Kotlin host class), false for a plain object's member (08-02: an INSTANCE method reached through
     * `INSTANCE`), and false-but-irrelevant for a class/enum member (no module-class forwarder is ever
     * built for a root class's own methods).
     */
    /**
     * Maps one Kotlin function/method to Scala 3 `DefDef`s: the ordinary, unchanged full-arity one, PLUS
     * (FIDELITY-01, default-value half) one extra SYNTHESIZED overload per member of a strict TRAILING run
     * of Kotlin default-valued parameters, each one Scala-callable with that many fewer trailing arguments
     * — `kettle-tasty-emitter`'s runtime backing gives each a real forwarding body that computes kotlinc's
     * own `<name>$default` mask and `INVOKESTATIC`s it (`DefaultArgumentGroundTruthTest` measures that
     * ABI). Returns `emptyList()` on refusal (mirrors the old `mapFunction(...): Scala3DefDef?` returning
     * null — every call site now `flatMap`s instead of `mapNotNull`s).
     *
     * The trailing run gets one overload per dropped suffix length; DEFARG-02 additionally gives each
     * SINGLE defaulted parameter that is NOT in the trailing run one extra overload dropping only itself
     * (`fun f(a: Int, b: Int = 1, c: Int)` becomes callable as `f(a, c)` / `f(a = .., c = ..)`, with `b`
     * holding kotlinc's real default). Two deliberate exclusions remain: a defaulted parameter INSIDE the
     * trailing run gets no single-drop sibling (the trailing-run overloads already cover it, and a sibling
     * would collide on erasure with one of them); and only ONE omission per call is representable —
     * arbitrary-subset omission still needs a real Scala default-getter/expression translator, deferred
     * v2+. ABSTRACT members (`fn.isAbstract`) get no extra overloads either — no real body exists to own a
     * `$default` forwarder for. An extension receiver or a context parameter also suppresses the extra
     * overloads (the existing exclusion guard below, inherited unchanged by DEFARG-02): kotlinc's
     * `$default` leading-parameter shape for those combinations was not part of
     * `DefaultArgumentGroundTruthTest`'s measurement, so rather than guess, Kettle degrades to the
     * pre-existing behaviour (full-arity method only, defaults unrepresented) for exactly those functions.
     * A synthesized overload whose JVM-erased signature collides with an existing overload of the same
     * name is refused per-overload by `resolveDefaultOverloadCollisions` (the module still compiles).
     */

    /**
     * FIDELITY-02: drops a synthesized operator-alias [Scala3DefDef] (`operatorAlias != null`, never a
     * real, ordinarily-named one) whose (name, receiver type, parameter types) signature collides with an
     * earlier entry already produced for the SAME owner, keeping the earlier entry and refusing the later
     * one as [UnsupportedConstruct.MEMBER_NAME_COLLISION] rather than emitting a duplicate-signature TASTY
     * member (a real scalac double-definition error at the CONSUMER'S compile time, not Kettle's own).
     *
     * The only realistic collision is two DIFFERENT Kotlin operator functions of the same owner mapping to
     * the SAME Scala alias name with the SAME parameter types — e.g. both `get(Int)` and `invoke(Int)`
     * alias to `apply(Int)`. An ordinary, plain-Kotlin-named method can never coincidentally collide with a
     * symbolic alias (`+`, `-`, ...): those characters are not legal Kotlin identifiers. Kotlin itself
     * already rejects two members sharing (name, erased parameter types), so a non-alias entry never needs
     * dropping here — this function only ever removes an alias, never original user code.
     */
    private fun resolveOperatorAliasCollisions(
        methods: List<Scala3DefDef>,
        ownerFullName: String,
    ): List<Scala3DefDef> =
        context(KSourceLocation.UNKNOWN) {
            val seenSignatures = mutableSetOf<Triple<String, Scala3TypeRef?, List<Scala3TypeRef>>>()
            return methods.mapNotNull { method ->
                val signature = Triple(method.name, method.receiverParam?.type, method.params.map { it.type })
                if (!seenSignatures.add(signature) && method.operatorAlias != null) {
                    refuse(
                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                        "operator alias",
                        "$ownerFullName.${method.name}",
                        "the Scala alias '${method.name}' for Kotlin operator '${method.operatorAlias}' collides " +
                            "with another already-mapped member of the same signature on the same owner; the " +
                            "alias is skipped, the original plain-named Kotlin method is unaffected",
                    )
                    null
                } else {
                    method
                }
            }
        }

    /**
     * DEFARG-02's mandatory erased-signature collision guard. Two Scala overloads whose JVM-erased
     * parameter lists are identical cannot both exist on one class; emitting both produces ambiguous or
     * outright invalid bytecode. Removes any SYNTHESIZED default overload (`defaultForward != null`)
     * whose [JvmErasure.overloadKey] duplicates an earlier entry's, and refuses it with a located
     * diagnostic -- skip with warning, never abort (`.planning/STATE.md`).
     *
     * Deliberately compares JVM ERASURE, not `Scala3TypeRef` structural equality the way
     * [resolveOperatorAliasCollisions] does: two structurally distinct Scala3TypeRefs can erase
     * identically (a type-parameter reference and `Any`, `Box[String]` and `Box[Int]`), and only the
     * erased form determines whether the JVM accepts both methods.
     */
    context(location: KSourceLocation)
    private fun resolveDefaultOverloadCollisions(
        defs: List<Scala3DefDef>,
        ownerFullName: String,
    ): List<Scala3DefDef> {
        tailrec fun loop(
            remaining: List<Scala3DefDef>,
            seen: Set<String>,
            kept: List<Scala3DefDef>,
        ): List<Scala3DefDef> {
            if (remaining.isEmpty()) return kept
            val def = remaining.first()
            val key = JvmErasure.overloadKey(def)
            return when {
                key !in seen -> {
                    loop(remaining.tail(), seen + key, kept + def)
                }

                def.defaultForward == null -> {
                    // A collision between two REAL, user-declared members is a pre-existing condition this
                    // guard deliberately does not change behaviour for -- keep the prior shape.
                    loop(remaining.tail(), seen, kept + def)
                }

                else -> {
                    refuse(
                        UnsupportedConstruct.DEFAULT_ARGUMENT,
                        "function",
                        "$ownerFullName.${def.name}",
                        "omitting its defaulted parameter would produce the JVM signature $key, which another " +
                            "overload of the same name already occupies; that specific overload is skipped and " +
                            "the parameter must be supplied explicitly",
                    )
                    loop(remaining.tail(), seen, kept)
                }
            }
        }

        return loop(defs, emptySet(), emptyList())
    }

    private fun mapFunction(
        ownerFullName: String,
        fn: KFunctionDecl,
        jvmOwnerIsStatic: Boolean = true,
    ): List<Scala3DefDef> =
        nullable {
            context(fn.location) {
                val fullName = "$ownerFullName.${fn.name}"

                // FUTURE-01 (found 2026-08-29, previously an UNUSED registry entry -- reified functions were
                // silently mapped as ordinary generic methods with no refusal at all): a `reified` type parameter
                // is achieved ENTIRELY by kotlinc inlining the function's SOURCE at every call site; its own
                // separately-compiled fallback method (kept for Java interop) carries no runtime type info a Scala
                // caller could ever supply, so calling it directly -- unavoidable, since Scala cannot inline Kotlin
                // source -- throws at runtime (measured: a real InvocationTargetException) rather than doing
                // anything useful. Refused here, before any other mapping, so the whole function is excluded from
                // TASTY with a located, categorised warning instead of being silently exposed as a runtime trap.
                if (fn.typeParameters.any { it.isReified }) {
                    refuseAndAbort(
                        UnsupportedConstruct.REIFIED_TYPE_PARAMETER,
                        "function",
                        fullName,
                        "has a reified type parameter -- only reachable via kotlinc's own source inlining, which " +
                            "a Scala caller can never trigger; the compiled fallback method has no representable " +
                            "runtime shape",
                    )
                }

                // 08-06: a method-level type parameter is now representable -- 08-03 measured the DEFDEF-level
                // TYPEPARAM's flags match constructorLevelTypeParam's shape exactly (no PRIVATE/LOCAL/variance), so
                // Scala3TreePickler needs no new writer, only this mapper-gate change. Reuse mapTypeParam, which
                // already refuses+diagnoses an unrepresentable bound or a multiple-upper-bounds shape via the 08-04
                // registry. Kotlin method type parameters are always KVariance.INVARIANT (declaration-site variance
                // is a class-level construct in Kotlin), so mapVariance needs no special-casing here.
                val mappedTypeParams = mutableListOf<Scala3TypeParam>()
                for (param in fn.typeParameters) {
                    val mapped =
                        mapTypeParam(
                            fullName,
                            param,
                            ownerIsMethod = true,
                        ) ?: return emptyList()
                    mappedTypeParams += mapped
                }
                if (fn.isOutOfScope) {
                    refuseAndAbort(
                        UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE,
                        "function",
                        fullName,
                        "uses parameter kinds ${fn.skippedParameterKinds}, which Kettle cannot represent",
                    )
                }
                if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(fn.name)) {
                    refuseAndAbort(
                        UnsupportedConstruct.NON_IDENTIFIER_NAME,
                        "function",
                        fullName,
                        "name is not a plain identifier",
                    )
                }

                // VALCLASS-01 (Phase 17): a table-stakes `@JvmInline value class` at a DIRECT non-nullable return
                // position erases to its underlying primitive/String; every other value-class shape (generic,
                // nullable, non-primitive underlying, nested) falls through to the unchanged unrepresentableReason
                // refusal.
                val erasedReturn = Scala3TypeMapping.tableStakesValueClassUnderlying(fn.returnType)
                val returnTypeReason =
                    if (erasedReturn != null) null else Scala3TypeMapping.unrepresentableReason(fn.returnType)
                if (returnTypeReason != null) {
                    refuseAndAbort(
                        Scala3TypeMapping.unrepresentableConstruct(fn.returnType)!!,
                        "function",
                        fullName,
                        returnTypeReason,
                    )
                }

                // CTXREC-01 (Phase 10): Kotlin context parameters become a leading Scala 3 `using` clause. Each is
                // gated by the same representability machinery every other parameter gets -- an unrepresentable
                // context type refuses the whole function with a diagnostic rather than emitting a broken clause.
                // 10-02 measured EXTENSION_WITH_USING_IS_REPRODUCIBLE == true: the context+extension-receiver
                // combination needs no refusal here -- real scalac's own using-clause TASTY shape for it is exactly
                // what Kettle's existing receiverClause/splitClause/clause pickler machinery already produces once
                // a leading context clause is prepended (10-03-SUMMARY.md).
                val contextParams =
                    fn.contextParameters.map { (name, type) ->
                        if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(name)) {
                            refuseAndAbort(
                                UnsupportedConstruct.NON_IDENTIFIER_NAME,
                                "contextual function",
                                fullName,
                                "its context parameter name '$name' is not a plain identifier",
                            )
                        }
                        val reason = Scala3TypeMapping.unrepresentableReason(type)
                        if (reason != null) {
                            refuseAndAbort(
                                Scala3TypeMapping.unrepresentableConstruct(type)!!,
                                "contextual function",
                                fullName,
                                reason,
                            )
                        }
                        Scala3Param(name, type.toScala3())
                    }

                var receiverParam: Scala3Param? = null
                val receiver = fn.extensionReceiver
                if (receiver != null) {
                    // Same machinery as every other type reference: a generic (applied) receiver type such as
                    // `Either<A, B>` is rejected here, not specially handled (06-RESEARCH.md Pitfall 3 — this is a
                    // pre-existing Phase 3/4 limit, not new Phase 6 scope).
                    val receiverReason = Scala3TypeMapping.unrepresentableReason(receiver.type)
                    if (receiverReason != null) {
                        refuseAndAbort(
                            Scala3TypeMapping.unrepresentableConstruct(receiver.type)!!,
                            "extension function",
                            fullName,
                            receiverReason,
                        )
                    }
                    if (fn.valueParameters.any { it.name == receiver.name }) {
                        refuseAndAbort(
                            UnsupportedConstruct.MEMBER_NAME_COLLISION,
                            "extension function",
                            fullName,
                            "its receiver name '${receiver.name}' collides with one of its own parameters",
                        )
                    }
                    receiverParam = Scala3Param(receiver.name, receiver.type.toScala3())
                }

                val params = mutableListOf<Scala3Param>()
                var valueClassMangledHost = erasedReturn != null
                for ((name, type) in fn.valueParameters) {
                    // VALCLASS-01: same direct-position erase as the return type above.
                    val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(type)
                    val reason = if (erased != null) null else Scala3TypeMapping.unrepresentableReason(type)
                    if (reason != null) {
                        refuseAndAbort(
                            Scala3TypeMapping.unrepresentableConstruct(type)!!,
                            "function",
                            fullName,
                            reason,
                        )
                    }
                    if (erased != null) valueClassMangledHost = true
                    params += Scala3Param(name, erased ?: type.toScala3())
                }

                // VALCLASS-01: a value-class-mangled function with a Kotlin default parameter is a documented narrow
                // gap -- the reduced-arity default overload would need its own mangled-name resolution AND kotlinc's
                // `<name>$default` is itself mangled; deferred. Refuse the whole function with a located diagnostic
                // rather than emit a forwarder that cannot resolve.
                if (valueClassMangledHost && fn.valueParameters.any { it.hasDefault }) {
                    refuseAndAbort(
                        UnsupportedConstruct.VALUE_CLASS,
                        "function",
                        fullName,
                        "takes or returns a @JvmInline value class AND has a default-valued parameter; the " +
                            "name-mangled reduced-arity overload is not yet representable",
                    )
                }

                // VALCLASS-01: an `Any`/type-parameter RETURN position stays refused even when a parameter erased.
                // Measured (17-01 `BOX_VS_ERASE_MATRIX`): `fun asAny(m: Meters): Any` compiles to
                // `asAny-WBzxQrk(D)Ljava/lang/Object;` -- the parameter erases to `D`, but the returned value class
                // is BOXED (`box-impl`) up to `Object`. Erase-everywhere cannot represent that box (the consumer
                // would receive a phantom `kettle.sample.Meters` instance typed `Any`), so the whole function is
                // refused with a located diagnostic rather than shipped with a value-class-name leak at runtime.
                if (valueClassMangledHost && (fn.returnType.dottedName == "kotlin.Any" || fn.returnType.isTypeParameterRef)) {
                    refuseAndAbort(
                        UnsupportedConstruct.VALUE_CLASS,
                        "function",
                        fullName,
                        "takes or returns a @JvmInline value class AND returns kotlin.Any / a type parameter; the " +
                            "returned value class is boxed to a name it cannot be given in TASTY",
                    )
                }

                // Scala3DefDef's 10-03 invariants THROW on a collision; a throw inside the mapper is not a
                // diagnostic, it aborts the whole module. Refuse explicitly, in the mapper's own established
                // refuse-and-return-null style, before ever constructing the Scala3DefDef.
                if (contextParams.any { cp -> params.any { it.name == cp.name } } ||
                    (receiverParam != null && contextParams.any { it.name == receiverParam.name })
                ) {
                    refuseAndAbort(
                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                        "contextual function",
                        fullName,
                        "one of its context parameter names collides with its receiver or one of its own parameters",
                    )
                }

                val primary =
                    Scala3DefDef(
                        name = fn.name,
                        returnType = erasedReturn ?: fn.returnType.toScala3(),
                        typeParams = mappedTypeParams,
                        receiverParam = receiverParam,
                        contextParams = contextParams,
                        params = params,
                        hasParamClause = true,
                        jvmOwnerInternalName = fn.jvmOwnerInternalName,
                        jvmOwnerIsStatic = jvmOwnerIsStatic,
                        valueClassMangledHost = valueClassMangledHost,
                        isAbstract = fn.isAbstract,
                        jvmMethodName = fn.jvmMethodName,
                    )

                // FIDELITY-01's default-value overloads: non-abstract, no context parameter, and EITHER no
                // extension receiver OR a JVM-static owner (DEFAULTBRIDGE-01, 39-02). `jvmOwnerIsStatic` is only
                // ever `true` at `mapFile`'s own top-level-function call site (file-facade members are JVM statics,
                // 08-02 measured fact) -- so this admits exactly a top-level/file-facade extension function (the
                // real `kotlinx-datetime` `TimeZoneKt.atStartOfDayIn`-style shape) while deliberately continuing to
                // exclude a class/object/companion-MEMBER extension function (`jvmOwnerIsStatic == false` at every
                // other call site), whose combination with `LOAD_LEADING_PARAM` (39-01) does not by itself
                // correctly represent a separate object-instance dispatch receiver -- confirmed unchanged by
                // `DefaultArgumentMappingTest`'s own class-member-extension-function exclusion test (SC4). This
                // mirrors FIDELITY-02's operator alias (below), RELAXED as of 22-02 in the analogous direction: an
                // extension receiver no longer blocks it either -- only `isAbstract`/a context parameter still do.
                // `params`/`fn.valueParameters` are the same length and order (the loop above builds `params` by
                // iterating `fn.valueParameters` 1:1), so index-aligning them is safe.
                if (fn.isAbstract || contextParams.isNotEmpty()) {
                    return listOf(primary)
                }
                val forwarders = mutableListOf<Scala3DefDef>()

                if (receiverParam == null || jvmOwnerIsStatic) {
                    // FIDELITY-01 (default-value half): a strict TRAILING run of Kotlin default-valued value
                    // parameters gets one extra Scala-callable overload per dropped suffix length.
                    var trailingDefaultRun = 0
                    for (param in fn.valueParameters.asReversed()) {
                        if (!param.hasDefault) break
                        trailingDefaultRun++
                    }
                    if (trailingDefaultRun > 0) {
                        forwarders +=
                            (1..trailingDefaultRun).map { dropCount ->
                                val keepCount = params.size - dropCount
                                val droppedParams = params.subList(keepCount, params.size).toList()
                                val mask = (keepCount until params.size).sumOf { 1 shl it }
                                primary.copy(
                                    params = params.subList(0, keepCount).toList(),
                                    defaultForward = Scala3DefaultForward(droppedParams = droppedParams, mask = mask),
                                )
                            }
                    }

                    // DEFARG-02: a single defaulted parameter that is NOT part of the trailing default run gets one
                    // extra overload dropping only itself. Scope is deliberately exactly this (14-CONTEXT.md): ONE
                    // non-trailing parameter at a time, never an arbitrary subset -- arbitrary-subset omission needs
                    // real Scala default-getters (HASDEFAULT + DEFAULTGETTER), which would require new
                    // Scala3TreePickler work and is deferred v2+. A parameter INSIDE the trailing run is deliberately
                    // excluded here: it is already covered by the trailing-run overloads above, and synthesizing a
                    // single-drop sibling for it would collide on erasure with one of them (e.g. `sum3(a, b = 10,
                    // c = 100)`: drop-b and drop-c both erase to `(II)I`).
                    val trailingRunStart = params.size - trailingDefaultRun
                    (0 until trailingRunStart).filter { fn.valueParameters[it].hasDefault }.forEach { index ->
                        forwarders +=
                            primary.copy(
                                params = params.filterIndexed { i, _ -> i != index },
                                defaultForward =
                                    Scala3DefaultForward(
                                        droppedParams = listOf(params[index]),
                                        mask = 1 shl index,
                                    ),
                            )
                    }
                }

                // FIDELITY-02: a Kotlin `operator`-flagged function whose name matches a recognized Scala operator
                // convention (measured by javap: the compiled JVM method name is UNCHANGED by `operator`, e.g.
                // `plus`/`get`/`invoke` -- Scala instead relies on the METHOD NAME matching its own symbolic/
                // `apply`/`update` conventions) gets one extra alias forwarding to the real, unchanged, plain-named
                // method. Deliberately excludes `contains` (Scala already calls a plain-named `contains` method
                // directly, no alias needed) and `compareTo`/`rangeTo`/`plusAssign`-style compound-assignment
                // operators (a different Scala mechanism -- `Ordered`, `Range`, `var`-rebinding -- not a simple
                // rename; a separate, larger problem if ever revisited).
                // VALCLASS-01: an operator alias forwarding to a name-mangled value-class method is out of
                // table-stakes scope (the alias would need the same .class-scan resolution); skip it.
                if (fn.isOperator && !valueClassMangledHost) {
                    OPERATOR_ALIAS_MAP[fn.name]?.let { aliasName ->
                        // Scala 3's prefix-unary convention (`-v`, `!v`) requires the method be declared with NO
                        // parameter clause AT ALL -- `def unary_-: Vec`, never `def unary_-(): Vec` -- ground-truth
                        // measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary alias
                        // rejects bare prefix syntax ("method unary_- ... must be called with () argument"),
                        // forcing callers to write `v.unary_-()` explicitly instead. This mirrors the SAME
                        // hasParamClause = false idiom CaseClassSynthesis/EnumSynthesis already use for their own
                        // genuinely-nullary synthesized members (toString/hashCode/productArity/...) -- every OTHER
                        // Kotlin-derived member, including this SAME function's own primary plain-named copy, keeps
                        // hasParamClause = true unconditionally (Kotlin call syntax always uses explicit parens,
                        // even for a zero-arg method).
                        val isUnaryAlias = aliasName.startsWith("unary_")
                        forwarders +=
                            primary.copy(
                                name = aliasName,
                                operatorAlias = fn.name,
                                hasParamClause = !isUnaryAlias,
                            )
                    }
                }

                // COMPANION-02: an @JvmName-renamed declaration is reachable in real Kotlin bytecode under a name the
                // Kotlin source never spells (http4k's `@JvmName("create") operator fun invoke`). Expose that REAL name as
                // an additional, ordinarily-named Scala member pointing at the SAME declaration -- without this, `create`
                // is absent from the derived .tasty's own names table and a Scala consumer's `Response.create(...)` fails
                // to COMPILE, not merely at runtime (38-RESEARCH.md, measured). Deliberately NOT gated on `fn.isOperator`:
                // @JvmName divergence is independent of the operator modifier.
                fn.jvmMethodName?.let { realJvmName ->
                    forwarders += primary.copy(name = realJvmName)
                }

                // DEFARG-02: refuse any synthesized overload whose JVM-erased signature collides with an earlier
                // entry of the same name (e.g. `fun clash(a, b = 1, c, d = 2)` -- drop-d and drop-b both erase to
                // `(III)`). Done here, with this function's own precise `fn.location`, so a single-declaration
                // collision names the function's real source line; the same pass is also chained at every mapped-
                // function call site to catch a cross-declaration collision.
                resolveDefaultOverloadCollisions(listOf(primary) + forwarders, ownerFullName)
            }
        }.orEmpty()

    private fun mapProperty(
        ownerFullName: String,
        prop: KPropertyDecl,
        jvmOwnerIsStatic: Boolean = true,
    ): Scala3ValDef? =
        nullable {
            context(prop.location) {
                val fullName = "$ownerFullName.${prop.name}"
                val reason = Scala3TypeMapping.unrepresentableReason(prop.type)
                if (reason != null) {
                    refuseAndAbort(
                        Scala3TypeMapping.unrepresentableConstruct(prop.type)!!,
                        "property",
                        fullName,
                        reason,
                    )
                }
                Scala3ValDef(
                    prop.name,
                    prop.type.toScala3(),
                    jvmOwnerInternalName = prop.jvmOwnerInternalName,
                    jvmOwnerIsStatic = jvmOwnerIsStatic,
                    isMutable = prop.isMutable,
                    // ABSTRACT-01 (Phase 32): `prop.isAbstract` was NOT read anywhere in this mapper before this
                    // change -- thread it into the constructed Scala3ValDef.
                    isAbstract = prop.isAbstract,
                    jvmGetterName = prop.jvmGetterName,
                    jvmFieldName = prop.jvmFieldName,
                )
            }
        }

    context(ownerLocation: KSourceLocation)
    private fun mapTypeParam(
        ownerFullName: String,
        param: KTypeParam,
        ownerIsClass: Boolean = false,
        ownerIsMethod: Boolean = false,
    ): Scala3TypeParam? =
        nullable {
            val variance = mapVariance(param.variance)

            val remainingBounds =
                param.upperBounds.filter { bound ->
                    val reason = Scala3TypeMapping.unrepresentableReason(bound)
                    if (reason != null) {
                        refuse(
                            Scala3TypeMapping.unrepresentableConstruct(bound)!!,
                            "type parameter",
                            "$ownerFullName.${param.name}",
                            reason,
                        )
                        throw Break()
                    }
                    bound.toScala3().dottedName != "java.lang.Object"
                }

            // BOUNDS-01 (Phase 15): a type parameter with 2+ representable upper bounds becomes a Scala 3
            // intersection bound (`T <: A & B`) -- the first bound in `upperBound`, bounds 2..n in
            // `additionalUpperBounds`. The `0 -> Any` and `1 -> single` behaviours fall straight out: `drop(1)`
            // on a 0- or 1-element list is empty. The per-bound `unrepresentableReason` refusal in the
            // `remainingBounds` filter above still refuses a multi-bound with one unrepresentable bound.
            val mapped = remainingBounds.map { it.toScala3() }

            // BOUNDS-02 (Phase 16, 16-03): `classLevelTypeParam` (untouched here; the tag fix is deferred to
            // v2 -- 16-PROTOTYPE-FINDINGS.md "Open Question 1 resolved") writes the tree-position `APPLIEDtpt`
            // (162) tag for ANY class-level APPLIED upper bound (e.g. `Comparable<T>`), where real scalac's
            // class-level `TYPEBOUNDS` hi-slot expects the semantic `APPLIEDtype` (161) tag -- causing
            // `scala.MatchError: 162` while a real Scala consumer unpickles the class. This is general to any
            // applied class-level bound, self-referential or not -- refuse the WHOLE clause (not just the
            // applied component) rather than emit a broken-for-consumers shape, per the user's 2026-09-03
            // refuse-and-defer decision (mirrors BOUNDS-01, Phase 15). A class-level bound consisting ONLY of
            // plain (non-applied) traits is unaffected (Phase 15's shipped shape). METHOD-level owners are
            // handled by a SEPARATE, narrower self-reference guard below -- an applied method-level bound that
            // does NOT reference its own type parameter (e.g. a sibling-typed bound `U : V`) is fine.
            if (ownerIsClass) {
                val appliedBound = mapped.firstOrNull { it.isApplied }
                if (appliedBound != null) {
                    refuse(
                        UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND,
                        "type parameter",
                        "$ownerFullName.${param.name}",
                        "class-level bound '$appliedBound' has type arguments; Kettle cannot yet emit this " +
                            "shape for a real Scala consumer (BOUNDS-02 residual, v2)",
                    )
                    throw Break()
                }
            }

            // BOUNDS-02 (Phase 16, 16-03) / FBOUND-01 (Phase 37, plans 37-05/37-06): a METHOD-level type
            // parameter whose own upper bound transitively references itself (`fun <T : Comparable<T>>
            // maxOf(...)`) USED to hit Phase 15's own Problem B (`15-02-SUMMARY.md`): `JvmErasure` erased the
            // bounded method type-param to `Object` in the module-facade forwarder's descriptor, mismatching
            // kotlinc's real, bound-erased method. Plan 37-05 fixed this for the SINGLE-bound case: a
            // `typeParamBounds: Map<String, Scala3TypeRef>` threaded into the bound-aware `descriptorOf`/
            // `JvmErasure.descriptorOf` duplicate pair, via `def.typeParams.associate { it.name to
            // it.upperBound }` at `RuntimeBackingSpec`'s method-forwarder call site, now erases a single bound
            // to that bound's OWN raw erasure (`Ljava/lang/Comparable;`), matching kotlinc's real
            // `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` descriptor -- confirmed by
            // fresh kotlinc+javap ground truth. The single-bound case is therefore SUPPORTED as of Phase 37
            // (FBOUND-01); the guard below is narrowed, not deleted, to `remainingBounds.size > 1`.
            //
            // The MULTI-bound case (`where T : Comparable<T>, T : Serializable`) remains refused -- NOT because
            // of Object erasure anymore, but because Kotlin erases a multi-bound method type parameter to its
            // FIRST bound while Scala's `TypeErasure.erasedGlb` uses a lexicographic tie-break
            // (`Comparable & Serializable` -> `Serializable` in Scala, `Comparable` in Kotlin) -- a real,
            // still-unfixed descriptor divergence (`15-02-SUMMARY.md` "Problem A", descoped to v2). Do NOT fix
            // `TypeErasure.erasedGlb`'s ordering (that is v2, `REQUIREMENTS.md` § v2+ BOUNDS-01 residual).
            // `FBoundedMethodTypeParamNarrowingTest` pins this exact boundary -- do not widen or delete this
            // guard without updating that test's own KDoc first.
            //
            // A SIBLING-typed bound (Arrow's `Atomic.update <V, U: V, R>` -- U's bound is V, not U) is NOT
            // self-referential and must NOT be refused; `boundReferencesTypeParam` below only matches when
            // `param.name` itself appears, transitively, inside one of `param`'s own upper bounds' type
            // arguments -- untouched by this narrowing.
            if (ownerIsMethod && remainingBounds.size > 1 &&
                remainingBounds.any { boundReferencesTypeParam(it, param.name) }
            ) {
                refuseAndAbort(
                    UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER,
                    "type parameter",
                    "$ownerFullName.${param.name}",
                    "the method type parameter has MULTIPLE upper bounds and one of them references itself; " +
                        "Kotlin erases a multi-bound to its FIRST bound while Scala's TypeErasure.erasedGlb " +
                        "uses a lexicographic tie-break, so Kettle's forwarder descriptor cannot match " +
                        "kotlinc's (BOUNDS-02 residual / 15-02-SUMMARY.md 'Problem A', v2). The SINGLE-bound " +
                        "case is supported as of Phase 37 (FBOUND-01).",
                )
            }

            // Phase 31's enclosing-class-type-parameter-bound refuse (ENCLOSING_CLASS_TYPE_PARAM_BOUND) lived
            // here. Phase 37 (LENS-01) removed it: the pickler crash it guarded is fixed -- Scala3TreePickler
            // .defDef now threads its real enclosing Scala3ClassDef through selfAwareConstructorLevelTypeParam,
            // so a method type parameter bounded by an enclosing class type parameter emits a real
            // TYPEREF -> THIS -> TYPEREF <owner> chain. The corresponding UnsupportedConstruct enum entry is
            // RETAINED but unused, per UnsupportedFeature.kt's retained-but-unused convention.

            return Scala3TypeParam(
                name = param.name,
                variance = variance,
                upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY,
                additionalUpperBounds = mapped.drop(1),
            )
        }

    /** True when [bound] transitively refers to the type parameter named [paramName] in one of its own type arguments. */
    private fun boundReferencesTypeParam(
        bound: KTypeRef,
        paramName: String,
    ): Boolean =
        bound.typeArguments.any { arg ->
            (arg.isTypeParameterRef && arg.simpleName == paramName) || boundReferencesTypeParam(arg, paramName)
        }

    private fun mapVariance(variance: KVariance): Scala3Variance =
        when (variance) {
            KVariance.INVARIANT -> Scala3Variance.INVARIANT
            KVariance.IN -> Scala3Variance.CONTRAVARIANT
            KVariance.OUT -> Scala3Variance.COVARIANT
        }

    context(location: KSourceLocation)
    private fun refuse(
        construct: UnsupportedConstruct,
        kind: String,
        fullName: String,
        reason: String?,
    ) {
        if (reason != null) {
            unsupported += UnsupportedFeature(construct, kind, fullName, reason, location)
        }
    }

    context(_: BreakContext, location: KSourceLocation)
    private fun refuseAndAbort(
        construct: UnsupportedConstruct,
        kind: String,
        fullName: String,
        reason: String,
    ): Nothing {
        unsupported += UnsupportedFeature(construct, kind, fullName, reason, location)
        throw Break()
    }
}

fun <T> List<T>.tail() = drop(1)
