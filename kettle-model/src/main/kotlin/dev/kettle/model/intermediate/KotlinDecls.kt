package dev.kettle.model.intermediate

/**
 * Language-neutral description of the Kotlin declarations Kettle read out of one compilation module.
 *
 * This is the seam ARCHITECTURE.md's pipeline is built around: `kettle-compiler-plugin` fills it in from
 * Kotlin IR, `kettle-mapper` reads it and produces `dev.kettle.model.scala3`. Nothing here may reference
 * `org.jetbrains.kotlin.*` or any Scala/TASTY type — `:kettle-model:checkModelPurity` enforces that
 * mechanically (INFRA-04).
 *
 * Scope was originally Phase 3: classes/interfaces with inheritance, declaration-site generics,
 * objects/companions, and top-level functions/properties. Phase 4 ADDS data classes ([KClassDecl.isData]
 * / [KClassDecl.primaryConstructorParams]) and enum classes ([KDeclKind.ENUM_CLASS] / [KEnumEntry]) as
 * pure additive fields, per this file's own promise — sealed hierarchies and extension functions arrive
 * in Phases 5-6 the same way. Decision A (04-02-PLAN.md): every Kotlin enum entry maps to a Scala 3
 * "simple case" (a `val` in the companion), never a nested case class — Kotlin compiles an enum to ONE
 * JVM class with static fields, so a nested-case-class TASTY shape would make `case Color.Red =>` an
 * always-false `isInstanceOf` test against Kotlin's real bytecode. Phase 5 (05-02) adds
 * [KClassDecl.isSealed] / [KClassDecl.sealedSubclasses] / [KSealedSubclass] as pure additive fields,
 * populated directly from `IrClass.sealedSubclasses` — Kotlin's frontend already ran the whole-module
 * two-pass analysis, so Kettle performs no discovery pass of its own. Phase 6 (06-02) adds
 * [KFunctionDecl.extensionReceiver] as a pure additive, defaulted field — 06-RESEARCH.md measured that
 * Scala 3 desugars `extension (x: T) { ... }` into ordinary, INDEPENDENT `DEFDEF`s with the receiver as
 * parameter clause 1 plus a single `EXTENSION` modifier byte, so no grouping construct and no new
 * declaration type is needed. Phase 8 (08-04) adds `location: KSourceLocation` as a pure additive,
 * defaulted field on [KClassDecl], [KFunctionDecl] and [KPropertyDecl] — real Kotlin source position,
 * populated by `IrModuleExtractor` from `IrFile.fileEntry`, so an [UnsupportedFeature] diagnostic can name
 * where in the user's source the gap is, not just which declaration. Phase 8 (08-05) adds
 * [KFileDecl.jvmFacadeInternalName] plus [KFunctionDecl.jvmOwnerInternalName] /
 * [KPropertyDecl.jvmOwnerInternalName], all pure additive defaulted fields — the real Kotlin JVM host
 * class a runtime-backing forwarder must call into, closing the `NoSuchFieldError: MODULE$` gap for
 * Kettle's `$package` facades and plain-object module classes.
 */

/** Kotlin declaration-site variance. */
enum class KVariance { INVARIANT, IN, OUT }

/** The subset of `org.jetbrains.kotlin.descriptors.ClassKind` Kettle handles. */
enum class KDeclKind { CLASS, INTERFACE, OBJECT, ENUM_CLASS }

/** Kotlin visibility, kept whole so later phases can filter without re-extracting. */
enum class KVisibility { PUBLIC, PROTECTED, INTERNAL, PRIVATE }

/**
 * A reference to a type by name.
 *
 * [packageName] is empty exactly when [isTypeParameterRef] is true — a reference to an enclosing
 * declaration's type parameter, which has no package.
 */
