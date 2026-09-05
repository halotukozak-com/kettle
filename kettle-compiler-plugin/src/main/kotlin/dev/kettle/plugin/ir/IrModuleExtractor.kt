package dev.kettle.plugin.ir

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import org.jetbrains.kotlin.backend.jvm.lower.getFileClassInfo
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeAlias
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.types.Variance

// DEFARG-03, secondary ctor scope: refuse (14-DEFARG-VERDICT.md)

/**
 * Reads a finished Kotlin IR module into the language-neutral [KModule] the mapper consumes.
 *
 * Runs from `IrGenerationExtension.generate`, i.e. after Fir2Ir and BEFORE any JVM lowering. Two
 * consequences this class depends on (03-RESEARCH.md Pattern 3 / Pitfall A):
 *  - `IrFile.declarations` holds top-level functions and properties DIRECTLY; the `FooKt` facade class
 *    does not exist yet, so there is nothing to detect or unwrap
 *  - no `.class` file has been written, so nothing here may touch compiler output
 *
 * Nothing in the returned model references `org.jetbrains.kotlin.*` — that is the whole point of the
 * seam, and `:kettle-model:checkModelPurity` enforces it from the other side.
 *
 * javap-resolved accessor names used by type navigation here (03-RESEARCH.md Pitfall B: training data
 * predates the 2.2/2.3 parameter-API migration, so these were re-verified against the resolved
 * `kotlin-compiler-2.4.0.jar` during 03-04 planning/execution rather than assumed):
 *  - `org.jetbrains.kotlin.ir.types.IrTypesKt.getClassifierOrNull/getClassOrNull` -> Kotlin properties
 *    `IrType.classifierOrNull` / `IrType.classOrNull`
 *  - `org.jetbrains.kotlin.ir.types.IrTypeUtilsKt.isNullable(IrType)` -> `IrType.isNullable()`
 *  - `org.jetbrains.kotlin.ir.util.AdditionalIrUtilsKt.getClassIdOrFail(IrClass)` /
 *    `getPackageFqName(IrClass)` -> `IrClass.classIdOrFail` (used instead of a manual parent-chain walk)
 *  - `org.jetbrains.kotlin.name.ClassId.getPackageFqName()` / `getRelativeClassName()` -> package and
 *    (dot-joined, nesting-aware) simple name
 *  - `org.jetbrains.kotlin.ir.types.IrTypesKt.getTypeOrNull(IrTypeArgument)` -> `IrTypeArgument.typeOrNull`,
 *    `null` for a star projection (`*`), which Phase 3 has no [KTypeRef] shape for and so drops
 *  - `IrOverridableDeclaration<S>.isFakeOverride` and `IrOverridableMember.getModality()` are members
 *    directly on `IrSimpleFunction`/`IrProperty` (both implement `IrOverridableDeclaration`) — no
 *    top-level `isFakeOverride` extension exists in 2.4.0, so the training-data name was wrong, not just
 *    stale; use the member directly
 *  - `org.jetbrains.kotlin.ir.util.IrUtilsKt.isInterface(IrClass)` exists but is named distinctly here
 *    ([isInterfaceType]) as instructed, so an accidental import of Kotlin's own extension cannot shadow it
 *
 * Phase 4 additions (04-03): a class's primary-constructor parameters are now always extracted into
 * [KClassDecl.primaryConstructorParams] (needed by Phase 5's sealed subtypes, not just data classes);
 * `IrClass.isData` is read straight into [KClassDecl.isData]; `ClassKind.ENUM_CLASS` no longer throws and
 * its [IrEnumEntry] declarations are read into [KClassDecl.enumEntries]. Kotlin's own synthetic
 * data-class members (`equals`/`hashCode`/`toString` when Fir2Ir-generated, `copy`, `componentN`) and enum
 * statics (`values`/`valueOf`/`entries`) are deliberately excluded — Kettle synthesizes the Scala-shaped
 * equivalents fresh instead of copying Kotlin's, which differ in name, arity convention and protocol
 * surface (04-RESEARCH.md "Kotlin Data Class IR Shape"). The synthesized-vs-user-authored discriminator
 * for equals/hashCode/toString was measured, not assumed, against a real kotlinc — see
 * [DataClassIrOriginTest][dev.kettle.plugin.DataClassIrOriginTest].
 *
 * Phase 6 addition (06-04, EXT-01): the `ExtensionReceiver`-kind parameter is now represented via
 * [KFunctionDecl.extensionReceiver] instead of being routed into `skippedParameterKinds` — see
 * [extractFunction] and [receiverName].
 *
 * Phase 10 addition (10-04, CTXREC-01): the `Context`-kind parameter is now ALSO represented, via
 * [KFunctionDecl.contextParameters], elevated from `skippedParameterKinds` exactly the way
 * [KFunctionDecl.extensionReceiver] was elevated in Phase 6. As of Phase 10, `skippedParameterKinds` is
 * therefore populated for NO kind the extractor ever produces — it is retained purely as a general escape
 * hatch, reachable in practice only from a hand-built [KFunctionDecl]. `DispatchReceiver` remains
 * deliberately ignored unconditionally, which is already exactly correct for a member extension function
 * (it carries BOTH a DispatchReceiver for the enclosing class's implicit `this` AND an ExtensionReceiver
 * for the extended type — measured by
 * [ExtensionReceiverIrProbeTest][dev.kettle.plugin.ExtensionReceiverIrProbeTest]).
 */
