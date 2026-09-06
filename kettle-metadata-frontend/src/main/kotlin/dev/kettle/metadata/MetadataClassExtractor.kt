package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import org.objectweb.asm.tree.ClassNode
import kotlin.metadata.ClassKind
import kotlin.metadata.ClassName
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.Modality
import kotlin.metadata.isData
import kotlin.metadata.isInner
import kotlin.metadata.isSecondary
import kotlin.metadata.isValue
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

/** Kettle's synthesized name for an `inner class`'s folded-in outer-instance constructor parameter --
 * mirrors `IrModuleExtractor.OUTER_BASE_NAME` exactly (13-INNER-VERDICT.md's IR-side precedent). Phase 20's
 * fixture set had no inner class (20-CONTEXT.md), so this path shipped fully general but fixture-UNTESTED
 * through Phase 23. Plan 24-06 (CPARITY-06, the M batch) DISCHARGED that: the `kettle.reach` `Outer.Inner`
 * fixture exercises the folded-outer synthesis end-to-end (rung-3 both Scala legs via
 * `InnerClassConsumerProofTest`; normalized-`KModule` equivalence vs the Phase-13 IR oracle via
 * `InnerClassDifferentialTest`). The single-level non-generic-outer case ships; `isOuterGeneric` is a
 * located skip (the frozen mapper refuses it, same as the IR path). */
private const val OUTER_BASE_NAME = "outer"

/**
 * `KmClass` -> `KClassDecl`, one literal structural mirror of `IrModuleExtractor.extractClass` (20-04-PLAN.md),
 * with the metadata source substituted per field per `19-SPIKE-VERDICT.md` §4's table: out-of-scope guard
 * first (`ANNOTATION_CLASS`/`ENUM_ENTRY`/`isValue`), the class-vs-interface supertype partition through
 * [ClasspathIndex] (this composition layer's primary customer of the resolver), the MEASURED `kotlin.Any`
 * implicit-superclass rule, primary/secondary constructors, and companion/nested recursion carrying the real
 * `$`-joined ASM owner name (FIDELITY-09).
 *
 * **The dot-vs-`$` nested-class-name seam (20-03-SUMMARY.md's carried-forward gap):** a metadata `ClassName`
 * is DOT-nested for a nested class (`"kettle/core/Widget.Companion"`), while every physical `.class` entry /
 * [ClasspathIndex] TOC key is `$`-joined (`"kettle/core/Widget$Companion"`, confirmed by
 * `CoreFixtureHygieneTest`). [ClasspathIndex.resolve] is ALWAYS keyed by the `$`-joined ASM form, so any
 * classifier NAME this file needs to actually RESOLVE (as opposed to merely name/display) goes through
 * [toAsmInternalName] first -- a lossless normalization for ANY `ClassName` (the package segment is always
 * slash-separated and never itself contains a literal `.`, so a top-level name has no dot to translate and is
 * unaffected by it). The ONE place in this file that does NOT need the translation is nested-class recursion
 * itself: `KmClass.nestedClasses` already gives plain RELATIVE simple names (`"Companion"`, never
 * `"Widget.Companion"`), so joining one onto this class's own already-`$`-joined `classFile.internalName`
 * needs no normalization at all. Phase 20's fixture set has no nested-class-shaped SUPERTYPE or sealed-
 * subclass reference to exercise the [toAsmInternalName] path end-to-end against a real differential-test
 * divergence -- Phase 21 (which adds the sealed-hierarchy construct) is the first phase with a fixture that
 * could. One residual, documented limitation: [MetadataTypeMapper.classifierRef] (20-03, a file this plan does
 * NOT modify) still resolves a classifier's raw, dot-joined metadata name directly, so building the final
 * `KTypeRef` for a nested-class-shaped supertype/sealed-subclass reference (via [MetadataTypeMapper.toKTypeRef])
 * would still emit ITS OWN spurious "unresolved classifier" diagnostic even after this file's own
 * [toAsmInternalName]-normalized resolve already answered the class-vs-interface question correctly --
 * unexercised by any Phase 20 fixture, carried forward through Phase 21-23 (no fixture in those phases
 * referenced a nested classifier through a supertype or sealed-subclass), and finally DISCHARGED by Phase 24
 * (24-01-PLAN.md): [MetadataTypeMapper.classifierRef]'s own resolve call site now applies the identical
 * [toAsmInternalName] normalization (promoted from `private` to `internal` here for that call), forced into
 * the open by Arrow's real `Either.Left`/`Ior.Both` nested sealed subclasses -- see 24-RESEARCH.md §5.
 */