data class KTypeRef(
    val packageName: String,
    val simpleName: String,
    val typeArguments: List<KTypeRef> = emptyList(),
    val isTypeParameterRef: Boolean = false,
    val isNullable: Boolean = false,
    /**
     * True when this reference resolves to a Kotlin `@JvmInline value class` (FUTURE-05,
     * `.planning/FEATURE-PARITY.md`). Found 2026-08-29 (not assumed): a value class's real compiled ABI is
     * fundamentally incompatible with Kettle's ordinary-class mapping — its primary constructor's real
     * `<init>` is PRIVATE+SYNTHETIC (construction instead goes through a static `constructor-impl` factory
     * that returns the UNBOXED underlying value, never a `Wrapper` reference in the common case), and any
     * method taking the value class as a PARAMETER gets kotlinc's own undocumented internal name-mangling
     * hash suffix (`-jj2u0mU`-style) to avoid an erasure collision. Before this field existed, Kettle
     * mapped a value class as an ordinary class with none of this accounted for — TYPECHECKED fine from a
     * real Scala 3 consumer, then genuinely THREW `InvocationTargetException` at runtime the moment a
     * value-class-typed function was actually called (measured directly, the SAME silent-breakage shape
     * FUTURE-01/reified had). `Scala3TypeMapping.unrepresentableReason` now treats a value-class reference
     * as intrinsically unrepresentable, refusing every OTHER declaration that uses it as a
     * parameter/return/property type — the class's OWN declaration was already (silently, since 08-01,
     * before this field existed) excluded from extraction entirely, `IrModuleExtractor.extractClass`'s own
     * `irClass.isValue` early-return, so [KClassDecl.isValueClass] never actually reaches this field's own
     * consumer today (`KotlinToScala3Mapper.mapClassDef`'s check is a currently-unreachable backstop, kept
     * documented rather than removed — see that check's own comment). Full mangling/boxing support is NOT
     * attempted here (a separately-scoped, materially larger feature).
     */
    val isValueClass: Boolean = false,
    /**
     * VALCLASS-01 (Phase 17): when [isValueClass], the single primary-constructor parameter's type
     * (`Meters(val v: Double)` -> `kotlin.Double`; `kotlin.UInt` -> `kotlin.Int`). Null when not a value
     * class OR the value class is not single-field / its field type could not be read. The table-stakes
     * erase path in `Scala3TypeMapping.tableStakesValueClassUnderlying` fires only when this is a primitive
     * or `String` — every other value-class shape stays refused by the unchanged `unrepresentableReason`
     * chain, so this field is purely additive and position-scoped (never consulted from `toScala3`).
     */
    val valueClassUnderlying: KTypeRef? = null,
    /**
     * VALCLASS-02 (Phase 17, 17-03 — `17-VALUE-CLASS-VERDICT.md` `iface-impl guard: targeted`): true when
     * [isValueClass] AND the value class declares at least one supertype other than `kotlin.Any` (i.e. it
     * implements an interface, such as `@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal>`).
     * Such a value class is kept REFUSED in v1.1 (a scope decision per `17-CONTEXT.md`): kotlinc would box
     * it whenever it is used AS the interface, and the table-stakes erase cannot represent that.
     * `Scala3TypeMapping.tableStakesValueClassUnderlying` gates on `!valueClassHasExtraSupertype`. Additive,
     * defaulted false, so every pre-Phase-17 and every 17-02 caller is unaffected.
     */
    val valueClassHasExtraSupertype: Boolean = false,
) {
    init {
        require(simpleName.isNotBlank()) { "KTypeRef needs a simple name" }
        require(isTypeParameterRef == packageName.isEmpty()) {
            "a type-parameter ref must have an empty package and a named type must have one; got " +
                "packageName='$packageName', isTypeParameterRef=$isTypeParameterRef"
        }
    }

    /** `kotlin.String`, or just `T` for a type-parameter reference. */
    val dottedName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"

    override fun toString(): String = dottedName + if (typeArguments.isEmpty()) "" else typeArguments.joinToString(", ", "<", ">")

    companion object {
        /** Reference to the type parameter named [name] of an enclosing declaration. */
        fun typeParameter(name: String): KTypeRef = KTypeRef(packageName = "", simpleName = name, isTypeParameterRef = true)
    }
}

/** A declaration-site type parameter with its Kotlin variance and upper bounds. */
data class KTypeParam(
    val name: String,
    val variance: KVariance = KVariance.INVARIANT,
    val upperBounds: List<KTypeRef> = emptyList(),
    /**
     * True for a Kotlin `reified` type parameter (`inline fun <reified T> ...`) — FUTURE-01
     * (`.planning/FEATURE-PARITY.md`). Reification is achieved ENTIRELY by kotlinc inlining the function's
     * SOURCE at every call site, substituting the real type argument directly into the inlined code; the
     * function's own separately-compiled fallback method (kept for Java interop/reflection) has no
     * parameter carrying that type info at all, so calling it directly — which is unavoidable for a Scala
     * caller, which cannot inline Kotlin source — throws at runtime rather than doing anything useful
     * (measured: a real `InvocationTargetException`, not a clean typecheck-time refusal, BEFORE this field
     * existed). `KotlinToScala3Mapper.mapFunction` refuses the WHOLE function when any type parameter here
     * is reified, matching `UnsupportedFeature.REIFIED_TYPE_PARAMETER`'s already-declared (previously
     * unused) category.
     */
    val isReified: Boolean = false,
) {
    init {
        require(name.isNotBlank()) { "KTypeParam needs a name" }
    }
}

