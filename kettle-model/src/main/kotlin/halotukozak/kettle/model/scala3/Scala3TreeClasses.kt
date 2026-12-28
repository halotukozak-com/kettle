package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.plus

public sealed interface Scala3AnnotationArgument

/** A member term of another declaration, e.g. an enum case `val` in the enum's companion.
 *  Pickles as `TERMREF <name> -> THIS -> TYPEREF <owner>$`. */
public data class TermOwnerArg(val owner: Scala3TypeRef, val name: NonEmptyString) : Scala3AnnotationArgument

/** A TOP-LEVEL term, e.g. a Kotlin `object` sealed subtype.
 *  Pickles as `TERMREF <name> -> TERMREFpkg <package>`. */
public data class TermPackageArg(val packageName: NonEmptyString?, val name: NonEmptyString) : Scala3AnnotationArgument

/** A TYPE child, e.g. a case-class sealed subtype.
 *  Pickles as the ordinary `TYPEREF <simple> -> TERMREFpkg <package>` pair. */
public data class TypeArg(val type: Scala3TypeRef) : Scala3AnnotationArgument

/**
 * An annotation on a declaration. Kettle emits exactly one: `@scala.annotation.internal.Child` on an
 * enum or sealed root, one per child, whose single [argument] identifies that child (`null` for a bare
 * annotation with no argument at all). [type] defaults to [Scala3TypeRef.CHILD_ANNOTATION] since every
 * current call site constructs that one kind -- kept as a real parameter, not hardcoded, in case a
 * second annotation kind is ever needed.
 */
public data class Scala3Annotation(
    val type: Scala3TypeRef = Scala3TypeRef.CHILD_ANNOTATION,
    val argument: Scala3AnnotationArgument? = null,
)

/**
 * What a [Scala3ClassDef] IS: exactly one of these shapes. A sealed type makes "exactly one of
 * these" a property of the type itself rather than four separately-settable boolean flags
 * (`isTrait`/`isCase`/`isEnum`/`isValueClass`) cross-checked by require() -- the same idiom
 * [Scala3DefDefSynthesis] already uses for [Scala3DefDef].
 */
public sealed interface Scala3ClassKind

/** A trait -- [Scala3ClassDef.classParent] is always null for this kind; see its own init. */
public object Scala3Trait : Scala3ClassKind

/** An ordinary (non-case, non-enum, non-value-class) class. */
public object Scala3PlainClass : Scala3ClassKind

/**
 * A case class. [caseAccessors] mirror [Scala3ClassDef.ctorParams] one-to-one by name and order --
 * [Scala3ClassDef]'s own init still checks that match, since [Scala3ClassDef.ctorParams] lives outside
 * this variant.
 */
public class Scala3CaseClass(public val caseAccessors: List<Scala3ValDef>) : Scala3ClassKind

/** An enum root. */
public object Scala3EnumRoot : Scala3ClassKind

/**
 * The class of a Kotlin `object`, described as kotlinc compiled it. Its one instance is the
 * [Scala3ValRole.OBJECT_INSTANCE] value of the same name in the enclosing scope, so Scala never holds a second one;
 * declarations nested in the object live in a [Scala3ObjectDef.isNamespace] module next to it.
 */
public object Scala3KotlinObject : Scala3ClassKind

/**
 * The class of a Kotlin `companion object`, nested in the namespace module of its owner. Its one instance is the
 * owner's static `Companion` field, and the [Scala3ValRole.OBJECT_INSTANCE] value named after the owner stands for
 * it, so a bare owner name is Kotlin's own companion instance.
 */
public object Scala3KotlinCompanion : Scala3ClassKind

/**
 * A derived `@JvmInline value class` root -- forced [Scala3ClassDef.isAbstract], real `<init>`
 * JVM-private, constructed (if at all) only through a companion `apply` forwarding to the real
 * `box-impl` static factory. `RuntimeBackingSpec.allFor` reads [Scala3ClassDef.isValueClass] to know a
 * companion `apply` member marked [Scala3DefDef.synthesis] of type [Scala3ValueClassConstructor] needs
 * its bytecode body patched to `box-impl`, not treated as an ordinary forwarder.
 *
 * Carries no data of its own: unlike [Scala3ClassDef.valueClassErasedCtor] (a property of a DIFFERENT,
 * non-value class whose own ctor param happens to be value-class-typed -- see that field's own KDoc),
 * a value class's own ctor param is always unerased, so this variant has nothing extra to say.
 */
public object Scala3ValueClassRoot : Scala3ClassKind