class MetadataClassExtractor(
    private val index: ClasspathIndex,
    private val types: MetadataTypeMapper,
    private val members: MetadataMemberExtractor,
    private val diagnostics: MetadataDiagnostics,
) {
    /** One resolved candidate off `kmClass.supertypes`, prior to the `kotlin.Any` drop rule. */
    private data class SupertypeCandidate(val type: KmType, val isInterface: Boolean, val isAny: Boolean)

    fun extractClass(
        classFile: KotlinClassFile,
        kmClass: KmClass,
        ownerInternalName: String? = null,
        outerScope: TypeParameterScope = TypeParameterScope.EMPTY,
    ): KClassDecl? {
        val location = locationOf(classFile.node)

        // Out-of-scope guard FIRST, same semantics as IrModuleExtractor.extractClass's own: a single
        // unsupported declaration is skipped, never aborts the whole module's extraction (ARCHITECTURE.md's
        // "skip with warning, never abort"). The skip is LOCATED at the declaration's own SourceFile
        // (24-06: a `@JvmInline value class` declaration in the fidelity-reach fixture surfaced this as the
        // one still-unlocated front-end diagnostic -- "never a silent/unlocated gap").
        if (kmClass.kind == ClassKind.ANNOTATION_CLASS || kmClass.kind == ClassKind.ENUM_ENTRY || kmClass.isValue) {
            diagnostics.skip(kmClass.name, "out of scope: ANNOTATION_CLASS/ENUM_ENTRY/value class", location)
            return null
        }
        val (packageName, simpleName) = splitClassName(kmClass.name)
        val classScope = outerScope.push(kmClass.typeParameters)

        val kind =
            when (kmClass.kind) {
                ClassKind.CLASS -> KDeclKind.CLASS
                ClassKind.INTERFACE -> KDeclKind.INTERFACE
                ClassKind.OBJECT, ClassKind.COMPANION_OBJECT -> KDeclKind.OBJECT
                ClassKind.ENUM_CLASS -> KDeclKind.ENUM_CLASS
                else -> {
                    // Defensive backstop only -- the guard above already returns null for every ClassKind
                    // this branch could otherwise reach (ANNOTATION_CLASS/ENUM_ENTRY).
                    diagnostics.skip(kmClass.name, "unhandled ClassKind ${kmClass.kind}", location)
                    return null
                }
            }
        val isCompanion = kmClass.kind == ClassKind.COMPANION_OBJECT

        // --- Supertype partition: the resolver's primary customer, and "the single most likely
        // differential-test divergence in the phase" per the plan's own text.
        val candidates =
            kmClass.supertypes.mapNotNull { supertype ->
                val name = (supertype.classifier as? KmClassifier.Class)?.name
                when {
                    name == null -> {
                        diagnostics.skip(
                            "supertype of ${kmClass.name}",
                            "classifier is not a resolvable Class reference (${supertype.classifier})",
                            location,
                        )
                        null
                    }
                    // kotlin/Any is recognized by NAME alone -- it need not be indexed/resolvable at all for
                    // the implicit-superclass rule below to fire correctly (unlike every OTHER supertype).
                    name == "kotlin/Any" -> SupertypeCandidate(supertype, isInterface = false, isAny = true)
                    // A genuine, previously-latent bug this plan's own Palette/Suit fixture surfaced (Rule 1):
                    // every `enum class` really does extend `kotlin.Enum<T>` at the metadata level (the exact
                    // JVM-visible `Palette extends Enum<Palette>` shape), but `kotlin/Enum` -- like every OTHER
                    // Kotlin compiler built-in -- has NO physical `.class` file in `kotlin-stdlib` (MEASURED,
                    // same `unzip -l` evidence 20-05-SUMMARY.md's `KOTLIN_BUILTIN_CLASSIFIERS` used for ordinary
                    // type references). Recognized by NAME alone here too, exactly like `kotlin/Any` above, so
                    // it is a real (non-Any) CLASS-kind candidate rather than a spurious "unresolved supertype"
                    // diagnostic on every single enum this front-end ever extracts. Narrowly scoped to
                    // `kotlin/Enum` -- the one built-in-as-supertype case this phase's fixture actually
                    // measures; the other 33 `KOTLIN_BUILTIN_CLASSIFIERS` entries are carried forward
                    // unaddressed here (none is used as an actual supertype by any fixture through Phase 21).
                    name == "kotlin/Enum" -> SupertypeCandidate(supertype, isInterface = false, isAny = false)
                    else -> {
                        val resolved = index.resolve(name.toAsmInternalName())
                        if (resolved == null) {
                            diagnostics.skip(name, "unresolved supertype classifier on the classpath", location)
                            null
                        } else {
                            SupertypeCandidate(supertype, isInterface = resolved.isInterface, isAny = false)
                        }
                    }
                }
            }
        // Whether an explicit (non-Any) supertype is present AT THE METADATA LEVEL, regardless of whether it
        // resolved -- an unresolved-but-textually-present supertype must not resurrect the Any placeholder.
        val hasNonAnySupertype =
            kmClass.supertypes.any { supertype ->
                val name = (supertype.classifier as? KmClassifier.Class)?.name
                name != null && name != "kotlin/Any"
            }
        val superInterfaces = candidates.filter { !it.isAny && it.isInterface }.map { types.toKTypeRef(it.type, classScope, location) }
        val classCandidates = candidates.filter { !it.isAny && !it.isInterface }
        require(classCandidates.size <= 1) {
            "${kmClass.name}: a Kotlin class has at most one superclass, got ${classCandidates.map { it.type.classifier }}"
        }
        val anyCandidate = candidates.firstOrNull { it.isAny }
        // MEASURED kotlin.Any rule (verbatim from IrModuleExtractor's 03-04 finding, see this class's own
        // KDoc): kotlin/Any is omitted the moment ANY other explicit supertype is present (even an
        // interface-only one); it survives as the superClass ONLY when it is the sole entry. An INTERFACE
        // never carries a superClass at all (KClassDecl's own invariant), regardless of what supertypes lists.
        val superClass =
            when {
                kind == KDeclKind.INTERFACE -> null
                hasNonAnySupertype -> classCandidates.singleOrNull()?.let { types.toKTypeRef(it.type, classScope, location) }
                anyCandidate != null -> types.toKTypeRef(anyCandidate.type, classScope, location)
                else -> null
            }

        // --- Constructors.
        val primaryCtor = kmClass.constructors.firstOrNull { !it.isSecondary }
        val declaredCtorParams = primaryCtor?.valueParameters.orEmpty().map { types.toKValueParam(it, classScope, location) }
        val isInner = kmClass.isInner
        val outerParam =
            if (isInner && ownerInternalName != null) {
                KValueParam(
                    name = outerParamName(declaredCtorParams.map { it.name }),
                    type = outerTypeRefOf(ownerInternalName),
                )
            } else {
                null
            }
        val ctorParams = listOfNotNull(outerParam) + declaredCtorParams
        val isOuterGeneric =
            isInner && ownerInternalName != null && index.kmClassOf(ownerInternalName)?.typeParameters?.isNotEmpty() == true
        val secondaryConstructors =
            kmClass.constructors.filter { it.isSecondary }.map { ctor ->
                KSecondaryConstructor(
                    params = ctor.valueParameters.map { types.toKValueParam(it, classScope, location) },
                    location = location,
                )
            }

        // This class's own JVM internal name -- always read directly off classFile (its own self-reported
        // ASM name), never re-derived from ownerInternalName/pkg/simpleName by hand (unlike IrModuleExtractor,
        // which must build it because IR has no ASM node at all yet).
        val classInternalName = classFile.internalName

        // The owning-class facts MetadataMemberExtractor's synthesized-member filter needs (21-02-PLAN.md
        // Task 1) -- carried directly off THIS class's own already-computed isData/kind, never re-derived.
        val ownerFacts = OwnerFacts(isData = kmClass.isData, kind = kind)

        val isSealed = kmClass.modality == Modality.SEALED
        val sealedSubclasses =
            if (isSealed) {
                kmClass.sealedSubclasses.map { className -> toKSealedSubclass(className, classScope, location) }
            } else {
                emptyList()
            }

        val enumEntries =
            if (kind == KDeclKind.ENUM_CLASS) {
                // `@Metadata` alone CANNOT distinguish a bodied entry (19-SPIKE-VERDICT.md §4, MEASURED probe
                // 6): kotlinc compiles a bodied entry to its own synthetic `<Owner>$<Entry>` class, listed in
                // the OWNER's InnerClasses attribute. classFile.node is the SAME ClassNode MetadataReader
                // already parsed -- no second ASM read. MEASURED against the real fixture (21-01-SUMMARY.md):
                // Palette's own InnerClasses lists ONLY `kettle/dataenum/Palette$GREEN` (the bodied entry),
                // never `$RED`/`$BLUE`.
                val innerNames = AsmClassFacts.innerClassNamesOf(classFile.node)
                kmClass.kmEnumEntries.map { entry ->
                    KEnumEntry(name = entry.name, hasBodyOverride = "$classInternalName\$${entry.name}" in innerNames)
                }
            } else {
                emptyList()
            }

        val nested =
            kmClass.nestedClasses.mapNotNull { nestedSimpleName ->
                // nestedClasses gives a plain RELATIVE simple name (e.g. "Companion"), never a dot-nested
                // ClassName -- joining it onto this class's own already-$-joined internalName needs no
                // toAsmInternalName() translation at all (see this file's own class KDoc).
                val nestedInternalName = "$classInternalName\$$nestedSimpleName"
                val resolved = index.resolve(nestedInternalName)
                val nestedKmClass = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
                if (resolved == null || nestedKmClass == null) {
                    diagnostics.skip(nestedInternalName, "unresolved nested class on the classpath", location)
                    null
                } else {
                    extractClass(resolved.classFile, nestedKmClass, ownerInternalName = classInternalName, outerScope = classScope)
                }
            }

        return KClassDecl(
            packageName = packageName,
            simpleName = simpleName,
            kind = kind,
            typeParameters = kmClass.typeParameters.map { types.toKTypeParam(it, classScope, location) },
            superClass = superClass,
            superInterfaces = superInterfaces,
            functions =
                kmClass.functions.mapNotNull { fn ->
                    members.extractFunction(fn, classInternalName, classScope, location, owner = ownerFacts)
                },
            properties =
                kmClass.properties.mapNotNull { property ->
                    members.extractProperty(property, classInternalName, classScope, location, owner = ownerFacts)
                },
            isData = kmClass.isData,
            primaryConstructorParams = ctorParams,
            secondaryConstructors = secondaryConstructors,
            enumEntries = enumEntries,
            isSealed = isSealed,
            sealedSubclasses = sealedSubclasses,
            nested = nested,
            isCompanion = isCompanion,
            isAbstract = kmClass.modality == Modality.ABSTRACT || kmClass.modality == Modality.SEALED || kind == KDeclKind.INTERFACE,
            visibility = types.toKVisibility(kmClass.visibility),
            location = location,
            // The value-class case is already excluded by the out-of-scope guard above (Phase 20 never
            // reaches this constructor for a value class), mirroring IrModuleExtractor's own early-return.
            isValueClass = false,
            isInner = isInner,
            isOuterGeneric = isOuterGeneric,
        )
    }

    private fun toKSealedSubclass(
        className: ClassName,
        scope: TypeParameterScope,
        location: KSourceLocation,
    ): KSealedSubclass {
        val resolved = index.resolve(className.toAsmInternalName())
        if (resolved == null) {
            diagnostics.skip(className, "unresolved sealed subclass on the classpath", location)
        }
        val kmSub = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
        val isObject = kmSub?.kind == ClassKind.OBJECT || kmSub?.kind == ClassKind.COMPANION_OBJECT
        val isTopLevel = resolved?.classFile?.node?.let { AsmClassFacts.nestingOf(it) == null } ?: true
        val type = types.toKTypeRef(KmType().apply { classifier = KmClassifier.Class(className) }, scope, location)
        return KSealedSubclass(type = type, isObject = isObject, isTopLevel = isTopLevel)
    }

    private fun outerParamName(takenNames: List<String>): String = generateSequence(OUTER_BASE_NAME) { it + "_" }.first { it !in takenNames }

    /** Builds a [KTypeRef] purely from an ASM/JVM internal name (never a metadata `KmType`), converting the
     * owning-chain `$` to `.` to match [KTypeRef]'s own dot-nested simpleName convention. The ONLY caller is
     * the synthesized inner-class outer-instance parameter's type -- metadata carries no `KmType` at all for
     * that captured instance. Fixture-tested since Plan 24-06 (`kettle.reach.Outer.Inner`); see
     * [OUTER_BASE_NAME]'s KDoc. */
    private fun outerTypeRefOf(ownerInternalName: String): KTypeRef {
        val slash = ownerInternalName.lastIndexOf('/')
        val packageName = if (slash < 0) "" else ownerInternalName.substring(0, slash).replace('/', '.')
        val simpleName = (if (slash < 0) ownerInternalName else ownerInternalName.substring(slash + 1)).replace('$', '.')
        return KTypeRef(packageName = packageName, simpleName = simpleName)
    }

    /**
     * Splits a metadata `ClassName` into (packageName, BARE relative simpleName) for a **declaration's own**
     * [KClassDecl.simpleName] field. Deliberately NOT identical to [MetadataTypeMapper]'s own private
     * `splitClassName` (a **type reference**'s `KTypeRef.simpleName`, which correctly stays dot-qualified,
     * e.g. `"Widget.Companion"`, so `KTypeRef.dottedName` prints the full path) -- confirmed against
     * `IrModuleExtractor`'s own asymmetric convention: `extractClass`'s `KClassDecl.simpleName` reads
     * `irClass.name.asString()` (bare, e.g. `"Companion"`), while `IrType.toKTypeRef`'s `KTypeRef.simpleName`
     * reads `classId.relativeClassName.asString()` (dot-qualified). Found EXTRACT-05 (this plan's own
     * differential test): before this fix, every nested class's OWN declaration (starting with
     * `Widget.Companion`) carried the wrong, dot-qualified `simpleName` on itself -- a real, measured
     * divergence from the IR oracle, not an Audit-1 `partial` row.
     */
    private fun splitClassName(name: ClassName): Pair<String, String> {
        val slash = name.lastIndexOf('/')
        val packageName = if (slash < 0) "" else name.substring(0, slash).replace('/', '.')
        val tail = if (slash < 0) name else name.substring(slash + 1)
        return packageName to tail.substringAfterLast('.')
    }

    /** [KSourceLocation.UNKNOWN] when a class carries no `SourceFile` attribute at all, otherwise the real
     * (line-0, the one pre-blessed degrading field) location -- never constructs an invalid blank-fileName
     * [KSourceLocation] directly. */
    private fun locationOf(node: ClassNode): KSourceLocation {
        val sourceFile = AsmClassFacts.sourceFileOf(node)
        return if (sourceFile.isEmpty()) KSourceLocation.UNKNOWN else KSourceLocation(sourceFile, 0)
    }
}

/**
 * A metadata `ClassName`'s classifier segment is dot-joined for a nested class
 * (`"kettle/core/Widget.Companion"`) while every physical `.class` entry / ASM internal name is `$`-joined
 * (`"kettle/core/Widget$Companion"`, confirmed by `CoreFixtureHygieneTest`; flagged in 20-03-SUMMARY.md as a
 * carried-forward, non-blocking gap for this file to handle). The package segment is always slash-separated
 * and never itself contains a literal `.`, so replacing every `.` with `$` is a safe, lossless normalization
 * for ANY `ClassName` -- a top-level name has no dot to begin with and is unaffected. [ClasspathIndex.resolve]
 * (and every `.class` TOC key) is always keyed by the `$`-joined ASM form, so every classifier-name lookup
 * this file performs against the resolver goes through this normalization first.
 *
 * `internal` (package-visible), not `private`, since Phase 24 (24-01-PLAN.md) promoted it so
 * [MetadataTypeMapper.classifierRef] can apply the identical normalization at its own resolve call site --
 * see 24-RESEARCH.md §5 for the full discharge of this file's own carried-forward note above.
 */
internal fun ClassName.toAsmInternalName(): String = replace('.', '$')
