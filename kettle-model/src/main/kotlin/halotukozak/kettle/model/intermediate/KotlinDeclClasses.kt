package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.replace
import halotukozak.kettle.util.replaceFirstChar
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.substringBeforeLast

/**
 * What a [KClassDecl] IS: exactly one of these four shapes, mirroring [KDeclKind]. A sealed type makes "a
 * flag valid only for some kind" a property of the type itself rather than a boolean cross-checked by
 * require() — the same idiom [halotukozak.kettle.model.scala3.Scala3ClassKind] already uses for
 * [halotukozak.kettle.model.scala3.Scala3ClassDef].
 */
public sealed interface KClassShape

/**
 * An ordinary Kotlin `class`. [isInner]/[isOuterGeneric]/[isValueClass] are all CLASS-only by Kotlin's own
 * language rules — an interface, object, or enum class can be none of these. [isSealed] recurs on
 * [KInterface] too (Kotlin seals both classes and interfaces), so it is not CLASS-exclusive the way the
 * other three flags here are, but it still cannot live on [KObject]/[KEnumClass].
 */
public data class KPlainClass(
    val isData: Boolean = false,
    /**
     * True for a Kotlin `inner class` — a nested class holding an implicit reference to an instance of its
     * outer class. Without this flag an `inner class` is indistinguishable from a static nested one, with
     * its outer receiver silently dropped by the extractor's `IrParameterKind.Regular` filter — a real,
     * silent wrong-arity `NoSuchMethodError` for any Scala consumer who constructed one.
     */
    val isInner: Boolean = false,
    /**
     * True when an [isInner] class's OUTER class declares its own type parameters, so the inner class
     * captures them. The mapper promotes the outer's type parameters onto the inner class for the
     * single-level case. An inner data class or an inner class in an object cannot occur in Kotlin source
     * (kotlinc rejects both); a hand-built declaration of either is refused with a located
     * [UnsupportedConstruct.INNER_CLASS] diagnostic. The flag is carried on the declaration because the extractor has no diagnostic channel —
     * the `UnsupportedFeature` registry is populated exclusively by `KotlinToScala3Mapper.refuse`.
     */
    val isOuterGeneric: Boolean = false,
    /** True for a Kotlin `@JvmInline value class` — see [KTypeRef.isValueClass]'s own KDoc for why a
     *  reference to one is refused. */
    val isValueClass: Boolean = false,
    val isSealed: Boolean = false,
    val sealedSubclasses: List<KSealedSubclass> = [],
    /** JVM internal names from the class file's `PermittedSubclasses` attribute (JEP 409, Java 17+). Empty
     *  when the attribute is absent (pre-17 bytecode) or on the IR path. */
    val permittedSubclasses: List<String> = [],
) : KClassShape {
    init {
        require(!isOuterGeneric || isInner) { "isOuterGeneric is marked but this is not an inner class" }
        require(sealedSubclasses.isEmpty() || isSealed) {
            "declares ${sealedSubclasses.size} sealed subclasses but is not sealed"
        }
        require(sealedSubclasses.map { it.type.dottedName }.toSet().size == sealedSubclasses.size) {
            "has duplicate sealed subclasses: ${sealedSubclasses.map { it.type.dottedName }}"
        }
        require(permittedSubclasses.isEmpty() || isSealed) { "carries PermittedSubclasses but is not sealed" }
    }
}

/** A Kotlin `interface`. [isSealed]/[sealedSubclasses]/[permittedSubclasses] recur here exactly as on
 *  [KPlainClass] — an interface can never be [KPlainClass.isData]/isInner/isOuterGeneric/isValueClass,
 *  which is why those stay CLASS-only above rather than living on [KClassDecl] itself. */
public data class KInterface(
    val isSealed: Boolean = false,
    val sealedSubclasses: List<KSealedSubclass> = [],
    val permittedSubclasses: List<String> = [],
) : KClassShape {
    init {
        require(sealedSubclasses.isEmpty() || isSealed) {
            "declares ${sealedSubclasses.size} sealed subclasses but is not sealed"
        }
        require(sealedSubclasses.map { it.type.dottedName }.toSet().size == sealedSubclasses.size) {
            "has duplicate sealed subclasses: ${sealedSubclasses.map { it.type.dottedName }}"
        }
        require(permittedSubclasses.isEmpty() || isSealed) { "carries PermittedSubclasses but is not sealed" }
    }
}