/**
 * A derived `@JvmInline value class` as a Scala `AnyVal` class: `class X private (val v: Int) extends AnyVal`. Scala
 * boxes it with `new X(v)` and unboxes it through the accessor of its one constructor parameter, so the runtime
 * backing widens kotlinc's private constructor and adds that accessor. [underlyingIsPrivate] is true when the
 * Kotlin property is not public; scalac then reads it through an expanded accessor name.
 */
public class Scala3AnyValClass(public val underlyingIsPrivate: Boolean) : Scala3ClassKind

/**
 * A class or trait: `TYPEDEF <name> TEMPLATE(<typeParams>, <parents>, <members>) [TRAIT]`.
 *
 * Parent encoding:
 *  - a class writes [classParent] as an `APPLY` constructor call, then each [traitParents] entry as an
 *    `IDENTtpt`
 *  - a trait writes its single parent as a BARE type and has no [classParent] at all
 */
public data class Scala3ClassDef(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val kind: Scala3ClassKind = Scala3PlainClass,
    val typeParams: List<Scala3TypeParam> = [],
    val classParent: Scala3TypeRef? = null,
    val traitParents: List<Scala3TypeRef> = [],
    val methods: List<Scala3DefDef> = [],
    val values: List<Scala3ValDef> = [],
    val isSealed: Boolean = false,
    val isAbstract: Boolean = false,
    val ctorParams: List<Scala3Param> = [],
    /**
     * True when a primary-constructor parameter erased through a value class; kotlinc makes that
     * constructor private, pairing it with a public synthetic `DefaultConstructorMarker` twin only
     * Kotlin callers use. A property of THIS (non-value-class) class, never of [kind]'s own
     * [Scala3ValueClassRoot] shape -- a value class's own ctor param is always unerased -- nor of an
     * enum (never set).
     */
    val valueClassErasedCtor: Boolean = false,
    /**
     * Primary-constructor parameter index to the type the real constructor takes there, for each non-null generic
     * value class parameter. [ctorParams] keeps the boxed class at those positions, and the runtime backing adds a
     * constructor of that shape which unboxes each such argument into kotlinc's private erased constructor.
     */
    val genericValueClassCtorParams: Map<Int, Scala3TypeRef> = emptyMap(),
    /**
     * The parameter lists of the public secondary constructors that take an erased value-class parameter. kotlinc
     * compiles each such constructor private, pairing it with a public `DefaultConstructorMarker` twin, so the
     * runtime backing widens it to public like the primary one.
     */
    val erasedSecondaryCtors: List<List<Scala3Param>> = [],
    val annotations: List<Scala3Annotation> = [],
    /**
     * The COMPANION OBJECT this class is a member of, as an owner-qualified reference target, or null for
     * a top-level class. Pickled as the `THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` qualifier — the same
     * chain [Scala3TypeRef.owner] uses — so this class's own type parameters resolve against
     * `Either.Left`, not against a non-existent top-level `arrow.core.Left`.
     *
     * Deliberate asymmetry with [Scala3TypeRef.owner]: THIS field does NOT blank [packageName] when set,
     * because a nested class still needs its own package for JVM naming (`arrow/core/Either$Left`) even
     * though its TASTY reference form never mentions a package directly. Do not "fix" this to match
     * `Scala3TypeRef`'s invariant — the two types encode different things (a declaration vs. a reference).
     */
    val owner: Scala3TypeRef? = null,
    /**
     * True for a class declared `private` in its owner's companion: a hidden implementor of a sealed type,
     * known to the compiler (so exhaustivity checking counts it) but unnameable by clients. Only a nested
     * class can be private; a top-level one has no JVM-level private form to pickle.
     */
    val isPrivate: Boolean = false,
    /** Type members of the class: the names of the declarations nested in a Kotlin `object`. */
    val typeAliases: List<Scala3TypeAlias> = [],
    /**
     * True for a plain class whose Kotlin primary constructor is `private`, so Scala code can neither `new` it nor
     * extend the class through it. The constructor of a Kotlin object's class is always private, with no flag.
     */
    val hasPrivateConstructor: Boolean = false,
    /**
     * Twins of the [methods] with [Scala3DefDef.hasRepeatedTwin], each taking the trailing `vararg` as a repeated
     * parameter. The runtime backing adds a method of that shape next to the array one it calls.
     */
    val repeatedOverloads: List<Scala3DefDef> = [],
) {
    init {
        require(!hasPrivateConstructor || kind is Scala3PlainClass) {
            "$simpleName: only a plain class carries a private constructor flag; kind=$kind"
        }
        require(!isPrivate || owner != null) { "$simpleName is private but has no owning companion" }
        require(owner == null || packageName != null || owner.isRootedInEmptyPackage) {
            "$simpleName is owner-qualified but has a blank packageName; a nested class still needs its " +
                "own package for JVM naming unless its owner chain starts in the empty package"
        }
        require((kind is Scala3Trait) == (classParent == null)) {
            "$simpleName: a class needs exactly one classParent and a trait must have none; " +
                "kind=$kind, classParent=${classParent?.dottedName}"
        }
        val caseKind = kind as? Scala3CaseClass
        require(caseKind == null || caseKind.caseAccessors.map { it.name } == ctorParams.map { it.name }) {
            "$simpleName: case accessors must match constructor parameters one-to-one by name and order; " +
                "accessors=${caseKind?.caseAccessors?.map { it.name }}, params=${ctorParams.map { it.name }}"
        }
        val isInstanceClass = kind is Scala3KotlinObject || kind is Scala3KotlinCompanion
        require(!isInstanceClass || (isAbstract && ctorParams.isEmpty())) {
            "$simpleName is a Kotlin object, which Scala must not be able to construct"
        }
        require(caseKind == null || ctorParams.isNotEmpty()) {
            "$simpleName is a case class with no constructor parameters; Kettle never emits the arity-0 shape " +
                "because Kotlin data classes cannot have zero fields"
        }
        require(annotations.isEmpty() || kind is Scala3EnumRoot || isSealed) {
            "$simpleName carries annotations but is neither an enum root nor sealed; Kettle only emits @Child, " +
                "on an enum root or a sealed root"
        }
    }

    /** True for a Scala 3 trait -- see [Scala3ClassKind]'s own KDoc. */
    val isTrait: Boolean get() = kind is Scala3Trait

    /** True for a case class. */
    val isCase: Boolean get() = kind is Scala3CaseClass

    /** True for an enum root. */
    val isEnum: Boolean get() = kind is Scala3EnumRoot

    /** True for a derived `@JvmInline value class` root. */
    val isValueClass: Boolean get() = kind is Scala3ValueClassRoot || kind is Scala3AnyValClass

    /** True for a derived `@JvmInline value class` that is a Scala `AnyVal` class. */
    val isAnyValClass: Boolean get() = kind is Scala3AnyValClass

    /** True for the class of a Kotlin `object`. */
    val isKotlinObject: Boolean get() = kind is Scala3KotlinObject

    /** True for the class of a Kotlin `companion object` that has its own instance value. */
    val isKotlinCompanion: Boolean get() = kind is Scala3KotlinCompanion

    /** Whether the pickled primary constructor is `private`. */
    val constructorIsPrivate: Boolean get() = hasPrivateConstructor || isKotlinObject || isKotlinCompanion ||
        isAnyValClass

    /** This case class's accessors, matching [ctorParams] one-to-one; empty when [kind] is not [Scala3CaseClass]. */
    val caseAccessors: List<Scala3ValDef> get() = (kind as? Scala3CaseClass)?.caseAccessors.orEmpty()

    val fullName: NonEmptyString get() = packageName dot simpleName

    /** Number of constructor parameters / case accessors — Scala's `ProductN` arity. */
    val arity: Int get() = ctorParams.size
}