class IrModuleExtractor {
    companion object {
        private val COMPONENT_N = Regex("^component[0-9]+$")
        private val DATA_CLASS_OVERRIDABLE = setOf("equals", "hashCode", "toString")
        private val ENUM_SYNTHETIC_NAMES = setOf("values", "valueOf", "entries")

        // Measured against a real kotlinc, not assumed (04-RESEARCH.md Open Question 1) — see
        // dev.kettle.plugin.DataClassIrOriginTest.SYNTHESIZED_MEMBER_ORIGIN_NAME, which this string must
        // never drift apart from unnoticed.
        private const val SYNTHESIZED_MEMBER_ORIGIN = "GENERATED_DATA_CLASS_MEMBER"

        /** Kettle's synthesized extension-receiver name when Kotlin's own IR name is not a legal identifier. */
        const val RECEIVER_BASE_NAME: String = "self"

        /** Kettle's synthesized name for an `inner class`'s folded-in outer-instance constructor parameter. */
        const val OUTER_BASE_NAME: String = "outer"

        private val PLAIN_IDENTIFIER = Regex("^[A-Za-z_][A-Za-z0-9_]*$")
    }

    fun extract(module: IrModuleFragment): KModule = KModule(files = module.files.map { extractFile(it) })

    private fun extractFile(file: IrFile): KFileDecl {
        val pkg = file.packageFqName.asString()
        val classes = mutableListOf<KClassDecl>()
        val functions = mutableListOf<KFunctionDecl>()
        val properties = mutableListOf<KPropertyDecl>()
        val typeAliases = mutableListOf<KTypeAliasDecl>()
        file.declarations.forEach { decl ->
            when (decl) {
                is IrClass -> extractClass(pkg, decl, file)?.let(classes::add)
                is IrSimpleFunction if decl.isEligibleMember() -> functions += extractFunction(decl, file)
                is IrProperty if !decl.hasExtensionReceiver() && !decl.hasContextParameters() -> properties += extractProperty(decl, file)
                is IrTypeAlias if decl.visibility.toKVisibility() == KVisibility.PUBLIC ->
                    typeAliases +=
                        KTypeAliasDecl(
                            name = decl.name.asString(),
                            target = decl.expandedType.toKTypeRef(),
                            // A GENERIC alias is carried through (not filtered) so the mapper -- the only
                            // component with an UnsupportedFeature channel -- can refuse it with a location.
                            typeParameterNames = decl.typeParameters.map { it.name.asString() },
                            location = decl.locationIn(file),
                        )
                else -> Unit // IrScript, IrField, non-public type aliases, fake overrides: out of scope
            }
        }
        // KFileDecl.jvmFacadeInternalName's own contract: empty when the file declares no top-level
        // functions or properties -- there is then nothing a runtime-backing forwarder would ever need to
        // target on this file's facade, and computing it unconditionally would be a wasted IR read. A type
        // alias is a pure TASTY-level declaration with no JVM member behind it, so a typealias-only file
        // still has an empty facade name -- kotlinc emits no facade class for it to target.
        val facadeInternalName = if (functions.isNotEmpty() || properties.isNotEmpty()) file.jvmFacadeInternalName() else ""
        return KFileDecl(
            packageName = pkg,
            fileName = file.fileEntry.name.substringAfterLast('/'),
            classes = classes,
            topLevelFunctions = functions.map { it.copy(jvmOwnerInternalName = facadeInternalName) },
            topLevelProperties = properties.map { it.copy(jvmOwnerInternalName = facadeInternalName) },
            jvmFacadeInternalName = facadeInternalName,
            topLevelTypeAliases = typeAliases,
        )
    }

    /**
     * The real JVM internal name of the class kotlinc emits for [this] file's top-level declarations —
     * `arrow/core/EitherKt` for `@file:JvmMultifileClass` + `@file:JvmName("EitherKt")`, `kettle/sample/Custom`
     * for `@file:JvmName("Custom")`, `kettle/sample/TopsKt` for a plain file (08-05, grounded in
     * 08-02-SUMMARY.md's measured facts).
     *
     * Reuses `org.jetbrains.kotlin.backend.jvm.lower.getFileClassInfo(IrFile)` — the SAME utility Kotlin's
     * own `FileClassLowering` JVM-backend pass uses to build the real `FooKt` facade class later in the
     * pipeline — rather than re-deriving the naming rule from `@JvmName`/`@JvmMultifileClass` annotations
     * by hand. [JvmFileClassInfo.getFacadeClassFqName] is used (not `getFileClassFqName`), because 08-02
     * measured that a `@file:JvmMultifileClass` facade — not either part class — carries the public static
     * forwarders a runtime-backing forwarder must target.
     */
    private fun IrFile.jvmFacadeInternalName(): String = getFileClassInfo().facadeClassFqName.asString().replace('.', '/')