/** A Kotlin `object` or `companion object`. An object can never be sealed, inner, or a value class — only
 *  [isData] (a `data object`) and [isCompanion] apply. */
public data class KObject(val isCompanion: Boolean = false, val isData: Boolean = false) : KClassShape

/** A Kotlin `enum class`. [entries] mirrors [halotukozak.kettle.model.scala3.Scala3CaseClass.caseAccessors]'s
 *  "payload only this variant carries" shape. */
public data class KEnumClass(val entries: List<KEnumEntry> = []) : KClassShape

/**
 * A class, interface, object or enum class.
 *
 * [superClass] is Kotlin's single class parent, [superInterfaces] its interface parents. The extractor
 * partitions `IrClass.superTypes` by `IrType.isInterface()` rather than by position — the IR list is flat
 * with no guaranteed ordering.
 *
 * A companion object appears as a [nested] entry of its owner with `kind == OBJECT` and
 * [isCompanion] == true. There is no back-pointer: containment IS the companion relationship, matching
 * Scala 3's own TASTY layout.
 */
public data class KClassDecl(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val shape: KClassShape,
    val typeParameters: List<KTypeParam> = [],
    val superClass: KTypeRef? = null,
    val superInterfaces: List<KTypeRef> = [],
    val functions: List<KFunctionDecl> = [],
    val properties: List<KPropertyDecl> = [],
    val primaryConstructorParams: List<KValueParam> = [],
    val nested: List<KClassDecl> = [],
    val isAbstract: Boolean = false,
    val visibility: KVisibility = KVisibility.PUBLIC,
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /**
     * The primary constructor's Kotlin-level visibility. Feeds a value class's construction-refuse
     * boundary: its real compiled `box-impl` allocator stays JVM-public regardless of this visibility, so
     * only this field lets Kettle itself refuse constructing a non-public one.
     */
    val primaryConstructorVisibility: KVisibility = KVisibility.PUBLIC,
    /** False for a class whose constructors are all secondary, so no zero-argument creator can stand for it. */
    val hasPrimaryConstructor: Boolean = true,
    /** This class's SECONDARY constructors — see [KSecondaryConstructor]'s own KDoc for why this exists
     *  purely for diagnosis. */
    val secondaryConstructors: List<KSecondaryConstructor> = [],
) {
    init {
        require(shape !is KInterface || superClass == null) {
            "$simpleName is an interface but declares a super CLASS ${superClass?.dottedName}"
        }
        // kind == OBJECT is the narrowest relaxation letting a zero-ctor-param `data object` through --
        // an empty-ctor `data class`, a `data interface`, and a `data enum class` still throw (DataObjectRequireTest).
        require(!isData || primaryConstructorParams.isNotEmpty() || shape is KObject) {
            "$simpleName is a data class but has no primary-constructor parameters; Kotlin requires a data " +
                "class primary constructor to have at least one parameter"
        }
        require(primaryConstructorParams.map { it.name }.toSet().size == primaryConstructorParams.size) {
            "$simpleName has duplicate primary-constructor parameter names"
        }
    }

    val kind: KDeclKind
        get() = when (shape) {
            is KPlainClass -> KDeclKind.CLASS
            is KInterface -> KDeclKind.INTERFACE
            is KObject -> KDeclKind.OBJECT
            is KEnumClass -> KDeclKind.ENUM_CLASS
        }

    val isData: Boolean
        get() = when (val s = shape) {
            is KPlainClass -> s.isData
            is KObject -> s.isData
            else -> false
        }

    /** True for a Kotlin `@JvmInline value class` — see [KTypeRef.isValueClass]'s own KDoc for why a
     *  reference to one is refused. */
    val isValueClass: Boolean get() = (shape as? KPlainClass)?.isValueClass ?: false
    val isInner: Boolean get() = (shape as? KPlainClass)?.isInner ?: false
    val isOuterGeneric: Boolean get() = (shape as? KPlainClass)?.isOuterGeneric ?: false
    val isCompanion: Boolean get() = (shape as? KObject)?.isCompanion ?: false

    val isSealed: Boolean
        get() = when (val s = shape) {
            is KPlainClass -> s.isSealed
            is KInterface -> s.isSealed
            else -> false
        }
    val sealedSubclasses: List<KSealedSubclass>
        get() = when (val s = shape) {
            is KPlainClass -> s.sealedSubclasses
            is KInterface -> s.sealedSubclasses
            else -> []
        }

    /** JVM internal names from the class file's `PermittedSubclasses` attribute (JEP 409, Java 17+). Empty
     *  when the attribute is absent (pre-17 bytecode) or on the IR path. */
    val permittedSubclasses: List<String>
        get() = when (val s = shape) {
            is KPlainClass -> s.permittedSubclasses
            is KInterface -> s.permittedSubclasses
            else -> []
        }
    val enumEntries: List<KEnumEntry> get() = (shape as? KEnumClass)?.entries.orEmpty()

    val fullName: NonEmptyString get() = packageName dot simpleName

    /** The companion object declared inside this class, if any. */
    val companion: KClassDecl? get() = nested.firstOrNull { it.isCompanion }
}

