package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import org.objectweb.asm.Opcodes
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
 * mirrors `IrModuleExtractor.OUTER_BASE_NAME` exactly. Only the single-level, non-generic-outer case is
 * supported; `isOuterGeneric` is a located skip (the frozen mapper refuses it, same as the IR path). */
private const val OUTER_BASE_NAME = "outer"

/** Kotlin's 8 JVM-primitive-backed builtins, in metadata's slash-joined `ClassName` form, each mapped to the
 *  descriptor of its own JVM box -- what kotlinc compiles a member returning it as when that member overrides
 *  a generic `T` return. */
internal val PRIMITIVE_BOX_DESCRIPTORS: Map<ClassName, String> = mapOf(
    "kotlin/Int" to "Ljava/lang/Integer;",
    "kotlin/Long" to "Ljava/lang/Long;",
    "kotlin/Short" to "Ljava/lang/Short;",
    "kotlin/Byte" to "Ljava/lang/Byte;",
    "kotlin/Boolean" to "Ljava/lang/Boolean;",
    "kotlin/Char" to "Ljava/lang/Character;",
    "kotlin/Float" to "Ljava/lang/Float;",
    "kotlin/Double" to "Ljava/lang/Double;",
)

/** The same set as [PRIMITIVE_BOX_DESCRIPTORS]'s keys -- the same 8 names `IrModuleExtractor`'s sibling
 *  detection and `Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES` key on. */
private val PRIMITIVE_BACKED_CLASS_NAMES: Set<ClassName> = PRIMITIVE_BOX_DESCRIPTORS.keys

// Kotlin's own built-in collection-interface family -- like kotlin/Enum above, each of these has no
// physical .class file in kotlin-stdlib, so ClasspathIndex.resolve can never succeed for one of them, on
// any classpath, by construction. Reuses MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES (the sibling table
// already proven correct for these exact names at the ordinary-type-reference layer, classifierRef),
// minus the three entries outside this family (CharSequence/Comparable/Annotation stay on the unchanged
// `else` branch below -- their own dropped-supertype behavior is a separate, not-yet-owned concern).
private val COLLECTION_SUPERTYPE_CLASSIFIERS: Set<ClassName> =
    KOTLIN_BUILTIN_INTERFACES - setOf("kotlin/CharSequence", "kotlin/Comparable", "kotlin/Annotation")

/**
 * `KmClass` -> `KClassDecl`, mirroring `IrModuleExtractor.extractClass` structurally, with the metadata
 * source substituted per field: out-of-scope guard first (`ANNOTATION_CLASS`/`ENUM_ENTRY`/`isValue`), the
 * class-vs-interface supertype partition through [ClasspathIndex] (this composition layer's primary
 * customer of the resolver), the `kotlin.Any` implicit-superclass rule, primary/secondary constructors, and
 * companion/nested recursion carrying the real `$`-joined ASM owner name.
 *
 * **The dot-vs-`$` nested-class-name seam:** a metadata `ClassName` is dot-nested for a nested class
 * (`"kettle/core/Widget.Companion"`), while every physical `.class` entry / [ClasspathIndex] TOC key is
 * `$`-joined (`"kettle/core/Widget$Companion"`). [ClasspathIndex.resolve] is always keyed by the `$`-joined
 * ASM form, so any classifier name this file needs to actually resolve (as opposed to merely name/display)
 * goes through [toAsmInternalName] first -- a lossless normalization for any `ClassName` (the package
 * segment is always slash-separated and never itself contains a literal `.`, so a top-level name has no dot
 * to translate). The one place that does not need the translation is nested-class recursion itself:
 * `KmClass.nestedClasses` already gives plain relative simple names (`"Companion"`, never
 * `"Widget.Companion"`), so joining one onto this class's own already-`$`-joined `classFile.internalName`
 * needs no normalization at all. [MetadataTypeMapper.classifierRef] applies the identical
 * [toAsmInternalName] normalization at its own resolve call site, so a nested-class-shaped
 * supertype/sealed-subclass reference resolves correctly there too.
 */