/**
 * One regular value parameter. Receiver and context parameters are NOT represented — see KFunctionDecl.
 *
 * [hasDefault] (FIDELITY-01, trailing-default-overload half) is true when this parameter carries a Kotlin
 * default value (`IrValueParameter.defaultValue != null`). Additive, defaulted false so every pre-existing
 * caller (including [KFunctionDecl.extensionReceiver]/[KFunctionDecl.contextParameters], which reuse this
 * type but can never themselves carry a Kotlin default) is unaffected.
 */
data class KValueParam(
    val name: String,
    val type: KTypeRef,
    val hasDefault: Boolean = false,
) {
    init {
        require(name.isNotBlank()) { "KValueParam needs a name" }
    }
}

/**
 * A function declaration — signature only. Bodies arrive in Phase 7 (BODY-01/BODY-02).
 *
 * [valueParameters] holds only `IrParameterKind.Regular` parameters. [extensionReceiver] (Phase 6,
 * EXT-01) now carries the extension receiver — it reuses [KValueParam] verbatim because a receiver is
 * structurally identical to a regular value parameter and differs only positionally and flag-wise.
 * [contextParameters] (Phase 10, CTXREC-01) now carries Kotlin context parameters, elevated from
 * [skippedParameterKinds] exactly the way [extensionReceiver] was in Phase 6. [skippedParameterKinds] is
 * retained as the general escape hatch for any parameter kind Kettle cannot yet represent; as of Phase 10
 * the extractor populates it for no kind, so [isOutOfScope] is reachable only from a hand-built
 * declaration.
 */
data class KFunctionDecl(
    val name: String,
    val returnType: KTypeRef,
    val typeParameters: List<KTypeParam> = emptyList(),
    val valueParameters: List<KValueParam> = emptyList(),
    val extensionReceiver: KValueParam? = null,
    /**
     * Kotlin CONTEXT PARAMETERS (`context(logger: Logger) fun greet(...)`), in Kotlin source declaration
     * order — CTXREC-01, Phase 10.
     *
     * These are Kotlin 2.4.0's STABLE `context(name: Type)` context parameters, NOT the older unnamed
     * `context(Foo)` "context receivers" (`-Xcontext-receivers`, being removed upstream) that FUTURE-02's
     * own label still names. Measured by `ContextParameterIrProbeTest` (10-02) against the pinned
     * kotlin-compiler: `IrParameterKind.Context`'s name is ALREADY a legal identifier (e.g. `logger`), so
     * unlike [extensionReceiver] there is no `receiverName()`-style synthesis — the raw IR name is used
     * directly. They precede [extensionReceiver] and [valueParameters] in both IR order and in the real
     * compiled JVM method descriptor.
     */
    val contextParameters: List<KValueParam> = emptyList(),
    val hasParameterClause: Boolean = true,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val skippedParameterKinds: List<String> = emptyList(),
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The JVM internal name of the class that really declares this member's implementation — a file
     * facade for a top-level/extension function, or the owning class/object otherwise. Empty when
     * unknown; a runtime-backing forwarder is then skipped rather than guessed (08-05).
     */
    val jvmOwnerInternalName: String = "",
    /**
     * True when this function carries Kotlin's `operator` modifier (`IrSimpleFunction.isOperator`,
     * FIDELITY-02). The compiled JVM method name is UNCHANGED by this modifier — `operator fun plus(...)`
     * still compiles to a plain method literally named `plus` — this flag exists purely so
     * `KotlinToScala3Mapper` can offer an ADDITIONAL Scala-symbolic-named forwarder (`+`, `apply`, ...) for
     * the recognized subset of Kotlin operator conventions, alongside the always-unchanged plain-named
     * method.
     */
    val isOperator: Boolean = false,
    /**
     * COMPANION-02: the real compiled JVM method name (`KmFunction.signature?.name`) when it DIVERGES from
     * [name] — i.e. an `@JvmName`-renamed declaration such as http4k's
     * `@JvmName("create") operator fun invoke`. Null whenever the two agree (the overwhelmingly common
     * case) and null on the IR extraction path, so every consumer's `?: <source name>` fallback preserves
     * pre-Phase-38 behaviour by construction.
     */
    val jvmMethodName: String? = null,
) {
    init {
        require(name.isNotBlank()) { "KFunctionDecl needs a name" }
        require(extensionReceiver == null || valueParameters.none { it.name == extensionReceiver.name }) {
            "$name's extension receiver is named '${extensionReceiver?.name}', which collides with one of " +
                "its own value parameters"
        }
        require(contextParameters.map { it.name }.toSet().size == contextParameters.size) {
            "$name has duplicate context-parameter names: ${contextParameters.map { it.name }}"
        }
        require(contextParameters.none { cp -> valueParameters.any { it.name == cp.name } }) {
            "$name has a context parameter whose name collides with one of its own value parameters: " +
                contextParameters.map { it.name }.filter { n -> valueParameters.any { it.name == n } }
        }
        require(extensionReceiver == null || contextParameters.none { it.name == extensionReceiver.name }) {
            "$name has a context parameter named '${extensionReceiver?.name}', which collides with its " +
                "extension receiver"
        }
    }

    /** True when this declaration uses a Kotlin feature Phase 3 cannot represent faithfully. */
    val isOutOfScope: Boolean get() = skippedParameterKinds.isNotEmpty()

    /** True when this is a Kotlin extension function — it declares an extension receiver. */
    val isExtension: Boolean get() = extensionReceiver != null

    /** True when this function declares at least one Kotlin context parameter (CTXREC-01). */
    val isContextual: Boolean get() = contextParameters.isNotEmpty()
}

