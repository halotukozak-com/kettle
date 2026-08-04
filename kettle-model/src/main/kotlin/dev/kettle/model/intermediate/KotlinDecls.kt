package dev.kettle.model.intermediate

/**
 * Language-neutral description of the Kotlin declarations Kettle read out of one compilation module.
 *
 * This is the seam ARCHITECTURE.md's pipeline is built around: `kettle-compiler-plugin` fills it in from
 * Kotlin IR, `kettle-mapper` reads it and produces `dev.kettle.model.scala3`. Nothing here may reference
 * `org.jetbrains.kotlin.*` or any Scala/TASTY type — `:kettle-model:checkModelPurity` enforces that
 * mechanically (INFRA-04).
 *
 * Scope is deliberately Phase 3: classes/interfaces with inheritance, declaration-site generics,
 * objects/companions, and top-level functions/properties. Data classes, enums, sealed hierarchies and
 * extension functions arrive in Phases 4-6 and will ADD fields here rather than reshape these types.
 */

/** Kotlin declaration-site variance. */
enum class KVariance { INVARIANT, IN, OUT }

/** The subset of `org.jetbrains.kotlin.descriptors.ClassKind` Phase 3 handles. */
enum class KDeclKind { CLASS, INTERFACE, OBJECT }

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

    override fun toString(): String =
        dottedName + if (typeArguments.isEmpty()) "" else typeArguments.joinToString(", ", "<", ">")

    companion object {
        /** Reference to the type parameter named [name] of an enclosing declaration. */
        fun typeParameter(name: String): KTypeRef =
            KTypeRef(packageName = "", simpleName = name, isTypeParameterRef = true)
    }
}

/** A declaration-site type parameter with its Kotlin variance and upper bounds. */
data class KTypeParam(
    val name: String,
    val variance: KVariance = KVariance.INVARIANT,
    val upperBounds: List<KTypeRef> = emptyList(),
) {
    init { require(name.isNotBlank()) { "KTypeParam needs a name" } }
}

/** One regular value parameter. Receiver and context parameters are NOT represented — see KFunctionDecl. */
data class KValueParam(val name: String, val type: KTypeRef) {
    init { require(name.isNotBlank()) { "KValueParam needs a name" } }
}

/**
 * A function declaration — signature only. Bodies arrive in Phase 7 (BODY-01/BODY-02).
 *
 * [valueParameters] holds only `IrParameterKind.Regular` parameters. Extension receivers and context
 * parameters are Phase 6 (EXT-01/EXT-02) and must be surfaced by the extractor via [skippedParameterKinds]
 * rather than silently dropped, so an unsupported declaration is visible instead of quietly wrong.
 */
data class KFunctionDecl(
    val name: String,
    val returnType: KTypeRef,
    val typeParameters: List<KTypeParam> = emptyList(),
    val valueParameters: List<KValueParam> = emptyList(),
    val hasParameterClause: Boolean = true,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val skippedParameterKinds: List<String> = emptyList(),
) {
    init { require(name.isNotBlank()) { "KFunctionDecl needs a name" } }

    /** True when this declaration uses a Kotlin feature Phase 3 cannot represent faithfully. */
    val isOutOfScope: Boolean get() = skippedParameterKinds.isNotEmpty()
}

/** A property declaration — type only, no initialiser (Phase 7). */
data class KPropertyDecl(
    val name: String,
    val type: KTypeRef,
    val isMutable: Boolean = false,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
) {
    init { require(name.isNotBlank()) { "KPropertyDecl needs a name" } }
}

/**
 * A class, interface or object.
 *
 * [superClass] is Kotlin's single class parent, [superInterfaces] its interface parents. The extractor
 * partitions `IrClass.superTypes` by `IrType.isInterface()` rather than by position — 03-RESEARCH.md
 * Pitfall C: the IR list is flat with no guaranteed ordering.
 *
 * A companion object appears as a [nested] entry of its owner with `kind == OBJECT` and
 * [isCompanion] == true. There is no back-pointer: containment IS the companion relationship, matching
 * the measured TASTY layout (03-01 `<measured_facts>` Shape 5).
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
    val nested: List<KClassDecl> = emptyList(),
    val isCompanion: Boolean = false,
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
) {
    init {
        require(simpleName.isNotBlank()) { "KClassDecl needs a simple name" }
        require(kind != KDeclKind.INTERFACE || superClass == null) {
            "$simpleName is an interface but declares a super CLASS ${superClass?.dottedName}"
        }
        require(!isCompanion || kind == KDeclKind.OBJECT) {
            "$simpleName is marked companion but its kind is $kind"
        }
    }

    val fullName: String get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"

    /** The companion object declared inside this class, if any. */
    val companion: KClassDecl? get() = nested.firstOrNull { it.isCompanion }
}

/** Everything Kettle read out of one Kotlin source file. */
data class KFileDecl(
    val packageName: String,
    val fileName: String,
    val classes: List<KClassDecl> = emptyList(),
    val topLevelFunctions: List<KFunctionDecl> = emptyList(),
    val topLevelProperties: List<KPropertyDecl> = emptyList(),
) {
    init { require(fileName.isNotBlank()) { "KFileDecl needs a file name" } }

    /**
     * Base name of the Scala 3 `$package` module that will hold this file's top-level declarations.
     *
     * `Tops.kt` -> `Tops`, so the emitted module is `Tops$package` and the file is `Tops$package.tasty`.
     * Measured: Scala 3 materialises this module INTO TASTY — it is not a bytecode-only artefact
     * (03-01 `<measured_facts>` Shape 6, which refutes 03-RESEARCH.md Pattern 3).
     */
    val facadeBaseName: String
        get() = fileName.substringAfterLast('/').substringBeforeLast('.')
            .replaceFirstChar { it.uppercaseChar() }

    val hasTopLevelDeclarations: Boolean
        get() = topLevelFunctions.isNotEmpty() || topLevelProperties.isNotEmpty()
}

/** Everything Kettle read out of one Kotlin compilation module. */
data class KModule(val files: List<KFileDecl> = emptyList())