/**
 * One type alias in an enum's companion, e.g. `type Value = Color` — needed so enum-case `val`s can be
 * typed against the enum root without repeating its full applied form.
 */
public data class Scala3TypeAlias(
    val name: NonEmptyString,
    val target: Scala3TypeRef,
    /** The alias's own type-parameter names, e.g. `["T"]` for `type AtomicRef[T] = AtomicReference[T]`.
     *  Empty for a monomorphic alias (`type Lock = ReentrantLock`), pickled as a plain `TYPEDEF` with
     *  no `LAMBDAtpt`. */
    val typeParams: List<String> = [],
) {
    init {
        require(typeParams.toSet().size == typeParams.size) {
            "$name has duplicate type parameter names: $typeParams"
        }
    }
}

/**
 * An object / module: the `VALDEF <name> ... OBJECT` + `TYPEDEF <name>$ TEMPLATE(...) OBJECT` pair.
 *
 * [isSynthetic] is true for the `<File>$package` facade that holds a Kotlin file's top-level declarations;
 * scalac flags that module `SYNTHETIC` and resolves its members as package members.
 */
public data class Scala3ObjectDef(
    val packageName: NonEmptyString?,
    val simpleName: NonEmptyString,
    val classParent: Scala3TypeRef = Scala3TypeRef.OBJECT,
    val traitParents: List<Scala3TypeRef> = [],
    val methods: List<Scala3DefDef> = [],
    val values: List<Scala3ValDef> = [],
    val isSynthetic: Boolean = false,
    val enumCases: List<Scala3EnumCase> = [],
    val typeAliases: List<Scala3TypeAlias> = [],
    /**
     * JVM internal name of the real host class this object's own members are declared on — the file
     * facade for a `$package` object, or `<pkg>/<simpleName>` for a plain Kotlin `object`. Used as the
     * default forwarding host by `ModuleFacadeRuntimeBacking` when a member's own
     * [Scala3DefDef.jvmOwnerInternalName] is `null`. `null` when unknown (e.g. a companion's real JVM
     * host, an unmeasured shape).
     */
    val jvmFacadeInternalName: JvmInternalName? = null,
    /**
     * Classes declared inside the Kotlin OUTER class's body (`Either.Left`, `Ior.Both`), emitted as TYPEDEF
     * members of THIS object's module-class TEMPLATE rather than nested in a class body, so a reference
     * reuses the `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg` owner chain (see
     * `Scala3TreePickler.ownerModuleTypeRef`) instead of a `SELECTtpt` projection Kettle does not implement.
     *
     * A nested class's own `packageName` is its ENCLOSING PACKAGE and its `simpleName` is the bare inner
     * name (`Left`, never `Either.Left`); its [Scala3ClassDef.owner] names this object.
     */
    val nestedClasses: List<Scala3ClassDef> = [],
    /**
     * Each [nestedClasses] entry's OWN companion: `apply`/`unapply`/`copy`, plus `Mirror.Product` only when
     * the class has zero type params. Pickled as the `VALDEF <Inner>` + `TYPEDEF <Inner>$` half of each nested
     * class's triple (see `Scala3TreePickler.nestedObjectMembers`).
     *
     * An entry may ALSO be a standalone nested SINGLETON with no `nestedClasses` sibling — a Kotlin
     * `object`/`data object` sealed-hierarchy child declared in its parent's class body (http4k's `sealed
     * class BodyMode { data object Memory }`), emitted as a plain `object`, never `case object`. The two are
     * told apart by [methods]: a nested class's companion always carries a synthesized `apply`
     * ([Scala3DefDef.synthesis] `null`), while a standalone singleton's only possible `apply` is an
     * operator-alias forwarder ([Scala3OperatorAlias]). See the `init` block below for the exact check.
     */
    val nestedObjects: List<Scala3ObjectDef> = [],
    /**
     * True for an object declared `private` in its owner's companion: a hidden implementor of a sealed type
     * (or the companion of a hidden enum or sealed node), known to the compiler but unnameable by clients.
     * Only a member of another object's [nestedObjects] can be private; the pickler rejects a top-level one.
     */
    val isPrivate: Boolean = false,
    /**
     * True for a module class with no module value: it only owns the declarations nested in a Kotlin `object`,
     * whose name in term position is the object's instance value instead.
     */
    val isNamespace: Boolean = false,
) {
    init {
        require(!isPrivate || !isSynthetic) { "$simpleName is private but is the synthetic file facade" }
        require(enumCases.map { it.name }.toSet().size == enumCases.size) {
            "$simpleName has duplicate enum case names: ${enumCases.map { it.name }}"
        }
        require(enumCases.map { it.ordinal } == enumCases.indices.toList()) {
            "$simpleName's enum case ordinals must be 0..n-1 in order; got ${enumCases.map { it.ordinal }}"
        }
        require(nestedClasses.none { '.' in it.simpleName }) {
            "$simpleName's nestedClasses must carry bare inner names, never a dotted 'Outer.Inner' name: " +
                "${nestedClasses.map { it.simpleName }}"
        }
        require(nestedClasses.map { it.simpleName }.toSet().size == nestedClasses.size) {
            "$simpleName has duplicate nestedClasses names: ${nestedClasses.map { it.simpleName }}"
        }
        require(nestedObjects.none { '.' in it.simpleName }) {
            "$simpleName's nestedObjects must carry bare inner names, never a dotted 'Outer.Inner' name: " +
                "${nestedObjects.map { it.simpleName }}"
        }
        require(nestedObjects.map { it.simpleName }.toSet().size == nestedObjects.size) {
            "$simpleName has duplicate nestedObjects names: ${nestedObjects.map { it.simpleName }}"
        }
        // Every nestedObjects entry is EITHER (a) a nested class's own companion (paired with a same-named
        // nestedClasses entry, ALWAYS carrying a synthesised `apply`) OR (b) a standalone nested singleton
        // (NEVER carrying a GENUINE `apply` — see [nestedObjects]'s own KDoc above for why
        // "no synthesis marker" rather than mere method-name is the safe discriminator: an operator alias or a
        // default-omitting overload of an `invoke` is also named `apply` but carries a marker).
        val nestedClassNames = nestedClasses.map { it.simpleName }.toSet()
        val unpaired = nestedObjects.filterNot { it.simpleName in nestedClassNames }
        val unpairedLooksLikeOrphanedCompanion = unpaired.filter {
            it.methods.any { m -> m.name == NES("apply") && m.synthesis == null }
        }
        require(unpairedLooksLikeOrphanedCompanion.isEmpty()) {
            "$simpleName has a nestedObjects entry with no matching nestedClasses entry, but it carries a " +
                "GENUINE (non-operator-alias) synthesised 'apply' -- it looks like an orphaned case-class " +
                "companion, not a standalone nested singleton (a real standalone singleton never carries a " +
                "genuine apply/unapply): ${unpairedLooksLikeOrphanedCompanion.map { it.simpleName }}"
        }
        require(nestedClasses.all { it.owner != null }) {
            "$simpleName's nestedClasses must each carry a non-null owner so the pickler can qualify their " +
                "own type parameters: ${nestedClasses.filter { it.owner == null }.map { it.simpleName }}"
        }
    }

    /** The module class name, e.g. `Solo$` — an OBJECTCLASS name-table entry over [simpleName]. */
    val moduleClassName: NonEmptyString get() = NES("$simpleName$")

    /** The value declared next to a [isNamespace] module's object, through which scalac reaches the module class. */
    val namespaceHandleName: NonEmptyString get() = namespaceHandleName(simpleName)

    val fullName: NonEmptyString get() = packageName dot simpleName
}

