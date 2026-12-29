@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.OUTER_BASE_NAME
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.freshName
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.replace
import halotukozak.kettle.util.substring
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.toNonEmpty
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import kotlin.metadata.ClassKind
import kotlin.metadata.ClassName
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmConstructor
import kotlin.metadata.KmType
import kotlin.metadata.Modality
import kotlin.metadata.isData
import kotlin.metadata.isInner
import kotlin.metadata.isSecondary
import kotlin.metadata.isValue
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

/** Kotlin's 8 JVM-primitive-backed builtins, in metadata's slash-joined `ClassName` form, each mapped to the
 *  descriptor of its own JVM box -- what kotlinc compiles a member returning it as when that member overrides
 *  a generic `T` return. */
internal val PRIMITIVE_BOX_DESCRIPTORS: Map<ClassName, Descriptor> = mapOf(
    "kotlin/Int" to "Ljava/lang/Integer;",
    "kotlin/Long" to "Ljava/lang/Long;",
    "kotlin/Short" to "Ljava/lang/Short;",
    "kotlin/Byte" to "Ljava/lang/Byte;",
    "kotlin/Boolean" to "Ljava/lang/Boolean;",
    "kotlin/Char" to "Ljava/lang/Character;",
    "kotlin/Float" to "Ljava/lang/Float;",
    "kotlin/Double" to "Ljava/lang/Double;",
).mapValues { Descriptor(it.value) }

private fun KTypeRef.hasPlainReferenceErasure(): Boolean =
    !isValueClass && (isNullable || simpleName.toString() != "Nothing")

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
 * goes through [toAsmInternalName] first. Nested-class recursion needs no translation:
 * `KmClass.nestedClasses` already gives plain relative simple names (`"Companion"`, never
 * `"Widget.Companion"`), so joining one onto this class's own already-`$`-joined `classFile.internalName`
 * is correct as is.
 */