/**
 * A property declaration — type only, no initialiser (Phase 7).
 *
 * Kotlin extension PROPERTIES are a distinct construct with no coverage in EXT-01/EXT-02's wording and
 * no measured shape (06-RESEARCH.md Pitfall 4) — they remain unrepresented and out of scope. Do not
 * conflate them with [KFunctionDecl.extensionReceiver].
 */
data class KPropertyDecl(
    val name: String,
    val type: KTypeRef,
    val isMutable: Boolean = false,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The JVM internal name of the class that really declares this member's implementation — a file
     * facade for a top-level/extension function, or the owning class/object otherwise. Empty when
     * unknown; a runtime-backing forwarder is then skipped rather than guessed (08-05).
     */
    val jvmOwnerInternalName: String = "",
    /**
     * COMPANION-01: the real compiled getter-method name (`KmProperty.getterSignature?.name`), or null when
     * kotlinc compiled NO getter at all — the `@JvmField` shape, where the property is a hoisted static
     * field instead. Null on the IR extraction path, which does not compute this fact (38-RESEARCH.md Open
     * Question 2): every consumer must fall back to its pre-Phase-38 behaviour when this is null.
     */
    val jvmGetterName: String? = null,
    /** COMPANION-01: the real compiled backing-field name (`KmProperty.fieldSignature?.name`), or null when
     *  the property has no backing field. An ORDINARY `val` has BOTH this and [jvmGetterName]; only a
     *  `@JvmField`-hoisted one has this WITHOUT [jvmGetterName]. */
    val jvmFieldName: String? = null,
) {
    init {
        require(name.isNotBlank()) { "KPropertyDecl needs a name" }
    }
}

/**
 * One `IrEnumEntry` of a Kotlin `enum class`.
 *
 * [constructorArguments] is deliberately NOT modelled: Phase 4 emits signatures only, and the entry's
 * arguments are visible through the enum class's own properties. [hasBodyOverride] mirrors
 * `IrEnumEntry.correspondingClass != null` — an entry with an anonymous-class body. Per 04-02's
 * Decision A such an entry is still emitted as a plain companion `val`, losing its extra members, and
 * the mapper (04-05) MUST report a diagnostic rather than drop it silently.
 */
data class KEnumEntry(
    val name: String,
    val hasBodyOverride: Boolean = false,
) {
    init {
        require(name.isNotBlank()) { "KEnumEntry needs a name" }
    }

    val isOutOfScope: Boolean get() = hasBodyOverride
}