    private fun extractClass(
        pkg: String,
        irClass: IrClass,
        file: IrFile,
        /**
         * The JVM internal name of the OUTER class [irClass] is nested inside, or null for a top-level
         * class. FIDELITY-09 (`.planning/REQUIREMENTS.md`): a companion object is reached through this
         * SAME recursive [nested] walk — without this, its own [classInternalName] wrongly computed as if
         * it were top-level (e.g. `kettle/sample/Companion` instead of the real, `$`-joined
         * `kettle/sample/Point$Companion`), so any of the companion's OWN functions/properties recorded the
         * wrong `jvmOwnerInternalName` — real, reproduced `NoSuchMethodError` building `examples/arrow-showcase`
         * end to end. Only a `$`-join is needed (never a deeper nested-class-name computation): a class
         * nested more than one level down from a top-level declaration is already out of scope elsewhere
         * in this pipeline.
         */
        ownerInternalName: String? = null,
    ): KClassDecl? {
        // ANNOTATION_CLASS/ENUM_ENTRY/`value class` stay out of scope (toKDeclKind's own exhaustive `when`
        // still throws for the first two, as a defensive backstop for any future caller that bypasses this
        // guard), but as of 08-01 a single unsupported declaration SKIPS gracefully rather than aborting
        // the WHOLE module's extraction — the same "skip with warning, not abort" principle ARCHITECTURE.md
        // already states as this project's intended scaling design, needed the moment real-world source
        // (Arrow's `arrow.core.PotentiallyUnsafeNonEmptyOperation` annotation class, and its own
        // `@JvmInline value class NonEmptySet`, both reached transitively from `Either`/`Ior`'s own
        // `NonEmptyList`-returning members) is compiled, not just hand-built fixtures. `isValue` classes are
        // additionally excluded here (rather than only downstream, in the pickler) because Kettle has never
        // modeled a value class's unboxed representation anywhere in `KClassDecl`/`KotlinToScala3Mapper` —
        // letting one reach the mapper/emitter produces a confusing internal pickler crash
        // ("type-parameter reference ... has no enclosing class to qualify it") instead of a diagnosable
        // skip. A general, diagnosable "unsupported feature registry" is still 08-04's job; this is only
        // the narrow fix that prevents one out-of-scope class from crashing every OTHER class in the file.
        if (irClass.kind == ClassKind.ANNOTATION_CLASS || irClass.kind == ClassKind.ENUM_ENTRY || irClass.isValue) return null
        // superTypes is FLAT with no guaranteed ordering — partition, never index (Pitfall C).
        val (interfaces, classes) = irClass.superTypes.partition { it.isInterfaceType() }
        require(classes.size <= 1) {
            "${irClass.name}: a Kotlin class has at most one superclass, got " +
                classes.joinToString { it.toString() }
        }
        val kind = irClass.kind.toKDeclKind(irClass)
        // Measured (03-04 execution): `kotlin.Any` appears as a class-kind entry in `superTypes` ONLY
        // when a class or interface declares literally zero explicit supertypes (`class Foo` -> [Any],
        // `interface Bar` -> [Any]); it is omitted the moment ANY explicit supertype is present, even an
        // interface-only one (`class Baz : Bar` -> [Bar], no Any at all). So for an INTERFACE, the single
        // class-kind entry — if present — IS that placeholder Any, which KClassDecl's own invariant says
        // interfaces never carry as a superClass; drop it there rather than surface a phantom
        // "superclass". For a CLASS/OBJECT with interface-only supertypes, `classes` is legitimately
        // empty and `superClass` is null — callers must treat null as "implicitly kotlin.Any", the same
        // way plain `class Foo` (no declared supertypes at all) resolves to an explicit Any here.
        val superClass = if (kind == KDeclKind.INTERFACE) null else classes.singleOrNull()?.toKTypeRef()
        // Extracted for every class, not just data classes — Phase 5's sealed subtypes need primary-
        // constructor parameters too, and a non-data class's parameters are otherwise unreachable.
        val declaredCtorParams =
            irClass.primaryConstructor
                ?.parameters
                .orEmpty()
                .filter { it.kind == IrParameterKind.Regular }
                .map { it.toKValueParam() }
        // INNER-01 (Phase 13): an `inner class`'s primary constructor additionally carries a leading
        // IrParameterKind.DispatchReceiver parameter holding the OUTER INSTANCE — measured
        // (13-INNER-VERDICT.md) as the first JVM argument, `Outer$Inner.<init>(Lkettle/sample/Outer;I)V`.
        // Before Phase 13 the `Regular` filter above dropped it silently, producing a wrong-arity
        // constructor and a real, undiagnosed NoSuchMethodError at a Scala consumer's runtime. It is folded
        // in here as an ORDINARY LEADING VALUE PARAMETER ("Option B", 13-CONTEXT.md) — structurally the
        // same move EXT-01 already makes for an extension receiver, and the reason the mapper, the pickler
        // and every runtime-backing path need no change at all: they already treat every entry in
        // primaryConstructorParams uniformly. The IR name of this parameter is a compiler-internal
        // synthetic and not a legal Scala identifier, so a collision-safe name is synthesized from
        // OUTER_BASE_NAME exactly as receiverName() does from RECEIVER_BASE_NAME.
        val outerParam =
            if (irClass.isInner) {
                irClass.primaryConstructor
                    ?.parameters
                    ?.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }
                    ?.let { dispatch ->
                        KValueParam(
                            name = outerParamName(declaredCtorParams.map { it.name }),
                            type = dispatch.type.toKTypeRef(),
                        )
                    }
            } else {
                null
            }
        val ctorParams = listOfNotNull(outerParam) + declaredCtorParams
        // DEFARG-03 (secondary ctor scope: refuse, 14-DEFARG-VERDICT.md Table C): the minimum extractor
        // read needed to DIAGNOSE a secondary constructor, even though it is never represented/emitted --
        // representing/emitting one at all is beyond this phase's confinement rule. `IrConstructor` is a
        // distinct IR type from `IrSimpleFunction` and stays excluded from every `filterIsInstance<
        // IrSimpleFunction>()` walk below (this is the ONE narrow, additional `IrConstructor` read in this
        // whole extractor). `KSecondaryConstructor.location` lets the mapper emit a located
        // `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic for one carrying a defaulted parameter, closing
        // the previously silent, undiagnosed drop.
        val secondaryConstructors =
            irClass.declarations
                .filterIsInstance<IrConstructor>()
                .filter { !it.isPrimary }
                .map { ctor ->
                    KSecondaryConstructor(
                        params = ctor.parameters.filter { it.kind == IrParameterKind.Regular }.map { it.toKValueParam() },
                        location = ctor.locationIn(file),
                    )
                }
        // The generic-outer-refusal detection mechanism 13-INNER-VERDICT.md measured: GInner's OWN
        // typeParameters never exposes the captured outer type parameter P (always just ["Q"]), so the
        // actual signal is whether the OUTER class itself declares its own type parameters.
        val isOuterGeneric = irClass.isInner && (irClass.parent as? IrClass)?.typeParameters?.isNotEmpty() == true
        // IrEnumEntry is a distinct IR declaration type, not an IrClass, so it is invisible to every
        // filterIsInstance<IrClass>() walk in this class; read separately, only for an ENUM_CLASS. List
        // order is IR declaration order, which is Kotlin's ordinal order.
        val entries =
            if (kind == KDeclKind.ENUM_CLASS) {
                irClass.declarations.filterIsInstance<IrEnumEntry>().map {
                    KEnumEntry(name = it.name.asString(), hasBodyOverride = it.correspondingClass != null)
                }
            } else {
                emptyList()
            }
        // SEALED-02 is satisfied by READING, not by building an analysis pass. Kotlin's K2 frontend runs
        // FirSealedClassInheritorsProcessor (FirResolvePhase.SEALED_CLASS_INHERITORS) as a genuine
        // two-pass collector/transformer over EVERY FirFile in the module, and Fir2Ir copies the result
        // onto IrClass.sealedSubclasses — all strictly before IrGenerationExtension.generate is invoked.
        // The list is DIRECT children only, at every nesting level (a grandchild is attached to its own
        // immediate sealed parent, never to an ancestor), which is exactly the per-level scoping
        // SEALED-03 needs. Kotlin's own JVM backend trusts this same field to emit the Java 17+
        // PermittedSubclasses attribute (ClassCodegen.generatePermittedSubclasses).
        val isSealed = irClass.modality == Modality.SEALED
        val sealedChildren = if (isSealed) irClass.sealedSubclasses.map { it.toKSealedSubclass() } else emptyList()
        // The owning class/object's own JVM class -- `<pkg>/<ClassName>` for a top-level declaration (e.g.
        // `kettle/sample/Solo`), or `<ownerInternalName>$<ClassName>` for one nested one level down (a
        // companion object, FIDELITY-09) -- kotlinc's own real `$`-joined nested-class naming, matching
        // JvmDescriptors.internalNameOf's owner-qualified case elsewhere in this pipeline. Still only a
        // single `$`-join: a class nested more than one level down is out of scope here, same as before.
        val classInternalName =
            when {
                ownerInternalName != null -> "$ownerInternalName\$${irClass.name.asString()}"
                pkg.isEmpty() -> irClass.name.asString()
                else -> "${pkg.replace('.', '/')}/${irClass.name.asString()}"
            }
        return KClassDecl(
            packageName = pkg,
            simpleName = irClass.name.asString(),
            kind = kind,
            typeParameters = irClass.typeParameters.map { it.toKTypeParam() },
            superClass = superClass,
            superInterfaces = interfaces.map { it.toKTypeRef() },
            functions =
                irClass.declarations
                    .filterIsInstance<IrSimpleFunction>()
                    .filter { it.isEligibleMember() }
                    .map { extractFunction(it, file).copy(jvmOwnerInternalName = classInternalName) },
            // Kotlin synthesizes `entries` as a PROPERTY (`val entries: EnumEntries<T>`), not a function --
            // `isEligibleMember()` below only screens IrSimpleFunction, so without this filter the
            // property leaked straight into the mapper, which has no representation for the generic
            // `kotlin.enums.EnumEntries` type and reported a diagnostic on every real Kotlin enum (04-08
            // finding). Reuses ENUM_SYNTHETIC_NAMES for consistency even though "values"/"valueOf" never
            // occur as property names.
            //
            // 21-02 (DataEnumSealedDifferentialTest, the first fixture with an ENUM_CLASS run through THIS
            // extractor): `!it.isFakeOverride` was missing here even though `isEligibleMember()` already
            // excludes it for FUNCTIONS (this same KDoc's own function-side precedent, one property below) --
            // every `enum class` genuinely inherits `name`/`ordinal` from `kotlin.Enum<T>` as real, materialized
            // FAKE_OVERRIDE `IrProperty` declarations in the enum's own `declarations` list, and this filter's
            // absence let both leak into `KClassDecl.properties` as if they were user-declared members. A
            // previously-latent bug in the shipped IR-plugin path itself (not the metadata front-end this
            // plan otherwise scopes to) -- Phase 20's fixture set never exercised an inherited property at
            // all, so nothing before this construct could have surfaced it.
            properties =
                irClass.declarations
                    .filterIsInstance<IrProperty>()
                    .filter { !it.isFakeOverride }
                    .filter { !(kind == KDeclKind.ENUM_CLASS && it.name.asString() in ENUM_SYNTHETIC_NAMES) }
                    .filter { !it.hasExtensionReceiver() && !it.hasContextParameters() }
                    .map { extractProperty(it, file).copy(jvmOwnerInternalName = classInternalName) },
            isData = irClass.isData,
            primaryConstructorParams = ctorParams,
            secondaryConstructors = secondaryConstructors,
            enumEntries = entries,
            isSealed = isSealed,
            sealedSubclasses = sealedChildren,
            // A nested class's location is in the same file as its owner.
            nested =
                irClass.declarations.filterIsInstance<IrClass>().mapNotNull {
                    extractClass(pkg, it, file, ownerInternalName = classInternalName)
                },
            isCompanion = irClass.isCompanion,
            isValueClass = irClass.isValue,
            isInner = irClass.isInner,
            isOuterGeneric = isOuterGeneric,
            // A Kotlin `sealed class` cannot be instantiated — its Scala 3 counterpart is a
            // `sealed abstract class`, and 05-01's SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS includes ABSTRACT.
            isAbstract = irClass.modality == Modality.ABSTRACT || irClass.modality == Modality.SEALED || irClass.kind == ClassKind.INTERFACE,
            visibility = irClass.visibility.toKVisibility(),
            location = irClass.locationIn(file),
        )
    }

    private fun extractFunction(
        function: IrSimpleFunction,
        file: IrFile,
    ): KFunctionDecl {
        // The unified `parameters` list replaced `valueParameters`/`extensionReceiverParameter` in the
        // 2.2/2.3 migration (Pitfall B) — never touch those removed accessors. `DispatchReceiver` (the
        // implicit `this`) is simply ignored; it has no representation in KFunctionDecl, and that is
        // ALREADY correct for a member extension function declared inside a class body, which carries BOTH
        // a DispatchReceiver and an ExtensionReceiver (06-RESEARCH.md Pattern 4, measured by
        // ExtensionReceiverIrProbeTest).
        val regular = function.parameters.filter { it.kind == IrParameterKind.Regular }
        val receiver = function.parameters.singleOrNull { it.kind == IrParameterKind.ExtensionReceiver }
        // CTXREC-01 (Phase 10): Kotlin CONTEXT PARAMETERS (`context(name: Type)`, stable and flag-free in
        // the pinned kotlin-compiler 2.4.0) are now represented, elevated from skippedParameterKinds
        // exactly the way EXT-01 elevated the ExtensionReceiver in Phase 6. The raw IR name is used
        // DIRECTLY -- ContextParameterIrProbeTest (10-02) measured it to already be a legal identifier
        // (e.g. "logger"), so no receiverName()-style synthesis is needed. `.filter` preserves
        // IrFunction.parameters order, which 10-02 measured to be Kotlin source declaration order.
        val contextParams = function.parameters.filter { it.kind == IrParameterKind.Context }
        // No parameter kind is skipped any more. DispatchReceiver is deliberately ignored (see the KDoc
        // above); the field is retained as the general escape hatch for a future unrepresentable kind.
        val skipped = emptyList<String>()
        return KFunctionDecl(
            name = function.name.asString(),
            returnType = function.returnType.toKTypeRef(),
            typeParameters = function.typeParameters.map { it.toKTypeParam() },
            valueParameters = regular.map { it.toKValueParam() },
            extensionReceiver =
                receiver?.let {
                    KValueParam(
                        name = receiverName(it, regular.map { p -> p.name.asString() } + contextParams.map { p -> p.name.asString() }),
                        type = it.type.toKTypeRef(),
                    )
                },
            contextParameters = contextParams.map { it.toKValueParam() },
            hasParameterClause = true,
            isAbstract = function.modality == Modality.ABSTRACT,
            visibility = function.visibility.toKVisibility(),
            skippedParameterKinds = skipped,
            location = function.locationIn(file),
            isOperator = function.isOperator,
        )
    }

    /**
     * The name Kettle gives an extension receiver in emitted TASTY.
     *
     * Kotlin's own IR name for this parameter is a compiler-internal synthetic (measured under the pinned
     * kotlin-compiler 2.4.0 by `ExtensionReceiverIrProbeTest`: `<this>`) and is NOT guaranteed to be a
     * legal Scala identifier, so it is used ONLY when it happens to be one. Otherwise a deterministic
     * [RECEIVER_BASE_NAME] is synthesized, with `_` appended as many times as needed to avoid colliding
     * with a name in [takenNames] (a collision would violate `KFunctionDecl`'s own invariant and throw
     * during a real Kotlin build).
     *
     * [takenNames] must include both the function's own value-parameter names AND (CTXREC-01, Phase 10)
     * its context-parameter names — Kotlin's own compiler already rejects a source-level collision between
     * a context parameter and a value parameter, but nothing stops a SYNTHESIZED receiver name from
     * colliding with a real context-parameter name unless it is included here too.
     *
     * This choice is forward-visible to Phase 7 (BODY-01): translated method bodies must reference the
     * receiver by exactly this name, so it must stay stable.
     */
    private fun receiverName(
        receiver: IrValueParameter,
        takenNames: List<String>,
    ): String {
        val raw = receiver.name.asString()
        val base = if (PLAIN_IDENTIFIER.matches(raw)) raw else RECEIVER_BASE_NAME
        return generateSequence(base) { it + "_" }.first { it !in takenNames }
    }

    /**
     * The name Kettle gives an `inner class`'s folded-in outer-instance constructor parameter. Follows
     * [receiverName]'s own rationale exactly: the `DispatchReceiver` parameter's IR name is a
     * compiler-internal synthetic (`<this>`, measured by `InnerClassIrProbeTest`/13-01), never a legal
     * Scala identifier, so it is never reused — a deterministic [OUTER_BASE_NAME] is synthesized instead,
     * with `_` appended as many times as needed to avoid colliding with a name in [takenNames].
     */
    private fun outerParamName(takenNames: List<String>): String =
        generateSequence(OUTER_BASE_NAME) { it + "_" }.first { it !in takenNames }

    /**
     * Kotlin extension PROPERTIES are a separate, unmeasured construct explicitly out of EXT-01/EXT-02's
     * scope (06-RESEARCH.md Pitfall 4): a property's getter may itself carry an `ExtensionReceiver`, which
     * is NOT read here. This was a pre-existing gap, not a regression introduced by 06-04 — an extension
     * property fixture must never be mistaken for an EXT-01 acceptance test.
     *
     * As of 08-01, callers MUST filter with [hasExtensionReceiver] before calling this: real Arrow source
     * (`arrow.atomic.Atomic<T>`'s top-level `public var <T> Atomic<T>.value: T`) is the first fixture that
     * ever exercised this gap, and it does not merely mis-map — the property's OWN type parameter `T` has
     * no enclosing class for `Scala3TreePickler` to qualify it against, crashing TASTY emission for the
     * WHOLE unit (`IllegalArgumentException: type-parameter reference 'T' has no enclosing class to qualify
     * it`). Skipping the property is the narrow, targeted fix; properly representing an extension
     * property's receiver (the underlying gap this comment already documented) remains out of scope here.
     */
    private fun extractProperty(
        property: IrProperty,
        file: IrFile,
    ): KPropertyDecl {
        val type =
            property.getter?.returnType
                ?: property.backingField?.type
                ?: error("${property.name}: property has neither a getter nor a backing field to read a type from")
        return KPropertyDecl(
            name = property.name.asString(),
            type = type.toKTypeRef(),
            isMutable = property.isVar,
            isAbstract = property.modality == Modality.ABSTRACT,
            visibility = property.visibility.toKVisibility(),
            location = property.locationIn(file),
        )
    }

    /**
     * One place in Kotlin source for [this] declaration, resolved from [file]'s own line table.
     *
     * `startOffset` is `UNDEFINED_OFFSET` (a negative sentinel) for compiler-synthesized declarations —
     * guarded here so a synthetic declaration never throws. `getLineNumber` is 0-based, hence the `+ 1`
     * (08-04).
     */
    private fun IrDeclaration.locationIn(file: IrFile): KSourceLocation =
        if (startOffset < 0) {
            KSourceLocation(file.fileEntry.name.substringAfterLast('/'), 0)
        } else {
            KSourceLocation(
                file.fileEntry.name.substringAfterLast('/'),
                file.fileEntry.getLineNumber(startOffset) + 1,
            )
        }

    /** True for `val`/`var Receiver.name: T` — see [extractProperty]'s KDoc for why this must be skipped. */
    private fun IrProperty.hasExtensionReceiver(): Boolean =
        (getter ?: setter)?.parameters?.any { it.kind == IrParameterKind.ExtensionReceiver } == true

    /**
     * A Kotlin PROPERTY may itself declare context parameters (`context(l: Logger) val summary: String`).
     * `extractProperty` reads only the getter's RETURN type, so such a property would be emitted as a
     * plain, zero-parameter member whose real JVM getter takes an extra leading argument -- a
     * NoSuchMethodError waiting to happen. CTXREC-01's scope is FUNCTIONS (10-CONTEXT.md); a contextual
     * property is skipped here, narrowly and additively, exactly as an extension property already is.
     */
    private fun IrProperty.hasContextParameters(): Boolean =
        getter?.parameters.orEmpty().any { it.kind == IrParameterKind.Context }

    /**
     * Excludes compiler-generated members Phase 3/4 do not model: fake overrides (a member inherited
     * unchanged from a supertype, materialised into every subclass's IR), property accessors (read from
     * [IrProperty.getGetter]/[IrProperty.getSetter] by [extractProperty] instead of being double-counted
     * here), Kotlin's synthesized data-class members ([isSynthesizedDataClassMember]) and enum statics
     * ([isSynthesizedEnumMember]). Constructors are `IrConstructor`, a distinct IR type from
     * `IrSimpleFunction`, so they are excluded automatically by the `filterIsInstance<IrSimpleFunction>()`
     * call sites and never reach this check. DEFARG-03 (Phase 14) added ONE narrow, separate
     * `filterIsInstance<IrConstructor>()` read in [extractClass] for SECONDARY constructors only (never
     * routed through this member-eligibility check) — purely to DIAGNOSE a defaulted secondary-constructor
     * parameter, never to represent/emit the secondary constructor itself; see
     * [KSecondaryConstructor][dev.kettle.model.intermediate.KSecondaryConstructor]'s own KDoc.
     */
    private fun IrSimpleFunction.isEligibleMember(): Boolean =
        !isFakeOverride &&
            correspondingPropertySymbol == null &&
            !isSynthesizedDataClassMember() &&
            !isSynthesizedEnumMember()

    /**
     * Kotlin's Fir2Ir generates equals/hashCode/toString with bodies (origin
     * GENERATED_DATA_CLASS_MEMBER) and copy/componentN as ordinary declarations whose bodies are filled in
     * later. Kettle discards ALL of them and synthesizes the Scala-shaped members instead (04-RESEARCH.md
     * "Kotlin Data Class IR Shape"): the two languages' generated members differ in name, arity convention
     * and protocol surface, so copying Kotlin's would produce a class that is not a case class.
     *
     * copy/componentN are discarded unconditionally because Kotlin forbids overriding them. equals/
     * hashCode/toString are discarded ONLY when the origin says Kotlin synthesized them — a user override
     * is real user logic and is preserved (its body is Phase 7's problem, its signature is not).
     */
    private fun IrSimpleFunction.isSynthesizedDataClassMember(): Boolean {
        val owner = parent as? IrClass ?: return false
        if (!owner.isData) return false
        val simple = name.asString()
        if (simple == "copy" || COMPONENT_N.matches(simple)) return true
        return simple in DATA_CLASS_OVERRIDABLE && origin.toString() == SYNTHESIZED_MEMBER_ORIGIN
    }

    /**
     * `values`/`valueOf`/`entries` are Kotlin's own enum statics; Scala 3's equivalents are synthesized
     * fresh by the mapper.
     */
    private fun IrSimpleFunction.isSynthesizedEnumMember(): Boolean {
        val owner = parent as? IrClass ?: return false
        return owner.kind == ClassKind.ENUM_CLASS && name.asString() in ENUM_SYNTHETIC_NAMES
    }

    private fun ClassKind.toKDeclKind(owner: IrClass): KDeclKind =
        when (this) {
            ClassKind.CLASS -> {
                KDeclKind.CLASS
            }

            ClassKind.INTERFACE -> {
                KDeclKind.INTERFACE
            }

            ClassKind.OBJECT -> {
                KDeclKind.OBJECT
            }

            ClassKind.ENUM_CLASS -> {
                KDeclKind.ENUM_CLASS
            }

            ClassKind.ENUM_ENTRY, ClassKind.ANNOTATION_CLASS -> {
                throw kotlin.UnsupportedOperationException(
                    "${owner.name.asString()}: ClassKind.$this is out of Phase 4 scope",
                )
            }
        }

    private fun Variance.toKVariance(): KVariance =
        when (this) {
            Variance.INVARIANT -> KVariance.INVARIANT
            Variance.IN_VARIANCE -> KVariance.IN
            Variance.OUT_VARIANCE -> KVariance.OUT
        }

    private fun IrTypeParameter.toKTypeParam(): KTypeParam =
        KTypeParam(
            name = name.asString(),
            variance = variance.toKVariance(),
            upperBounds = superTypes.map { it.toKTypeRef() },
            isReified = isReified,
        )

    private fun IrValueParameter.toKValueParam(): KValueParam =
        KValueParam(
            name = name.asString(),
            type = type.toKTypeRef(),
            // FIDELITY-01 (trailing-default-overload half): kotlinc always compiles a default-valued
            // parameter to a real, separate `<name>$default(..., int mask, Object marker)` synthetic
            // static method alongside the real one -- this flag just records which parameters carry a
            // Kotlin default so KotlinToScala3Mapper can find a function's trailing default run.
            hasDefault = this.defaultValue != null,
        )

    private fun IrType.toKTypeRef(): KTypeRef {
        val classifier = classifierOrNull
        if (classifier is IrTypeParameterSymbol) {
            return KTypeRef.typeParameter(classifier.owner.name.asString())
        }
        val classSymbol =
            classOrNull
                ?: error("$this: type has neither a type-parameter nor a class classifier")
        val classId = classSymbol.owner.classIdOrFail
        val typeArguments =
            (this as? IrSimpleType)
                ?.arguments
                .orEmpty()
                .mapNotNull { it.typeOrNull?.toKTypeRef() } // star projections (typeOrNull == null) are dropped
        return KTypeRef(
            packageName = classId.packageFqName.asString(),
            simpleName = classId.relativeClassName.asString(),
            typeArguments = typeArguments,
            isTypeParameterRef = false,
            isNullable = isNullable(),
            isValueClass = classSymbol.owner.isValue,
            // VALCLASS-01 (Phase 17): a source `@JvmInline value class` (and `kotlin.UInt`/`ULong`/`UByte`/
            // `UShort`, which 17-01 measured to expose an IR-identical shape) carries its single underlying
            // field as its primary constructor's one regular parameter. Reading it here lets
            // `Scala3TypeMapping.tableStakesValueClassUnderlying` erase a table-stakes value class to that
            // underlying at a direct non-nullable param/return position. A primitive underlying is not
            // itself a value class, so `toKTypeRef()` here terminates; a nested value class recurses once
            // and is then rejected by the mapper's allowlist.
            valueClassUnderlying =
                if (classSymbol.owner.isValue) {
                    classSymbol.owner.primaryConstructor
                        ?.parameters
                        ?.singleOrNull { it.kind == IrParameterKind.Regular }
                        ?.type
                        ?.toKTypeRef()
                } else {
                    null
                },
            // VALCLASS-02 (17-03, `iface-impl guard: targeted`): a value class implementing an interface
            // (`Ordinal : Comparable<Ordinal>`) is kept refused. Measured (17-01 `IFACE_VC_DETECTABLE_FROM_CLASSFILE`):
            // `classSymbol.owner.superTypes` is an ordinary, always-populated IrClass property already read
            // on the same owner by `extractClass` -- no not-yet-run phase, no lowering dependency.
            valueClassHasExtraSupertype =
                classSymbol.owner.isValue && classSymbol.owner.superTypes.any { !it.isKotlinAny() },
        )
    }

    /**
     * True when [this] refers to `kotlin.Any` — used by [toKTypeRef] to decide whether a `@JvmInline value
     * class` declares an EXTRA supertype (an interface). Measured (17-01): kotlinc omits the implicit `Any`
     * from a class's `superTypes` the moment any explicit supertype is present, so an interface-implementing
     * value class's `superTypes` is `[Comparable<...>]` (no `Any`) while a plain one's is `[Any]`; checking
     * explicitly is correct either way.
     */
    @OptIn(UnsafeDuringIrConstructionAPI::class)
    private fun IrType.isKotlinAny(): Boolean {
        val classId = classOrNull?.owner?.classIdOrFail ?: return false
        return classId.packageFqName.asString() == "kotlin" && classId.relativeClassName.asString() == "Any"
    }

    /**
     * Named distinctly from Kotlin's own `IrUtilsKt.isInterface(IrClass)` extension so an accidental
     * import of that extension cannot silently shadow this one.
     */
    @OptIn(UnsafeDuringIrConstructionAPI::class)
    private fun IrType.isInterfaceType(): Boolean = classOrNull?.owner?.kind == ClassKind.INTERFACE

    /**
     * `IrBindableSymbol.getOwner()` is annotated `@UnsafeDuringIrConstructionAPI` (javap-verified against
     * the pinned kotlin-compiler 2.4.0), so this opt-in is required exactly as it already is for
     * [isInterfaceType]. Safe here: `IrGenerationExtension.generate` runs after IR construction is
     * complete, and every symbol in `sealedSubclasses` was bound during Fir2Ir.
     */
    @OptIn(UnsafeDuringIrConstructionAPI::class)
    private fun IrClassSymbol.toKSealedSubclass(): KSealedSubclass {
        val subclass = owner
        val classId = subclass.classIdOrFail
        return KSealedSubclass(
            type =
                KTypeRef(
                    packageName = classId.packageFqName.asString(),
                    simpleName = classId.relativeClassName.asString(),
                ),
            isObject = subclass.kind == ClassKind.OBJECT,
            isTopLevel = subclass.parent is IrFile,
        )
    }

    private fun DescriptorVisibility.toKVisibility(): KVisibility =
        when (name) {
            "public" -> KVisibility.PUBLIC
            "protected" -> KVisibility.PROTECTED
            "internal" -> KVisibility.INTERNAL
            "private" -> KVisibility.PRIVATE
            else -> KVisibility.PUBLIC // local/synthetic/inherited visibilities: default conservatively
        }
}