internal class MetadataClassExtractor(
    private val index: ClasspathIndex,
    types: MetadataTypeMapper,
    private val members: MetadataMemberExtractor,
    private val diagnostics: MetadataDiagnostics,
) : MetadataTypeMapper by types {
    /** How a class is nested in its owner: the owner's JVM internal name and the type-parameter scope it opens. */
    private class OwnerContext(val ownerInternalName: JvmInternalName?, val outerScope: TypeParameterScope)

    /** One resolved candidate off `kmClass.supertypes`, prior to the `kotlin.Any` drop rule. */
    private data class SupertypeCandidate(
        val type: KmType,
        val isInterface: Boolean,
        val isAny: Boolean,
    )

    internal fun extractClass(
        classFile: KotlinClassFile,
        kmClass: KmClass,
        ownerInternalName: JvmInternalName? = null,
        outerScope: TypeParameterScope = TypeParameterScope.EMPTY,
    ): KClassDecl? = extractClassFunction(classFile, kmClass, OwnerContext(ownerInternalName, outerScope))

    private val extractClassFunction: DeepRecursiveFunction3<KotlinClassFile, KmClass, OwnerContext, KClassDecl?> =
        DeepRecursiveFunction { (classFile, kmClass, owner) ->
            val ownerInternalName = owner.ownerInternalName
            val outerScope = owner.outerScope
            context(locationOf(classFile.node)) {
                // Out-of-scope guard first, same semantics as IrModuleExtractor.extractClass: a single unsupported
                // declaration is skipped, never aborts the whole module's extraction. The skip is located at the
                // declaration's own SourceFile, never silent/unlocated.
                if (kmClass.kind == ClassKind.ANNOTATION_CLASS || kmClass.kind == ClassKind.ENUM_ENTRY) {
                    diagnostics.skip(NES(kmClass.name), "out of scope: ANNOTATION_CLASS/ENUM_ENTRY")
                }
                // A declaration carries its bare simple name; type references keep the dot-qualified one.
                val [packageName, qualifiedSimpleName] = splitClassName(kmClass.name)
                val simpleName = qualifiedSimpleName.substringAfterLast('.')
                context(outerScope.push(kmClass.typeParameters)) {
                    val kind = when (kmClass.kind) {
                        ClassKind.CLASS -> KDeclKind.CLASS

                        ClassKind.INTERFACE -> KDeclKind.INTERFACE

                        ClassKind.OBJECT, ClassKind.COMPANION_OBJECT -> KDeclKind.OBJECT

                        ClassKind.ENUM_CLASS -> KDeclKind.ENUM_CLASS

                        // Defensive backstop only -- the guard above already returns null for every ClassKind
                        // this branch could otherwise reach (ANNOTATION_CLASS/ENUM_ENTRY).
                        else -> return@DeepRecursiveFunction diagnostics.skip(
                            NES(kmClass.name),
                            "unhandled ClassKind ${kmClass.kind}",
                        )
                    }

                    val candidates = kmClass.supertypes.mapNotNull { supertype ->
                        when (val name = (supertype.classifier as? KmClassifier.Class)?.name) {
                            null -> {
                                diagnostics.skip(
                                    NES("supertype of ${kmClass.name}"),
                                    "classifier is not a resolvable Class reference (${supertype.classifier})",
                                )
                            }

                            // kotlin/Any is recognized by NAME alone -- it need not be indexed/resolvable at all for
                            // the implicit-superclass rule below to fire correctly (unlike every OTHER supertype).
                            KOTLIN_ANY_CLASS_NAME -> SupertypeCandidate(supertype, isInterface = false, isAny = true)

                            // Every `enum class` really does extend `kotlin.Enum<T>` at the metadata level, but
                            // `kotlin/Enum` -- like every other Kotlin compiler built-in -- has no physical `.class`
                            // file in `kotlin-stdlib`. Recognized by name alone here too, exactly like `kotlin/Any`
                            // above, so it is a real (non-Any) class-kind candidate rather than a spurious
                            // "unresolved supertype" diagnostic on every single enum this front-end extracts.
                            "kotlin/Enum" -> SupertypeCandidate(supertype, isInterface = false, isAny = false)

                            // kotlin/Throwable is a compiler built-in with no `.class` file either; the mapper
                            // renders it as java.lang.Throwable.
                            "kotlin/Throwable" -> SupertypeCandidate(supertype, isInterface = false, isAny = false)

                            in COLLECTION_SUPERTYPE_CLASSIFIERS -> {
                                // Same treatment as kotlin/Any and kotlin/Enum above: recognized by name alone, never
                                // resolved through the classpath index, which can never succeed for one of these on any
                                // classpath, by construction.
                                SupertypeCandidate(supertype, isInterface = true, isAny = false)
                            }

                            else -> {
                                // kotlin/Function0..N: same no-`.class` shape; the mapper renders them as the real
                                // kotlin.jvm.functions.FunctionN interfaces.
                                if (KOTLIN_FUNCTION_TYPE_CLASSIFIER.matches(name)) {
                                    return@mapNotNull SupertypeCandidate(supertype, isInterface = true, isAny = false)
                                }
                                when (val resolved = index.resolve(name.toAsmInternalName())) {
                                    null ->
                                        diagnostics
                                            .skip(NES(name), "unresolved supertype classifier on the classpath")

                                    else -> SupertypeCandidate(
                                        supertype,
                                        isInterface = resolved.isInterface,
                                        isAny = false,
                                    )
                                }
                            }
                        }
                    }
                    // Whether an explicit (non-Any) supertype is present AT THE METADATA LEVEL, regardless of whether
                    // it resolved -- an unresolved-but-textually-present supertype must not resurrect the Any
                    // placeholder.
                    val hasNonAnySupertype = kmClass.supertypes.any { supertype ->
                        val name = (supertype.classifier as? KmClassifier.Class)?.name
                        name != null && name != KOTLIN_ANY_CLASS_NAME
                    }
                    val superInterfaces = candidates.filter { !it.isAny && it.isInterface }.map { it.type.toKotlin() }
                    // Mirrors IrModuleExtractor.overridesBoxedSupertypeReturn via classpath-resolved KmClass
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
                            val name = (
                                candidate.type.classifier
                                    as? KmClassifier.Class
                            )?.name
                            val interfaceKm = name?.let { index.kmClassOf(it.toAsmInternalName()) }
                            interfaceKm?.primitiveBoundOverridePositions(candidate.type).orEmpty()
                        }.toSet()
                    val classCandidates = candidates.filter { !it.isAny && !it.isInterface }
                    require(classCandidates.size <= 1) {
                        "${kmClass.name}: a Kotlin class has at most one superclass, got ${
                            classCandidates.map { it.type.classifier }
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
                    val isInner = kmClass.isInner
                    val ctorParams = extractPrimaryConstructorParams(primaryCtor, isInner, ownerInternalName)
                    val isOuterGeneric = isInner && ownerInternalName != null &&
                        index.kmClassOf(ownerInternalName)?.typeParameters?.isNotEmpty() == true
                    val secondaryConstructors =
                        extractSecondaryConstructors(kmClass, AsmClassFacts.hiddenMethodsOf(classFile.node))

                    // This class's own JVM internal name -- always read directly off classFile (its own self-reported
                    // ASM name), never re-derived from ownerInternalName/pkg/simpleName by hand (unlike
                    // IrModuleExtractor, which must build it because IR has no ASM node at all yet).
                    val classInternalName = classFile.internalName

                    // The owning-class facts MetadataMemberExtractor's synthesized-member filter needs.
                    val ownerFacts = OwnerFacts(isData = kmClass.isData, kind = kind)
                    val inheritedProperties by lazy { InheritedPropertyNames.of(kmClass, index) }

                    val isSealed = kmClass.modality == Modality.SEALED
                    val sealedSubclasses = if (isSealed) {
                        kmClass.sealedSubclasses.map { className ->
                            className.toKSealedSubclass()
                        }
                    } else {
                        []
                    }
                    val permittedSubclasses = if (isSealed) AsmClassFacts.permittedSubclassesOf(classFile.node) else []

                    val enumEntries = if (kind == KDeclKind.ENUM_CLASS) {
                        // `@Metadata` alone cannot distinguish a bodied entry: kotlinc compiles a bodied entry to
                        // its own synthetic `<Owner>$<Entry>` class, listed in the owner's InnerClasses attribute.
                        // classFile.node is the same ClassNode MetadataReader already parsed -- no second ASM read.
                        val innerNames = AsmClassFacts.innerClassNamesOf(classFile.node)
                        kmClass.kmEnumEntries.map { entry ->
                            KEnumEntry(
                                name = NES(entry.name),
                                hasBodyOverride = classInternalName.child(entry.name).toString() in innerNames,
                            )
                        }
                    } else {
                        []
                    }

                    val nested = kmClass.nestedClasses.mapNotNull { nestedSimpleName ->
                        // nestedClasses gives a plain relative simple name, so no toAsmInternalName() is needed
                        // (see this file's own class KDoc).
                        val nestedInternalName = classInternalName.child(nestedSimpleName)
                        val resolved = index.resolve(nestedInternalName)
                        val nestedKmClass = (resolved as? ResolvedClassifier.KotlinAuthored)?.kmClass
                        if (resolved == null || nestedKmClass == null) {
                            diagnostics.skip(
                                nestedInternalName.toNonEmptyString(),
                                "unresolved nested class on the classpath",
                            )
                        } else {
                            callRecursive(
                                resolved.classFile,
                                nestedKmClass,
                                OwnerContext(classInternalName, contextOf<TypeParameterScope>()),
                            )
                        }
                    }

                    val shape: KClassShape = when (kind) {
                        KDeclKind.CLASS -> KPlainClass(
                            isData = kmClass.isData,
                            isInner = isInner,
                            isOuterGeneric = isOuterGeneric,
                            isValueClass = kmClass.isValue,
                            isSealed = isSealed,
                            sealedSubclasses = sealedSubclasses,
                            permittedSubclasses = permittedSubclasses,
                        )

                        KDeclKind.INTERFACE -> KInterface(
                            isSealed = isSealed,
                            sealedSubclasses = sealedSubclasses,
                            permittedSubclasses = permittedSubclasses,
                        )

                        KDeclKind.OBJECT -> KObject(
                            isCompanion = kmClass.kind == ClassKind.COMPANION_OBJECT,
                            isData = kmClass.isData,
                        )

                        KDeclKind.ENUM_CLASS -> KEnumClass(entries = enumEntries)
                    }
                    val hiddenMethods = AsmClassFacts.hiddenMethodsOf(classFile.node)
                    val declaredFunctions = kmClass.functions.mapNotNull { fn ->
                        members.extractFunction(
                            fn,
                            classInternalName,
                            owner = ownerFacts,
                            hostBytes = { index.bytesOf(classInternalName) },
                            classBytes = index::bytesOf,
                            hiddenMethods = hiddenMethods,
                        )
                    }
                    val extractedProperties = kmClass.properties.map { property ->
                        members.extractProperty(property, classInternalName, owner = ownerFacts)
                    }
                    return@DeepRecursiveFunction KClassDecl(
                        packageName = packageName,
                        simpleName = simpleName,
                        shape = shape,
                        typeParameters = kmClass.typeParameters.map { it.toKotlin() },
                        superClass = superClass,
                        superInterfaces = superInterfaces,
                        functions = (declaredFunctions + extractedProperties.flatMap { it.functions })
                            .asSequence()
                            .map { decl ->
                                val position = decl.name.toString() to decl.valueParameters.size
                                if (position in primitiveBoundOverridePositions) {
                                    decl.copy(
                                        returnType = decl.returnType
                                            .copy(overridesPrimitiveGenericSupertypeMember = true),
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
                                // resolves under decl.name.
                                if (kmClass.isValue || kind == KDeclKind.OBJECT) {
                                    val realName = decl.jvmMethodName
                                    val arity = decl.jvmArity
                                    decl.copy(
                                        hasDispatchableTwin =
                                            classFile.hasRealDispatchableTwin(decl.name, arity) ||
                                                (
                                                    realName != null &&
                                                        classFile.hasRealDispatchableTwin(realName, arity)
                                                ),
                                    )
                                } else {
                                    decl
                                }
                            }.toList(),
                        properties = extractedProperties
                            .asSequence()
                            .flatMap { it.properties }
                            .map { decl ->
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
                                            arity = 0,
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
                                // An unreadable supertype counts as an override, the side that never patches a
                                // bridge over an inherited final accessor. A property whose getter erases to Nothing or a
                                // mangled value class keeps the alias the emitter already links against, except a
                                // value class var that overrides an aliased var, which must repeat the inherited alias.
                                val overrides = inheritedProperties.overrides(decl.name, decl.jvmGetterName)
                                val overridesAliasedVar = inheritedProperties.overridesAliasedVar(decl.name)
                                val overridesAliasedValueClassVar = decl.isMutable && decl.type.isValueClass &&
                                    overrides == true && overridesAliasedVar
                                decl.copy(
                                    isOverride = decl.isOverride || overridesAliasedValueClassVar ||
                                        (
                                            (decl.isAbstract || decl.type.hasPlainReferenceErasure()) &&
                                                (overrides ?: true)
                                        ),
                                    overridesAliasedVar = overridesAliasedVar,
                                    jvmGetterName = if (overridesAliasedValueClassVar) {
                                        decl.jvmGetterName?.let { kotlinGetterName(decl.name) }
                                    } else {
                                        decl.jvmGetterName
                                    },
                                )
                            }.toList(),
                        primaryConstructorParams = ctorParams,
                        secondaryConstructors = secondaryConstructors,
                        nested = nested,
                        isAbstract = kmClass.modality == Modality.ABSTRACT || kmClass.modality == Modality.SEALED ||
                            kind == KDeclKind.INTERFACE,
                        visibility = kmClass.visibility.toKotlin(),
                        location = contextOf<KSourceLocation>(),
                        primaryConstructorVisibility = primaryCtor?.visibility?.toKotlin() ?: KVisibility.PUBLIC,
                        hasPrimaryConstructor = primaryCtor != null,
                    )
                }
            }
        }

    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun extractPrimaryConstructorParams(
        primaryCtor: KmConstructor?,
        isInner: Boolean,
        ownerInternalName: JvmInternalName?,
    ): List<KValueParam> {
        val declaredCtorParams = primaryCtor?.valueParameters.orEmpty().map { it.toKotlin() }
        // Only the single-level case is supported; a generic outer's type parameters are promoted by the mapper.
        val outerParam = ifOrNull(isInner && ownerInternalName != null) {
            KValueParam(
                name = freshName(OUTER_BASE_NAME, declaredCtorParams.map { it.name }),
                type = outerTypeRefOf(ownerInternalName),
            )
        }
        return listOfNotNull(outerParam) + declaredCtorParams
    }

    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun extractSecondaryConstructors(
        kmClass: KmClass,
        hiddenMethods: Set<String>,
    ): List<KSecondaryConstructor> =
        kmClass.constructors.filter { it.isSecondary && it.jvmMethodKey !in hiddenMethods }.map { ctor ->
            KSecondaryConstructor(
                params = ctor.valueParameters.map { it.toKotlin() },
                location = contextOf<KSourceLocation>(),
                visibility = ctor.visibility.toKotlin(),
            )
        }

    context(location: KSourceLocation, scope: TypeParameterScope)
    private fun ClassName.toKSealedSubclass(): KSealedSubclass {
        val resolved = index.resolve(toAsmInternalName()) ?: diagnostics.skip(
            NES(this@toKSealedSubclass),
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
     * `internal` so the signature-matching logic can be tested directly against hand-built
     * `KmClass`/`KmType` inputs.
     */
    internal fun KmClass.primitiveBoundOverridePositions(appliedType: KmType): Set<Pair<String, Int>> {
        val primitiveBoundParamIds = typeParameters
            .asSequence()
            .withIndex()
            .mapNotNull { [index, typeParam] ->
                val argName = (
                    appliedType.arguments
                        .getOrNull(index)
                        ?.type
                        ?.classifier
                        as? KmClassifier.Class
                )?.name
                typeParam.id.takeIf { argName != null && argName in PRIMITIVE_BACKED_CLASS_NAMES }
            }.toSet()
        return functions
            .asSequence()
            .mapNotNull { fn ->
                val classifier = fn.returnType.classifier
                ifOrNull(classifier is KmClassifier.TypeParameter && classifier.id in primitiveBoundParamIds) {
                    fn.name to fn.valueParameters.size
                }
            }.toSet()
    }

    /** Builds a [KTypeRef] purely from an ASM/JVM internal name (never a metadata `KmType`), converting the
     * owning-chain `$` to `.` to match [KTypeRef]'s own dot-nested simpleName convention. The only caller is
     * the synthesized inner-class outer-instance parameter's type -- metadata carries no `KmType` at all for
     * that captured instance. */
    private fun outerTypeRefOf(ownerInternalName: JvmInternalName): KTypeRef {
        val packageName = ownerInternalName.packagePath
            .takeIf { it.isNotEmpty() }
            ?.replace('/', '.')
            ?.toNonEmpty()
        val simpleName = ownerInternalName.simpleName.replace('$', '.').toNonEmpty()
        return KTypeRef(packageName = packageName, simpleName = simpleName, inEmptyPackage = packageName == null)
    }

    /** [KSourceLocation.UNKNOWN] when a class carries no `SourceFile` attribute at all, otherwise the real
     * (line-0, the one pre-blessed degrading field) location -- never constructs an invalid blank-fileName
     * [KSourceLocation] directly. */
    private fun locationOf(node: ClassNode): KSourceLocation {
        val sourceFile = node.sourceFile
        return if (sourceFile.isNullOrBlank()) KSourceLocation.UNKNOWN else KSourceLocation(NES(sourceFile), 0)
    }

    /**
     * True when this already-parsed `.class` (no second read) declares a real, non-static method named
     * exactly [declaredName] or kotlinc's own `"$declaredName-<hash>"` mangle -- a value-class member's
     * genuine instance-dispatchable twin, as opposed to a static-only compiled shape. [arity] tells an overload
     * apart from an `Any` override of the same name (`toString(unit)` next to `toString()`).
     */
    private fun KotlinClassFile.hasRealDispatchableTwin(declaredName: NonEmptyString, arity: Int): Boolean =
        node.methods.orEmpty().any { method ->
            (method.name == declaredName.toString() || method.name.startsWith("$declaredName-")) &&
                !method.isStatic &&
                Type.getArgumentTypes(method.desc).size == arity
        }

    /**
     * True when this already-parsed `.class` (no second read) declares a real, no-arg, `static` method
     * named exactly [getterName] and NO no-arg, non-static method with that same name -- a `@JvmStatic`
     * property getter on a plain `object`, compiled to a bare static getter with no instance twin.
     */
    private fun KotlinClassFile.hasStaticOnlyGetter(getterName: NonEmptyString): Boolean {
        val noArgCandidates = node.methods.orEmpty().filter { NES(it.name) == getterName && it.desc.startsWith("()") }
        val hasStatic = noArgCandidates.any { it.isStatic }
        val hasInstance = noArgCandidates.any { !it.isStatic }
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
 * `internal` so [MetadataTypeMapperImpl.classifierRef] can apply the identical normalization.
 */
internal fun ClassName.toAsmInternalName(): JvmInternalName = JvmInternalName(replace('.', '$'))

/** The number of JVM parameters kotlinc compiles an instance form of this function with. */
private val KFunctionDecl.jvmArity: Int
    get() = contextParameters.size + listOfNotNull(extensionReceiver).size + valueParameters.size +
        (if (isSuspend) 1 else 0)