/**
 * One DIRECT subclass of a Kotlin sealed class/interface, as reported by the Kotlin frontend's own
 * whole-module analysis (`FirSealedClassInheritorsProcessor` -> `IrClass.sealedSubclasses`).
 *
 * Direct children only, at every level: a grandchild is recorded against its own immediate sealed parent
 * and never against an ancestor, so no transitive-closure computation is needed or wanted (SEALED-03).
 *
 * [isObject] distinguishes a `object Bar : Shape` subtype from a class subtype: the two need DIFFERENT
 * `@scala.annotation.internal.Child` argument shapes on the Scala 3 side (a term reference versus a type
 * reference — 05-01's measured CLASS_CHILD_ARGUMENT_TAGS vs OBJECT_CHILD_ARGUMENT_TAGS).
 *
 * [isTopLevel] is false when the subclass is declared INSIDE another class's body. Kettle emits one
 * `.tasty` per top-level declaration and reports a diagnostic for every nested non-companion class, so a
 * non-top-level child is one Kettle cannot emit — the mapper must then refuse to seal the hierarchy at
 * all rather than emit a `@Child` pointing at a type that will never exist (which would give a Scala 3
 * consumer a false-safe exhaustive `match` and a real runtime `MatchError` risk).
 */
data class KSealedSubclass(
    val type: KTypeRef,
    val isObject: Boolean = false,
    val isTopLevel: Boolean = true,
) {
    init {
        require(!type.isTypeParameterRef) { "a sealed subclass must be a named type, got ${type.dottedName}" }
    }
}

// DEFARG-03, secondary ctor scope: refuse (14-DEFARG-VERDICT.md)

/**
 * One Kotlin SECONDARY constructor (`constructor(...) : this(...)`), carried on [KClassDecl] purely so
 * `KotlinToScala3Mapper` (`kettle-mapper`) can DIAGNOSE one -- it is never turned into a `Scala3DefDef`
 * anywhere (`14-DEFARG-VERDICT.md`, Table C: representing/emitting a secondary constructor at all is
 * beyond Phase 14's confinement rule). Before Phase 14 a secondary constructor was a STRUCTURAL absence
 * from the whole extracted model (`IrConstructor` excluded from every `filterIsInstance<IrSimpleFunction>()`
 * walk); this field exists ONLY so a defaulted secondary-constructor parameter, which was previously an
 * undiagnosed silent drop, gets a located [UnsupportedConstruct.DEFAULT_ARGUMENT] diagnostic instead — the
 * same extractor-can't-refuse/mapper-refuses-with-propagated-reason precedent [KClassDecl.isOuterGeneric]
 * established in Phase 13 and [KTypeAliasDecl.typeParameterNames] established in Phase 12.
 */
data class KSecondaryConstructor(
    val params: List<KValueParam>,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
)

/**
 * A class, interface, object or enum class.
 *
 * [superClass] is Kotlin's single class parent, [superInterfaces] its interface parents. The extractor
 * partitions `IrClass.superTypes` by `IrType.isInterface()` rather than by position — 03-RESEARCH.md
 * Pitfall C: the IR list is flat with no guaranteed ordering.
 *
 * A companion object appears as a [nested] entry of its owner with `kind == OBJECT` and
 * [isCompanion] == true. There is no back-pointer: containment IS the companion relationship, matching
 * the measured TASTY layout (03-01 `<measured_facts>` Shape 5).
 *
 * [isData] / [primaryConstructorParams] and [enumEntries] are Phase 4 additions (04-02): a data class's
 * primary-constructor properties, in declaration order, and an enum class's entries, in declaration
 * order. Both are additive and defaulted so every Phase 3 call site is unaffected.
 */