class MetadataClassExtractor(
    private val index: ClasspathIndex,
    private val types: MetadataTypeMapper,
    private val members: MetadataMemberExtractor,
    private val diagnostics: MetadataDiagnostics,
) {
    /** One resolved candidate off `kmClass.supertypes`, prior to the `kotlin.Any` drop rule. */
    private data class SupertypeCandidate(
        val type: KmType,
        val isInterface: Boolean,
        val isAny: Boolean,
    )

    fun extractClass(
        classFile: KotlinClassFile,
        kmClass: KmClass,
        ownerInternalName: String? = null,
        outerScope: TypeParameterScope = TypeParameterScope.EMPTY,
    ): KClassDecl? = types.run {
        context(locationOf(classFile.node)) {
            // Out-of-scope guard first, same semantics as IrModuleExtractor.extractClass: a single unsupported
            // declaration is skipped, never aborts the whole module's extraction. The skip is located at the
            // declaration's own SourceFile, never silent/unlocated. A `value class` is no longer excluded
            // here -- see isValueClass below.
            if (kmClass.kind == ClassKind.ANNOTATION_CLASS || kmClass.kind == ClassKind.ENUM_ENTRY) {
                diagnostics.skip(kmClass.name, "out of scope: ANNOTATION_CLASS/ENUM_ENTRY")
                return null
            }
            val (packageName, simpleName) = splitClassName(kmClass.name)
            context(outerScope.push(kmClass.typeParameters)) {
                val kind = when (kmClass.kind) {
                    ClassKind.CLASS -> {
                        KDeclKind.CLASS
                    }

                    ClassKind.INTERFACE -> {
                        KDeclKind.INTERFACE
                    }

                    ClassKind.OBJECT, ClassKind.COMPANION_OBJECT -> {
                        KDeclKind.OBJECT
                    }

                    ClassKind.ENUM_CLASS -> {
                        KDeclKind.ENUM_CLASS
                    }

                    else -> {
                        // Defensive backstop only -- the guard above already returns null for every ClassKind
                        // this branch could otherwise reach (ANNOTATION_CLASS/ENUM_ENTRY).
                        diagnostics.skip(kmClass.name, "unhandled ClassKind ${kmClass.kind}")
                        return null
                    }
                }
                val isCompanion = kmClass.kind == ClassKind.COMPANION_OBJECT

                val candidates = kmClass.supertypes.mapNotNull { supertype ->
                    when (val name = (supertype.classifier as? KmClassifier.Class)?.name) {
                        null -> {
                            diagnostics.skip(
                                "supertype of ${kmClass.name}",
                                "classifier is not a resolvable Class reference (${supertype.classifier})",
                            )
                        }

                        // kotlin/Any is recognized by NAME alone -- it need not be indexed/resolvable at all for
                        // the implicit-superclass rule below to fire correctly (unlike every OTHER supertype).
                        KOTLIN_ANY_CLASS_NAME -> {
                            SupertypeCandidate(supertype, isInterface = false, isAny = true)
                        }

                        // Every `enum class` really does extend `kotlin.Enum<T>` at the metadata level, but
                        // `kotlin/Enum` -- like every other Kotlin compiler built-in -- has no physical `.class`
                        // file in `kotlin-stdlib`. Recognized by name alone here too, exactly like `kotlin/Any`
                        // above, so it is a real (non-Any) class-kind candidate rather than a spurious
                        // "unresolved supertype" diagnostic on every single enum this front-end extracts.
                        "kotlin/Enum" -> {
                            SupertypeCandidate(supertype, isInterface = false, isAny = false)
                        }

                        in COLLECTION_SUPERTYPE_CLASSIFIERS -> {
                            // Same treatment as kotlin/Any and kotlin/Enum above: recognized by name alone, never
                            // resolved through the classpath index, which can never succeed for one of these on any
                            // classpath, by construction.
                            SupertypeCandidate(supertype, isInterface = true, isAny = false)
                        }

                        else -> {
                            val resolved = index.resolve(name.toAsmInternalName())
                            if (resolved == null) {
                                diagnostics.skip(
                                    name,
                                    "unresolved supertype classifier on the classpath",
                                )
                            } else {
                                SupertypeCandidate(supertype, isInterface = resolved.isInterface, isAny = false)
                            }
                        }
                    }
                }
                // Whether an explicit (non-Any) supertype is present AT THE METADATA LEVEL, regardless of whether it
                // resolved -- an unresolved-but-textually-present supertype must not resurrect the Any placeholder.
                val hasNonAnySupertype = kmClass.supertypes.any { supertype ->
                    val name = (supertype.classifier as? KmClassifier.Class)?.name
                    name != null && name != KOTLIN_ANY_CLASS_NAME
                }
                val superInterfaces = candidates.filter { !it.isAny && it.isInterface }.map { it.type.toKotlin() }
                // Mirrors IrModuleExtractor.overridesBareGenericSupertypeReturn via classpath-resolved KmClass
                // signature matching instead of IR's overriddenSymbols: for each implemented interface actually
                // resolvable off the classpath (index.kmClassOf -- the SAME machinery isOuterGeneric already
                // uses, spanning the full transitive classpath, not just this module), find its own declared
                // members whose RETURN type is a bare reference to ITS OWN type parameter, bound here to a
                // primitive. A non-Kotlin-authored or genuinely unresolvable interface (kmClassOf == null)
                // yields no signal for that interface -- not a refusal, since the ordinary unconditional
                // primitive-erasure path already produces a representable (if unfixed) result.
                val primitiveBoundOverridePositions = candidates
                    .asSequence()
                    .filter { !it.isAny && it.isInterface }
                    .flatMap { candidate ->
                        val name = (candidate.type.classifier as? KmClassifier.Class)?.name
                        val interfaceKm = name?.let { index.kmClassOf(it.toAsmInternalName()) }
                        interfaceKm?.primitiveBoundOverridePositions(candidate.type) ?: emptySet()
                    }.toSet()
                val classCandidates = candidates.filter { !it.isAny && !it.isInterface }
                require(classCandidates.size <= 1) {
                    "${kmClass.name}: a Kotlin class has at most one superclass, got ${
                        classCandidates.map {
                            it.type.classifier
                        }
                    }"
                }
                val anyCandidate = candidates.firstOrNull { it.isAny }
                // kotlin.Any is omitted the moment any other explicit supertype is present (even an interface-only
                // one); it survives as the superClass only when it is the sole entry. An interface never carries a
                // superClass at all (KClassDecl's own invariant), regardless of what supertypes lists.
                val superClass = when {
                    kind == KDeclKind.INTERFACE -> null
                    hasNonAnySupertype -> classCandidates.singleOrNull()?.type?.toKotlin()
                    anyCandidate != null -> anyCandidate.type.toKotlin()
                    else -> null
                }

                // --- Constructors.
                val primaryCtor = kmClass.constructors.firstOrNull { !it.isSecondary }
                val declaredCtorParams = primaryCtor?.valueParameters.orEmpty().map { it.toKotlin() }
                val isInner = kmClass.isInner
                val outerParam = if (isInner && ownerInternalName != null) {
                    KValueParam(
                        name = outerParamName(declaredCtorParams.map { it.name }),
                        type = outerTypeRefOf(ownerInternalName),
                    )
                } else {
                    null
                }
                val ctorParams = listOfNotNull(outerParam) + declaredCtorParams
                val isOuterGeneric = isInner && ownerInternalName != null &&
                    index.kmClassOf(ownerInternalName)?.typeParameters?.isNotEmpty() == true
                val secondaryConstructors = kmClass.constructors.filter { it.isSecondary }.map { ctor ->
                    KSecondaryConstructor(
                        params = ctor.valueParameters.map { it.toKotlin() },
                        location = contextOf<KSourceLocation>(),
                    )
                }

                // This class's own JVM internal name -- always read directly off classFile (its own self-reported
                // ASM name), never re-derived from ownerInternalName/pkg/simpleName by hand (unlike IrModuleExtractor,
                // which must build it because IR has no ASM node at all yet).
                val classInternalName = classFile.internalName

                // The owning-class facts MetadataMemberExtractor's synthesized-member filter needs -- carried
                // directly off this class's own already-computed isData/kind, never re-derived.
                val ownerFacts = OwnerFacts(isData = kmClass.isData, kind = kind)
                val inheritedProperties by lazy { InheritedPropertyNames.of(kmClass, index) }

                val isSealed = kmClass.modality == Modality.SEALED
                val sealedSubclasses = if (isSealed) {
                    kmClass.sealedSubclasses.map { className -> className.toKSealedSubclass() }
                } else {
                    emptyList()
                }
                val permittedSubclasses = if (isSealed) {
                    AsmClassFacts.permittedSubclassesOf(classFile.node)
                } else {
                    emptyList()
                }

                val enumEntries = if (kind == KDeclKind.ENUM_CLASS) {
                    // `@Metadata` alone cannot distinguish a bodied entry: kotlinc compiles a bodied entry to
                    // its own synthetic `<Owner>$<Entry>` class, listed in the owner's InnerClasses attribute.
                    // classFile.node is the same ClassNode MetadataReader already parsed -- no second ASM read.
                    val innerNames = AsmClassFacts.innerClassNamesOf(classFile.node)
                    kmClass.kmEnumEntries.map { entry ->
                        KEnumEntry(
                            name = entry.name,
                            hasBodyOverride = $$"$$classInternalName$$${entry.name}" in innerNames,
                        )
                    }
                } else {
                    emptyList()
                }

                val nested = kmClass.nestedClasses.mapNotNull { nestedSimpleName ->
                    // nestedClasses gives a plain relative simple name (e.g. "Companion"), never a dot-nested
                    // ClassName -- joining it onto this class's own already-$-joined internalName needs no
                    // toAsmInternalName() translation at all (see this file's own class KDoc).
                    val nestedInternalName = "$classInternalName\$$nestedSimpleName"
                    val resolved = index.resolve(nestedInternalName)
                    val nestedKmClass = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
                    if (resolved == null || nestedKmClass == null) {
                        diagnostics.skip(
                            nestedInternalName,
                            "unresolved nested class on the classpath",
                        )
                    } else {
                        extractClass(
                            resolved.classFile,
                            nestedKmClass,
                            ownerInternalName = classInternalName,
                            outerScope = contextOf<TypeParameterScope>(),
                        )
                    }
                }

                return KClassDecl(
                    packageName = packageName,
                    simpleName = simpleName,
                    kind = kind,
                    typeParameters = kmClass.typeParameters.map { it.toKotlin() },
                    superClass = superClass,
                    superInterfaces = superInterfaces,
                    functions = kmClass.functions
                        .asSequence()
                        .mapNotNull { fn ->
                            members.extractFunction(fn, classInternalName, owner = ownerFacts)
                        }.map { decl ->
                            if ((decl.name to decl.valueParameters.size) in primitiveBoundOverridePositions) {
                                decl.copy(
                                    returnType = decl.returnType.copy(overridesPrimitiveGenericSupertypeMember = true),
                                )
                            } else {
                                decl
                            }
                        }.map { decl ->
                            // A value class's own member, or a plain/companion object's own member, can compile
                            // static-only -- every other function (a top-level/extension function, an ordinary
                            // class member) keeps the default `true` unconditionally, matching IrModuleExtractor.
                            // A companion's own @JvmStatic member always keeps a real instance twin on the
                            // companion's own class file (measured: an @JvmStatic override is rejected by
                            // kotlinc entirely, and an ordinary @JvmStatic companion member still compiles a
                            // real, non-static instance method on Companion's own class) -- hasRealDispatchableTwin
                            // returns true for it by construction, mirroring hasStaticOnlyGetter's identical
                            // reasoning for the sibling property case below. BOTH the declared name and the
                            // real compiled name (decl.jvmMethodName, when it diverges) must be checked, never
                            // either alone: a companion's genuine @JvmName-renamed instance member (e.g.
                            // Arrow's Option.Companion.catch compiling to tryCatchOrNone) only resolves under
                            // jvmMethodName, while a value class's own Any-override (equals/hashCode/toString)
                            // has jvmMethodName pointing at its UNRELATED static "-impl" companion function
                            // (measured: equals's jvmMethodName is "equals-impl", a static method, even though
                            // the real instance "equals" exists under the bare declared name) and only
                            // resolves under decl.name. Checking decl.name first (cheap, correct for the
                            // overwhelming majority of cases) and falling back to jvmMethodName covers both
                            // shapes without needing to tell them apart.
                            if (kmClass.isValue || kind == KDeclKind.OBJECT) {
                                val realName = decl.jvmMethodName
                                decl.copy(
                                    hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name) ||
                                        (realName != null && classFile.hasRealDispatchableTwin(realName)),
                                )
                            } else {
                                decl
                            }
                        }.toList(),
                    properties = kmClass.properties
                        .asSequence()
                        .mapNotNull { property ->
                            members.extractProperty(property, classInternalName, owner = ownerFacts)
                        }.map { decl ->
                            // Only a value class's own property can compile its getter static-only -- every
                            // other property keeps the default `true` unconditionally, mirroring the sibling
                            // `functions` block immediately above. The real compiled method to check is the
                            // GETTER (decl.jvmGetterName, e.g. "getAbsoluteValue"), never decl.name (the bare
                            // source property name, e.g. "absoluteValue") -- real kotlinc never compiles a
                            // method named after the bare property.
                            if (kmClass.isValue) {
                                decl.copy(
                                    hasDispatchableTwin = classFile.hasRealDispatchableTwin(
                                        decl.jvmGetterName ?: decl.name,
                                    ),
                                )
                            } else {
                                decl
                            }
                        }.map { decl ->
                            // Only a plain (non-companion) object's own getter can be genuinely static-only --
                            // a companion's own class file always carries an INSTANCE getter, so the ASM check
                            // below returns false for it by construction.
                            val getterName = decl.jvmGetterName
                            if (kind == KDeclKind.OBJECT && getterName != null &&
                                classFile.hasStaticOnlyGetter(getterName)
                            ) {
                                decl.copy(jvmGetterIsStatic = true)
                            } else {
                                decl
                            }
                        }.map { decl ->
                            // Decided for abstract properties only -- there it chooses between the @targetName
                            // alias and the emitter's name bridge. An unreadable supertype counts as an override,
                            // the side that never patches a bridge over an inherited final accessor. A concrete
                            // property keeps `false`: aliasing every concrete override would re-shape the TASTY
                            // of each jar-derived one (e.g. IntRange.start, UIntArray.size), unverified here.
                            if (decl.isAbstract) {
                                decl.copy(
                                    isOverride =
                                        inheritedProperties.overrides(decl.name, decl.jvmGetterName) ?: true,
                                )
                            } else {
                                decl
                            }
                        }.toList(),
                    isData = kmClass.isData,
                    primaryConstructorParams = ctorParams,
                    secondaryConstructors = secondaryConstructors,
                    enumEntries = enumEntries,
                    isSealed = isSealed,
                    sealedSubclasses = sealedSubclasses,
                    permittedSubclasses = permittedSubclasses,
                    nested = nested,
                    isCompanion = isCompanion,
                    isAbstract = kmClass.modality == Modality.ABSTRACT || kmClass.modality == Modality.SEALED ||
                        kind == KDeclKind.INTERFACE,
                    visibility = kmClass.visibility.toKotlin(),
                    location = contextOf<KSourceLocation>(),
                    isValueClass = kmClass.isValue,
                    primaryConstructorVisibility = primaryCtor?.visibility?.toKotlin() ?: KVisibility.PUBLIC,
                    isInner = isInner,
                    isOuterGeneric = isOuterGeneric,
                )
            }
        }
    }

    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun ClassName.toKSealedSubclass(): KSealedSubclass = types.run {
        val resolved = index.resolve(toAsmInternalName()) ?: diagnostics.skip(
            this@toKSealedSubclass,
            "unresolved sealed subclass on the classpath",
        )
        val kmSub = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
        val isObject = kmSub?.kind == ClassKind.OBJECT || kmSub?.kind == ClassKind.COMPANION_OBJECT
        val isTopLevel = resolved?.classFile?.node?.let { AsmClassFacts.nestingOf(it) == null } ?: true
        val type = KmType().apply { classifier = KmClassifier.Class(this@toKSealedSubclass) }.toKotlin()
        return KSealedSubclass(type = type, isObject = isObject, isTopLevel = isTopLevel)
    }

    /**
     * Member (name, value-parameter arity) signatures of [this@primitiveBoundOverridePositions] (an
     * interface's own resolved `KmClass`) whose own declared RETURN type is a bare reference to one of
     * ITS OWN type parameters, concretely bound here -- via [appliedType]'s own type arguments, matched
     * positionally against this interface's own `typeParameters` -- to a primitive-backed builtin.
     * `IrModuleExtractor`'s sibling detection reads `overriddenSymbols` directly; metadata carries no such
     * link, so this reconstructs the same fact from the resolved interface's own declared signature.
     *
     * `internal`, not `private` -- exposed so the signature-matching logic itself can be proven directly
     * against hand-built `KmClass`/`KmType` inputs, independent of a real classfile round-trip.
     */
    internal fun KmClass.primitiveBoundOverridePositions(appliedType: KmType): Set<Pair<String, Int>> {
        val primitiveBoundParamIds = typeParameters
            .asSequence()
            .withIndex()
            .mapNotNull { (index, typeParam) ->
                val argName = (
                    appliedType.arguments
                        .getOrNull(index)
                        ?.type
                        ?.classifier as? KmClassifier.Class
                )?.name
                typeParam.id.takeIf { argName != null && argName in PRIMITIVE_BACKED_CLASS_NAMES }
            }.toSet()
        return functions
            .asSequence()
            .mapNotNull { fn ->
                val classifier = fn.returnType.classifier
                if (classifier is KmClassifier.TypeParameter && classifier.id in primitiveBoundParamIds) {
                    fn.name to fn.valueParameters.size
                } else {
                    null
                }
            }.toSet()
    }

    private fun outerParamName(takenNames: List<String>): String =
        generateSequence(OUTER_BASE_NAME) { it + "_" }.first {
            it !in takenNames
        }

    /** Builds a [KTypeRef] purely from an ASM/JVM internal name (never a metadata `KmType`), converting the
     * owning-chain `$` to `.` to match [KTypeRef]'s own dot-nested simpleName convention. The only caller is
     * the synthesized inner-class outer-instance parameter's type -- metadata carries no `KmType` at all for
     * that captured instance. */
    private fun outerTypeRefOf(ownerInternalName: String): KTypeRef {
        val slash = ownerInternalName.lastIndexOf('/')
        val packageName = if (slash < 0) "" else ownerInternalName.substring(0, slash).replace('/', '.')
        val simpleName = (
            if (slash < 0) {
                ownerInternalName
            } else {
                ownerInternalName.substring(slash + 1)
            }
        ).replace('$', '.')
        return KTypeRef(packageName = packageName, simpleName = simpleName)
    }

    /**
     * Splits a metadata `ClassName` into (packageName, bare relative simpleName) for a **declaration's own**
     * [KClassDecl.simpleName] field. Deliberately not identical to [MetadataTypeMapper]'s own private
     * `splitClassName` (a **type reference**'s `KTypeRef.simpleName`, which correctly stays dot-qualified,
     * e.g. `"Widget.Companion"`, so `KTypeRef.dottedName` prints the full path) -- this mirrors
     * `IrModuleExtractor`'s own asymmetric convention: `extractClass`'s `KClassDecl.simpleName` reads
     * `irClass.name.asString()` (bare, e.g. `"Companion"`), while `IrType.toKTypeRef`'s `KTypeRef.simpleName`
     * reads `classId.relativeClassName.asString()` (dot-qualified). A nested class's own declaration must
     * carry the bare simpleName on itself, not the dot-qualified one.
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

    /**
     * True when this already-parsed `.class` (no second read) declares a real, non-static method named
     * exactly [declaredName] or kotlinc's own `"$declaredName-<hash>"` mangle -- a value-class member's
     * genuine instance-dispatchable twin, as opposed to a static-only compiled shape.
     */
    private fun KotlinClassFile.hasRealDispatchableTwin(declaredName: String): Boolean =
        node.methods.orEmpty().any { method ->
            (method.name == declaredName || method.name.startsWith("$declaredName-")) &&
                (method.access and Opcodes.ACC_STATIC) == 0
        }

    /**
     * True when this already-parsed `.class` (no second read) declares a real, no-arg, `static` method
     * named exactly [getterName] and NO no-arg, non-static method with that same name -- a `@JvmStatic`
     * property getter on a plain `object`, compiled to a bare static getter with no instance twin.
     */
    private fun KotlinClassFile.hasStaticOnlyGetter(getterName: String): Boolean {
        val noArgCandidates = node.methods.orEmpty().filter { it.name == getterName && it.desc.startsWith("()") }
        val hasStatic = noArgCandidates.any { (it.access and Opcodes.ACC_STATIC) != 0 }
        val hasInstance = noArgCandidates.any { (it.access and Opcodes.ACC_STATIC) == 0 }
        return hasStatic && !hasInstance
    }
}

/**
 * A metadata `ClassName`'s classifier segment is dot-joined for a nested class
 * (`"kettle/core/Widget.Companion"`) while every physical `.class` entry / ASM internal name is `$`-joined
 * (`"kettle/core/Widget$Companion"`). The package segment is always slash-separated and never itself
 * contains a literal `.`, so replacing every `.` with `$` is a safe, lossless normalization for any
 * `ClassName` -- a top-level name has no dot to begin with and is unaffected. [ClasspathIndex.resolve]
 * (and every `.class` TOC key) is always keyed by the `$`-joined ASM form, so every classifier-name lookup
 * this file performs against the resolver goes through this normalization first.
 *
 * `internal` (package-visible), not `private`, so [MetadataTypeMapper.classifierRef] can apply the
 * identical normalization at its own resolve call site.
 */
internal fun ClassName.toAsmInternalName(): String = replace('.', '$')