/**
 * One top-level Kotlin `typealias`. This declaration is the ONLY place an alias survives: Fir2Ir expands
 * every USE site, so downstream type mapping never sees an alias reference.
 *
 * [typeParameterNames] is non-empty only for a GENERIC alias (`typealias N<T> = ...`), which is
 * deliberately not supported — a Scala 3 generic alias needs a type lambda (`LAMBDAtpt`) that Kettle does
 * not yet emit. It is carried here rather than filtered out in the extractor because the extractor has no
 * diagnostic channel: only `KotlinToScala3Mapper` can refuse it with a located, categorized
 * `UnsupportedFeature`.
 */
public data class KTypeAliasDecl(
    val name: NonEmptyString,
    val target: KTypeRef,
    val typeParameterNames: List<String> = [],
    val location: KSourceLocation = KSourceLocation.UNKNOWN,
    /** True when [target] expands to a Java/metadataless platform class -- the jar-locality precondition
     * for preserving this alias's name at its own use sites (see [KTypeAbbreviation]). */
    val expandsToPlatformClass: Boolean = false,
)

/**
 * What one extracted Kotlin property contributes to the model: an ordinary property is a [KPropertyDecl]; an
 * extension property is the accessor [KFunctionDecl]s it lowers to. Both lists are empty when the property
 * was skipped.
 */
public data class PropertyExtraction(val properties: List<KPropertyDecl> = [], val functions: List<KFunctionDecl> = [])

/** Everything Kettle read out of one Kotlin source file. */
public data class KFileDecl(
    val packageName: NonEmptyString?,
    val fileName: NonEmptyString,
    val classes: List<KClassDecl> = [],
    val topLevelFunctions: List<KFunctionDecl> = [],
    val topLevelProperties: List<KPropertyDecl> = [],
    /**
     * The JVM internal name of the class kotlinc really emits for this file's top-level declarations, e.g.
     * `arrow/core/EitherKt`. Read from Kotlin's own frontend rather than derived from the file name,
     * because `@file:JvmName` and `@file:JvmMultifileClass` both change it. `null` when the file declares
     * no top-level functions or properties.
     */
    val jvmFacadeInternalName: JvmInternalName? = null,
    /** Public top-level `typealias` declarations. */
    val topLevelTypeAliases: List<KTypeAliasDecl> = [],
) {
    /**
     * Base name of the Scala 3 `$package` module that will hold this file's top-level declarations.
     *
     * `Tops.kt` -> `Tops`, so the emitted module is `Tops$package` and the file is `Tops$package.tasty`.
     * Scala 3 materialises this module into TASTY — it is not a bytecode-only artefact.
     *
     * Remaining dots and hyphens become underscores, matching kotlinc's own facade class name
     * (`X.common.kt` -> `X_commonKt`, `gen-consumer-tags.kt` -> `Gen_consumer_tagsKt`). Neither character is
     * legal in a Scala identifier: a hyphen left here is name-mangled to `$minus` in TASTY while the backing
     * class is written under the literal name, so the compiled caller links against a class that does not
     * exist.
     */
    val facadeBaseName: NonEmptyString by lazy {
        fileName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('.', '_')
            .replace('-', '_')
            .replaceFirstChar { it.uppercaseChar() }
    }

    val hasTopLevelDeclarations: Boolean
        get() = topLevelFunctions.isNotEmpty() || topLevelProperties.isNotEmpty() || topLevelTypeAliases.isNotEmpty()
}

/** Everything Kettle read out of one Kotlin compilation module. */
public data class KModule(val files: List<KFileDecl> = [])