/** See [Scala3ObjectDef.namespaceHandleName]. */
public fun namespaceHandleName(objectName: NonEmptyString): NonEmptyString = NES("$objectName\$ns")

/**
 * Exactly one emitted `.tasty` file and the class files that must sit beside it.
 *
 * A class and its companion object share ONE `.tasty`, so a source unit owns a class, an object or both
 * under a shared [rootName]: [Scala3ClassUnit], [Scala3ObjectUnit] or [Scala3ClassAndObjectUnit].
 * Companionship in TASTY is same-package + same-name + same file; there is no link node.
 *
 * For a Kotlin file's top-level declarations, [rootName] is `<FileBase>$package` and the unit is a
 * [Scala3ObjectUnit] holding the synthetic facade module.
 */
public sealed interface Scala3SourceUnit {
    public val packageName: NonEmptyString?
    public val rootName: NonEmptyString
    public val classDef: Scala3ClassDef?
    public val objectDef: Scala3ObjectDef?

    private val dir: String
        get() = if (packageName == null) "" else packageName.toString().replace('.', '/') + "/"

    /** e.g. `kettle/emitted/Pair.tasty`. */
    public val tastyPath: String get() = "$dir$rootName.tasty"

    /** The class file that must carry the TASTY + Scala attributes, e.g. `kettle/emitted/Pair.class`. */
    public val classPath: String get() = "$dir$rootName.class"