data class KClassDecl(
    val packageName: String,
    val simpleName: String,
    val kind: KDeclKind,
    val typeParameters: List<KTypeParam> = emptyList(),
    val superClass: KTypeRef? = null,
    val superInterfaces: List<KTypeRef> = emptyList(),
    val functions: List<KFunctionDecl> = emptyList(),
    val properties: List<KPropertyDecl> = emptyList(),
    val isData: Boolean = false,
    val primaryConstructorParams: List<KValueParam> = emptyList(),
    val enumEntries: List<KEnumEntry> = emptyList(),
    val isSealed: Boolean = false,
    val sealedSubclasses: List<KSealedSubclass> = emptyList(),
    val nested: List<KClassDecl> = emptyList(),
    val isCompanion: Boolean = false,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /** True for a Kotlin `@JvmInline value class` (FUTURE-05) — see [KTypeRef.isValueClass]'s own KDoc for
     *  why this refuses the WHOLE class declaration rather than attempting to represent it. */
    val isValueClass: Boolean = false,
    /**
     * True for a Kotlin `inner class` — a nested class holding an implicit reference to an instance of
     * its outer class (INNER-01, Phase 13). Nothing read `IrClass.isInner` before Phase 13, so an
     * `inner class` reached the mapper indistinguishable from a static nested one, with its outer
     * receiver silently dropped by the extractor's `IrParameterKind.Regular` filter — a real, SILENT
     * wrong-arity `NoSuchMethodError` for any Scala consumer who constructed one.
     */
    val isInner: Boolean = false,
    /**
     * True when an [isInner] class's OUTER class declares its own type parameters, so the inner class
     * captures them. Deliberately NOT represented in Phase 13 (`.planning/REQUIREMENTS.md` § Inner
     * Classes, "Deferred (v2+)"): the flag exists solely so `KotlinToScala3Mapper` can refuse the case
     * with a located [UnsupportedConstruct.INNER_CLASS] diagnostic. It is carried on the declaration
     * rather than filtered out in the extractor because the extractor has NO diagnostic channel — the
     * `UnsupportedFeature` registry is populated exclusively by `KotlinToScala3Mapper.refuse`. This is
     * the same extractor-can't-refuse/mapper-refuses pattern `KTypeAliasDecl.typeParameterNames`
     * established in Phase 12 (12-02).
     */
    val isOuterGeneric: Boolean = false,
    /**
     * This class's SECONDARY constructors (DEFARG-03, Phase 14) — see [KSecondaryConstructor]'s own KDoc
     * for why this exists purely for diagnosis. Empty before Phase 14 (and for every class with no
     * secondary constructor after it).
     */
    val secondaryConstructors: List<KSecondaryConstructor> = emptyList(),
) {
    init {
        require(simpleName.isNotBlank()) { "KClassDecl needs a simple name" }
        require(!isOuterGeneric || isInner) {
            "$simpleName is marked isOuterGeneric but is not an inner class"
        }
        require(kind != KDeclKind.INTERFACE || superClass == null) {
            "$simpleName is an interface but declares a super CLASS ${superClass?.dottedName}"
        }
        require(!isCompanion || kind == KDeclKind.OBJECT) {
            "$simpleName is marked companion but its kind is $kind"
        }
        // DATAOBJ-01 (Phase 31): Kotlin 1.9+'s `data object` is the zero-constructor-parameter singleton variant
        // of `data class` -- `isData = true`, `kind = KDeclKind.OBJECT`, ZERO primary-constructor parameters, and
        // (by Kotlin's own design) NO `copy`/`componentN`. Both of the guards below encoded "data => a class with
        // at least one parameter", so extraction of a real `data object` threw straight out of
        // `DerivedJarAssembler.assemble` and aborted the WHOLE containing jar's derivation -- reproduced against
        // real, unmodified org.http4k:http4k-core:6.58.0.0 (`BodyMode$Memory`), 31-RESEARCH.md § Summary. The
        // `kind == KDeclKind.OBJECT` alternative is deliberately the NARROWEST relaxation that admits that one
        // legal shape: a `data class` with an empty primary constructor, a `data interface` and a
        // `data enum class` all still throw (pinned in both directions by `DataObjectRequireTest`).
        require(!isData || primaryConstructorParams.isNotEmpty() || kind == KDeclKind.OBJECT) {
            "$simpleName is a data class but has no primary-constructor parameters; Kotlin requires a data " +
                "class primary constructor to have at least one parameter"
        }
        require(!isData || kind == KDeclKind.CLASS || kind == KDeclKind.OBJECT) {
            "$simpleName is marked data but its kind is $kind"
        }
        require(enumEntries.isEmpty() || kind == KDeclKind.ENUM_CLASS) {
            "$simpleName declares ${enumEntries.size} enum entries but its kind is $kind"
        }
        require(primaryConstructorParams.map { it.name }.toSet().size == primaryConstructorParams.size) {
            "$simpleName has duplicate primary-constructor parameter names"
        }
        require(!isSealed || kind == KDeclKind.CLASS || kind == KDeclKind.INTERFACE) {
            "$simpleName is marked sealed but its kind is $kind; Kotlin seals only classes and interfaces"
        }
        require(sealedSubclasses.isEmpty() || isSealed) {
            "$simpleName declares ${sealedSubclasses.size} sealed subclasses but is not sealed"
        }
        require(sealedSubclasses.map { it.type.dottedName }.toSet().size == sealedSubclasses.size) {
            "$simpleName has duplicate sealed subclasses: ${sealedSubclasses.map { it.type.dottedName }}"
        }
    }

    val fullName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"

    /** The companion object declared inside this class, if any. */
    val companion: KClassDecl? get() = nested.firstOrNull { it.isCompanion }

    /** Primary-constructor parameter names, in declaration order — Kotlin's `componentN` order and Scala's `_N` order. */
    val caseFieldNames: List<String> get() = primaryConstructorParams.map { it.name }

    /** Enum entries paired with their zero-based ordinal, which is list position (Kotlin's own `ordinal`). */
    val enumEntriesWithOrdinal: List<Pair<KEnumEntry, Int>>
        get() = enumEntries.mapIndexed { index, entry -> entry to index }
}