    /** The module class file, e.g. `kettle/emitted/Pair$.class`. Null when there is no object. */
    public val moduleClassPath: String? get() = objectDef?.let { "$dir${it.moduleClassName}.class" }

    public val fullName: NonEmptyString get() = packageName dot rootName
}

private fun Scala3SourceUnit.requirePartsMatchRoot() {
    classDef?.let {
        require(it.simpleName == rootName && it.packageName == packageName) {
            "classDef ${it.fullName} does not match source unit $packageName.$rootName"
        }
    }
    objectDef?.let {
        require(it.simpleName == rootName && it.packageName == packageName) {
            "objectDef ${it.fullName} does not match source unit $packageName.$rootName"
        }
    }
}

public data class Scala3ClassUnit(
    override val packageName: NonEmptyString?,
    override val rootName: NonEmptyString,
    override val classDef: Scala3ClassDef,
) : Scala3SourceUnit {
    override val objectDef: Nothing? get() = null

    init {
        requirePartsMatchRoot()
    }
}

public data class Scala3ObjectUnit(
    override val packageName: NonEmptyString?,
    override val rootName: NonEmptyString,
    override val objectDef: Scala3ObjectDef,
) : Scala3SourceUnit {
    override val classDef: Nothing? get() = null

    init {
        requirePartsMatchRoot()
    }
}

public data class Scala3ClassAndObjectUnit(
    override val packageName: NonEmptyString?,
    override val rootName: NonEmptyString,
    override val classDef: Scala3ClassDef,
    override val objectDef: Scala3ObjectDef,
) : Scala3SourceUnit {
    init {
        requirePartsMatchRoot()
    }
}