/**
 * One top-level Kotlin `typealias`. This declaration is the ONLY place an alias survives: Fir2Ir expands
 * every USE site, so downstream type mapping never sees an alias reference (12-RESEARCH.md § 1).
 *
 * [typeParameterNames] is non-empty only for a GENERIC alias (`typealias N<T> = ...`), which Phase 12
 * deliberately does not support — a Scala 3 generic alias needs a type lambda (`LAMBDAtpt`), whose TASTY
 * shape is unmeasured. It is carried here rather than filtered out in the extractor because the extractor
 * has no diagnostic channel: only `KotlinToScala3Mapper` can refuse it with a located, categorized
 * `UnsupportedFeature`, which is this project's "skip with warning, never abort" contract.
 */
data class KTypeAliasDecl(
    val name: String,
    val target: KTypeRef,
    val typeParameterNames: List<String> = emptyList(),
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
) {
    init {
        require(name.isNotBlank()) { "KTypeAliasDecl needs a name" }
    }
}

/** Everything Kettle read out of one Kotlin source file. */
data class KFileDecl(
    val packageName: String,
    val fileName: String,
    val classes: List<KClassDecl> = emptyList(),
    val topLevelFunctions: List<KFunctionDecl> = emptyList(),
    val topLevelProperties: List<KPropertyDecl> = emptyList(),
    /**
     * The JVM internal name of the class kotlinc really emits for this file's top-level declarations,
     * e.g. `arrow/core/EitherKt`. Read from Kotlin's own frontend rather than derived from the file name,
     * because `@file:JvmName` and `@file:JvmMultifileClass` both change it (08-02 measured all three
     * cases). Empty when the file declares no top-level functions or properties.
     */
    val jvmFacadeInternalName: String = "",
    /** Public top-level `typealias` declarations (TYPEALIAS-01/02, Phase 12). */
    val topLevelTypeAliases: List<KTypeAliasDecl> = emptyList(),
) {
    init {
        require(fileName.isNotBlank()) { "KFileDecl needs a file name" }
    }

    /**
     * Base name of the Scala 3 `$package` module that will hold this file's top-level declarations.
     *
     * `Tops.kt` -> `Tops`, so the emitted module is `Tops$package` and the file is `Tops$package.tasty`.
     * Measured: Scala 3 materialises this module INTO TASTY — it is not a bytecode-only artefact
     * (03-01 `<measured_facts>` Shape 6, which refutes 03-RESEARCH.md Pattern 3).
     */
    val facadeBaseName: String
        get() =
            fileName
                .substringAfterLast('/')
                .substringBeforeLast('.')
                .replaceFirstChar { it.uppercaseChar() }

    val hasTopLevelDeclarations: Boolean
        get() = topLevelFunctions.isNotEmpty() || topLevelProperties.isNotEmpty() || topLevelTypeAliases.isNotEmpty()
}

/** Everything Kettle read out of one Kotlin compilation module. */
data class KModule(
    val files: List<KFileDecl> = emptyList(),
)
