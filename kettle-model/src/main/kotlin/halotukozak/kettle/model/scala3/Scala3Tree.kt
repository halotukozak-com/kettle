package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyList
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.plus

/**
 * The Scala 3 shape Kettle intends to emit, in target terms rather than Kotlin terms.
 *
 * `kettle-mapper` produces this from `halotukozak.kettle.model.intermediate`; `kettle-tasty-emitter` pickles it.
 * Like its sibling, this file has zero compiler/Scala dependencies — it knows the SHAPE of Scala 3
 * declarations, never the TASTY tag numbers that encode them.
 *
 * A Kotlin class nested inside another class's body (Arrow's `Either.Left`, `Ior.Both`) is not nested
 * inside another `Scala3ClassDef`'s own members — a cross-file reference to a class-body-nested type would
 * need a `SELECTtpt` type-projection shape Kettle does not implement. Instead a nested (non-`inner`) Kotlin
 * class is modelled as a member of the outer class's COMPANION OBJECT ([Scala3ObjectDef.nestedClasses]), the
 * semantically correct translation of a Kotlin static nested class, letting every reference to it reuse the
 * already-proven `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` chain ([Scala3TypeRef.owner],
 * `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef`) instead of that unsupported type projection.
 */

private val dottedNameFunction: DeepRecursiveFunction<Scala3TypeRef, NonEmptyString> = DeepRecursiveFunction { ref ->
    when (ref) {
        is Scala3TypeRef.Nested -> {
            val simpleNames = mutableListOf<NonEmptyString>()
            var base: Scala3TypeRef = ref
            while (base is Scala3TypeRef.Nested) {
                simpleNames += base.simpleName
                base = base.owner
            }
            val prefix = callRecursive(base).toString() + "."
            NES(simpleNames.asReversed().joinToString(".", prefix))
        }
        is Scala3TypeRef.TopLevel -> ref.packageName dot ref.simpleName
        is Scala3TypeRef.Alias -> ref.packageName dot ref.simpleName
        is Scala3TypeRef.EmptyPackageTopLevel -> ref.simpleName
        is Scala3TypeRef.EmptyPackageAlias -> ref.simpleName
        is Scala3TypeRef.TypeParam -> ref.simpleName
        is Scala3TypeRef.UpperBoundedWildcard -> NES("? <: ") + callRecursive(ref.upperBound)
    }
}

private val toStringFunction: DeepRecursiveFunction<Scala3TypeRef, String> = DeepRecursiveFunction { ref ->
    ref.dottedName.toString() +
        if (ref.typeArguments.isEmpty()) "" else ref.typeArguments.map { callRecursive(it) }.joinToString(", ", "[", "]")
}

/** Scala 3 declaration-site variance. Encoded as a COVARIANT/CONTRAVARIANT flag, or no flag at all. */
enum class Scala3Variance { INVARIANT, COVARIANT, CONTRAVARIANT }

/**
 * A reference to a type by name — the `TYPEREF <simple> -> TERMREFpkg <package>` pair, modeled as one of
 * seven variants, each carrying only the fields its own shape needs.
 *
 * - [TopLevel] is a package-rooted reference to an ordinary type.
 * - [EmptyPackageTopLevel] and [EmptyPackageAlias] are the [TopLevel] and [Alias] of a class declared in the
 *   empty (default) package, which has no package name to carry.
 * - [TypeParam] marks a reference to an enclosing declaration's type parameter, which pickles as an
 *   `IDENTtpt` naming the parameter rather than a package-rooted `TYPEREF`.
 * - [Nested] marks an owner-qualified nested reference such as `scala.deriving.Mirror.Product` — a member
 *   type of another type rather than a top-level, package-rooted type.
 * - [Alias] marks a use-site reference to a top-level type alias; see its own KDoc.
 * - [UpperBoundedWildcard] is a wildcard type argument (`? <: AnyRef`), only valid as a type argument.
 *
 * The companion's `operator fun invoke` is a validating factory over the old flat shape: most call sites
 * across the codebase still construct through it rather than naming a variant directly.
 */
sealed class Scala3TypeRef {
    abstract val simpleName: NonEmptyString
    abstract val typeArguments: List<Scala3TypeRef>
    abstract val packageName: NonEmptyString?
    abstract val isTypeParamRef: Boolean
    abstract val owner: Scala3TypeRef?
    abstract val aliasExpansion: Scala3TypeRef?
    abstract val aliasModule: String?

    /** A ref qualified by a package: [TopLevel] or [Alias]. */
    sealed interface PackageRooted {
        val packageName: NonEmptyString
    }

    data class TopLevel(
        override val packageName: NonEmptyString,
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef(), PackageRooted {
        override val isTypeParamRef: Boolean get() = false
        override val owner: Scala3TypeRef? get() = null
        override val aliasExpansion: Scala3TypeRef? get() = null
        override val aliasModule: String? get() = null
    }

    data class TypeParam(
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val packageName: NonEmptyString? get() = null
        override val isTypeParamRef: Boolean get() = true
        override val owner: Scala3TypeRef? get() = null
        override val aliasExpansion: Scala3TypeRef? get() = null
        override val aliasModule: String? get() = null
    }

    data class Nested(
        override val owner: Scala3TypeRef,
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val packageName: NonEmptyString? get() = null
        override val isTypeParamRef: Boolean get() = false
        override val aliasExpansion: Scala3TypeRef? get() = null
        override val aliasModule: String? get() = null
    }

    /** A use-site reference to a top-level type alias named `packageName.simpleName` (with the alias's
     *  own [typeArguments]) rather than an ordinary type — its JVM erasure is [aliasExpansion]'s, never a
     *  descriptor built from this ref's own name. [aliasModule] is the `<Base>$package` module
     *  [aliasExpansion] resolves through for a SAME-package alias reference; `null` for a cross-package
     *  reference (resolved package-rooted, with no module mention). */
    data class Alias(
        override val packageName: NonEmptyString,
        override val simpleName: NonEmptyString,
        override val aliasExpansion: Scala3TypeRef,
        override val aliasModule: String? = null,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef(), PackageRooted {
        override val isTypeParamRef: Boolean get() = false
        override val owner: Scala3TypeRef? get() = null
    }

    /** A reference to an ordinary type declared in the empty (default) package. */
    data class EmptyPackageTopLevel(
        override val simpleName: NonEmptyString,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val packageName: NonEmptyString? get() = null
        override val isTypeParamRef: Boolean get() = false
        override val owner: Scala3TypeRef? get() = null
        override val aliasExpansion: Scala3TypeRef? get() = null
        override val aliasModule: String? get() = null
    }

    /** The [Alias] of a top-level type alias declared in the empty (default) package. */
    data class EmptyPackageAlias(
        override val simpleName: NonEmptyString,
        override val aliasExpansion: Scala3TypeRef,
        override val aliasModule: String? = null,
        override val typeArguments: List<Scala3TypeRef> = [],
    ) : Scala3TypeRef() {
        override val packageName: NonEmptyString? get() = null
        override val isTypeParamRef: Boolean get() = false
        override val owner: Scala3TypeRef? get() = null
    }

    /** A wildcard type argument `? <: upperBound`. It pickles as a `TYPEBOUNDStpt` in argument position, and erases
     *  to its upper bound. */
    data class UpperBoundedWildcard(val upperBound: Scala3TypeRef) : Scala3TypeRef() {
        override val simpleName: NonEmptyString get() = NES("?")
        override val typeArguments: List<Scala3TypeRef> get() = []
        override val packageName: NonEmptyString? get() = null
        override val isTypeParamRef: Boolean get() = false
        override val owner: Scala3TypeRef? get() = null
        override val aliasExpansion: Scala3TypeRef? get() = null
        override val aliasModule: String? get() = null
    }

    val dottedName: NonEmptyString get() = dottedNameFunction(this)

    /** True when this ref is owner-qualified — a member type of another type, not a top-level type. */
    val isNested: Boolean get() = this is Nested

    /** True when this ref carries type arguments, e.g. `Array[Color]`. */
    val isApplied: Boolean get() = typeArguments.isNotEmpty()

    /** True when this ref is `scala.Array` itself, not a type from another package that only shares the
     *  simple name `Array`. */
    val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == NES("Array")

    /** This ref with [typeArguments] replaced, keeping the same variant. */
    fun withTypeArguments(typeArguments: List<Scala3TypeRef>): Scala3TypeRef = when (this) {
        is TopLevel -> copy(typeArguments = typeArguments)
        is TypeParam -> copy(typeArguments = typeArguments)
        is Nested -> copy(typeArguments = typeArguments)
        is Alias -> copy(typeArguments = typeArguments)
        is EmptyPackageTopLevel -> copy(typeArguments = typeArguments)
        is EmptyPackageAlias -> copy(typeArguments = typeArguments)
        is UpperBoundedWildcard -> this
    }

    final override fun toString(): String = toStringFunction(this)

    companion {
        private val scalaPkg = NES("scala")
        private val javaLangPkg = NES("java.lang")
        private val javaUtilPackage = NES("java.util")

        /** Validates a flat, untyped reference shape (the same four checks the type used to run in its own
         *  `init {}`) and returns the matching variant. */
        operator fun invoke(
            packageName: NonEmptyString?,
            simpleName: NonEmptyString,
            typeArguments: List<Scala3TypeRef> = [],
            isTypeParamRef: Boolean = false,
            owner: Scala3TypeRef? = null,
            aliasExpansion: Scala3TypeRef? = null,
            aliasModule: String? = null,
            inEmptyPackage: Boolean = false,
        ): Scala3TypeRef {
            require(!(inEmptyPackage && (isTypeParamRef || owner != null || packageName != null))) {
                "an empty-package type has no package, is not a type-parameter ref and is not owner-qualified; " +
                    "got $simpleName with packageName='$packageName', isTypeParamRef=$isTypeParamRef, " +
                    "owner=${owner?.dottedName}"
            }
            require(!(isTypeParamRef && owner != null)) {
                "a type-parameter ref cannot be owner-qualified; got $simpleName under ${owner?.dottedName}"
            }
            require(packageName == null == (isTypeParamRef || owner != null || inEmptyPackage)) {
                "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
                    "have none; got packageName='$packageName', isTypeParamRef=$isTypeParamRef, owner=${owner?.dottedName}"
            }
            require(aliasExpansion == null || (!isTypeParamRef && owner == null)) {
                "an alias reference cannot be a type-parameter ref or owner-qualified; got $simpleName"
            }
            require(aliasModule == null || aliasExpansion != null) {
                "aliasModule requires a non-null aliasExpansion; got $simpleName"
            }
            return when {
                owner != null -> Nested(owner, simpleName, typeArguments)
                isTypeParamRef -> TypeParam(simpleName, typeArguments)
                inEmptyPackage -> if (aliasExpansion == null) {
                    EmptyPackageTopLevel(simpleName, typeArguments)
                } else {
                    EmptyPackageAlias(simpleName, aliasExpansion, aliasModule, typeArguments)
                }

                else -> {
                    val rootPackage = checkNotNull(packageName) {
                        "unreachable: the package require above rejects a package-less $simpleName"
                    }
                    if (aliasExpansion == null) {
                        TopLevel(rootPackage, simpleName, typeArguments)
                    } else {
                        Alias(rootPackage, simpleName, aliasExpansion, aliasModule, typeArguments)
                    }
                }
            }
        }

        /** A top-level reference in [packageName], or in the empty package when it is null. */
        fun inPackage(
            packageName: NonEmptyString?,
            simpleName: NonEmptyString,
            typeArguments: List<Scala3TypeRef> = [],
        ): Scala3TypeRef = invoke(packageName, simpleName, typeArguments, inEmptyPackage = packageName == null)

        val NOTHING: Scala3TypeRef = TopLevel(scalaPkg, NES("Nothing"))
        val ANY_REF: Scala3TypeRef = TopLevel(scalaPkg, NES("AnyRef"))

        /** `scala.Array`'s element for a Kotlin `Array<*>`: it erases to `Object[]`, which bare `Array[?]` does not. */
        val ANY_REF_WILDCARD: Scala3TypeRef = UpperBoundedWildcard(ANY_REF)
        val ANY: Scala3TypeRef = TopLevel(scalaPkg, NES("Any"))
        val UNIT: Scala3TypeRef = TopLevel(scalaPkg, NES("Unit"))
        val OBJECT: Scala3TypeRef = TopLevel(javaLangPkg, NES("Object"))
        val INT: Scala3TypeRef = TopLevel(scalaPkg, NES("Int"))
        val BOOLEAN: Scala3TypeRef = TopLevel(scalaPkg, NES("Boolean"))
        val LONG: Scala3TypeRef = TopLevel(scalaPkg, NES("Long"))
        val SHORT: Scala3TypeRef = TopLevel(scalaPkg, NES("Short"))
        val BYTE: Scala3TypeRef = TopLevel(scalaPkg, NES("Byte"))
        val CHAR: Scala3TypeRef = TopLevel(scalaPkg, NES("Char"))
        val FLOAT: Scala3TypeRef = TopLevel(scalaPkg, NES("Float"))
        val DOUBLE: Scala3TypeRef = TopLevel(scalaPkg, NES("Double"))
        val NULL: Scala3TypeRef = TopLevel(scalaPkg, NES("Null"))
        val STRING: Scala3TypeRef = TopLevel(javaLangPkg, NES("String"))
        val CHAR_SEQUENCE: Scala3TypeRef = TopLevel(javaLangPkg, NES("CharSequence"))
        val INTEGER: Scala3TypeRef = TopLevel(javaLangPkg, NES("Integer"))
        val BOOLEAN_BOXED: Scala3TypeRef = TopLevel(javaLangPkg, NES("Boolean"))
        val CHARACTER: Scala3TypeRef = TopLevel(javaLangPkg, NES("Character"))
        val COLLECTION: Scala3TypeRef = TopLevel(javaUtilPackage, NES("Collection"))
        val ITERATOR: Scala3TypeRef = TopLevel(javaUtilPackage, NES("Iterator"))
        val LIST_ITERATOR: Scala3TypeRef = TopLevel(javaUtilPackage, NES("ListIterator"))
        val LIST: Scala3TypeRef = TopLevel(javaUtilPackage, NES("List"))
        val SET: Scala3TypeRef = TopLevel(javaUtilPackage, NES("Set"))
        val MAP: Scala3TypeRef = TopLevel(javaUtilPackage, NES("Map"))
        val PRODUCT: Scala3TypeRef = TopLevel(scalaPkg, NES("Product"))
        val SERIALIZABLE: Scala3TypeRef = TopLevel(scalaPkg, NES("Serializable"))
        val REFLECT_ENUM: Scala3TypeRef = TopLevel(NES("scala.reflect"), NES("Enum"))
        val MIRROR: Scala3TypeRef = TopLevel(NES("scala.deriving"), NES("Mirror"))
        val MIRROR_PRODUCT: Scala3TypeRef = Nested(MIRROR, NES("Product"))
        val MIRROR_SUM: Scala3TypeRef = Nested(MIRROR, NES("Sum"))
        val CHILD_ANNOTATION: Scala3TypeRef = TopLevel(NES("scala.annotation.internal"), NES("Child"))

        /** The real, production dotted name a suspend-derived DEFDEF's return type unions against --
         *  `kettle-runtime`'s own opaque type, referenced by name only (mirrors [MIRROR]'s own bare
         *  package-rooted reference pattern -- the mangled companion this type's own `object` compiles
         *  to does not affect this type-position use). */
        val COROUTINE_SUSPENDED: Scala3TypeRef = TopLevel(NES("halotukozak.kettle.runtime"), NES("CoroutineSuspended"))

        /** `kotlin.coroutines.Continuation[T]`, referenced directly rather than via `kettle-runtime`'s own
         *  bare alias -- a Scala consumer needs no `kettle-runtime` on its classpath just to declare/call
         *  a derived suspend signature. */
        fun continuation(result: Scala3TypeRef): Scala3TypeRef =
            TopLevel(NES("kotlin.coroutines"), NES("Continuation"), typeArguments = [result])

        fun array(element: Scala3TypeRef): Scala3TypeRef = TopLevel(scalaPkg, NES("Array"), typeArguments = [element])

        /** Scala 3's repeated-parameter type, `scala.<repeated>[T]` — the ONE type `T*` call syntax is
         *  gated on. Signature-only: it must never reach a JVM descriptor. */
        fun repeated(element: Scala3TypeRef): Scala3TypeRef =
            TopLevel(scalaPkg, NES("<repeated>"), typeArguments = [element])

        /** What dotc's own erasure turns a `scala.<repeated>[T]` parameter into at a call site — measured,
         *  not assumed. The module-facade forwarder's own descriptor must use this at the repeated
         *  position. */
        val SCALA_IMMUTABLE_SEQ: Scala3TypeRef = TopLevel(NES("scala.collection.immutable"), NES("Seq"))

        fun typeParam(name: NonEmptyString): Scala3TypeRef = TypeParam(name)

        fun comparable(element: Scala3TypeRef): Scala3TypeRef =
            TopLevel(javaLangPkg, NES("Comparable"), typeArguments = [element])
    }
}

/**
 * A declaration-site type parameter: `TYPEPARAM <name> TYPEBOUNDS(<lower>, <upper>) [PRIVATE LOCAL]
 * [COVARIANT|CONTRAVARIANT]`.
 *
 * Defaults match Scala 3's own convention: unbounded parameters pickle `scala.Nothing` .. `scala.Any`.
 *
 * [additionalUpperBounds] holds bounds 2..n of a Kotlin type parameter with multiple upper bounds
 * (`where T : A, T : B`); [upperBound] stays the FIRST bound. An EMPTY list runs the pickler's exact
 * single-bound code path, so the single-upper-bound byte sequence is structurally identical. When
 * non-empty, the pickler emits a Scala 3 intersection upper bound (`T <: A & B`), a slot-dependent
 * encoding.
 */
data class Scala3TypeParam(
    val name: NonEmptyString,
    val variance: Scala3Variance = Scala3Variance.INVARIANT,
    val lowerBound: Scala3TypeRef = Scala3TypeRef.NOTHING,
    val upperBound: Scala3TypeRef = Scala3TypeRef.ANY,
    val additionalUpperBounds: List<Scala3TypeRef> = [],
    /** The bound dotc erases this parameter to when it differs from [upperBound], the bound kotlinc erases
     *  to: several interface bounds, where scalac picks one by its own rule. Null when both agree. */
    val scalaErasure: Scala3TypeRef? = null,
)

/** One value parameter: `PARAM <name> <type tpt>`. */
data class Scala3Param(
    val name: NonEmptyString,
    val type: Scala3TypeRef,
    /** True when this is a Kotlin `vararg` / Scala repeated parameter. [type] stays the ARRAY shape the
     *  real kotlinc host method's descriptor is computed from; only the PICKLED type tree becomes
     *  `scala.<repeated>[T]`, and only the module-facade forwarder's OWN descriptor becomes Seq-shaped. */
    val isVararg: Boolean = false,
)

/**
 * A method: `DEFDEF <name> <typeParams> (<params> | EMPTYCLAUSE | nothing) <returnType>`.
 *
 * `hasParamClause` is separate because the two zero-param shapes pickle differently: `def greet(): String`
 * emits one EMPTYCLAUSE byte, `def name: String` emits none. Collapsing them changes the signature.
 *
 * No body field, permanently: TASTY drives the caller's typechecking; the JVM resolves the call by
 * descriptor against kotlinc's own untouched `.class` bytecode. `match` exhaustiveness is a property of
 * the consumer's own SEALED/`@Child` type declaration, not of the producing method's body, which no
 * non-inline consumer re-typechecks. Exceptions: `inline` members ARE re-typechecked at the call site, and
 * Kettle's own synthesized module/facade stubs (`KettleClassFileWriter.emptyClass()`) need a real `MODULE$`
 * plus per-member forwarders (`ModuleFacadeRuntimeBacking`) or a top-level call throws `NoSuchFieldError`.
 *
 * `receiverParam` is extension-method parameter clause 1: zero own params ->
 * `PARAM(receiver), EMPTYCLAUSE, <returnType>, EXTENSION`; N own params -> `PARAM(receiver), SPLITCLAUSE,
 * PARAM x N, <returnType>, EXTENSION`. SPLITCLAUSE separates the receiver clause from a non-empty own
 * clause only. EXTENSION is written last, like `Scala3TreePickler.pickleClass()`'s other trailing flags.
 * No grouping construct: each extension function becomes its own [Scala3DefDef] with its own receiver copy.
 */

/**
 * What a [Scala3DefDef] IS beyond an ordinary, unmodified-from-Kotlin method: exactly one of these kinds,
 * carried in [Scala3DefDef.synthesis] (`null` for an ordinary method). A sealed type makes "exactly one of
 * these, or none" a property of the type itself rather than a set of require()s cross-checking four
 * separately-nullable fields for mutual exclusion.
 */
sealed interface Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED trailing-default-suffix overload, deliberately scoped to a
 * strict trailing run of Kotlin-defaulted parameters — see `KotlinToScala3Mapper.mapFunction`'s own KDoc
 * for the full scope statement.
 *
 * [droppedParams] are the trailing parameters THIS overload omits, in Kotlin declaration order, carrying
 * their real (mapped) types — i.e. exactly `originalFunction.params.takeLast(droppedParams.size)`. Needed
 * by `kettle-tasty-emitter`'s runtime backing to know (a) how many/which dummy values to push, one per
 * dropped parameter, of the right JVM type, and (b) the full original parameter list
 * (`owningDefDef.params + droppedParams`, in order) so it can compute both the real `<name>$default`
 * descriptor and [mask].
 */
class Scala3DefaultForward(
    val droppedParams: NonEmptyList<Scala3Param>,
    /**
     * Bitmask over ALL of the original function's value parameters (0-indexed, receiver/context NOT
     * counted): bit `i` set means value-parameter `i` is dropped by this overload. One bit per dropped
     * parameter: a trailing run, or a single non-trailing index.
     */
    val mask: Int,
    /**
     * Original-position indices (the same space as [mask]) of dropped parameters that are a direct,
     * non-nullable `kotlin.Result`: kotlinc compiles those positions of `<name>$default` as bare `Object`.
     */
    val droppedDirectResultIndices: Set<Int> = [],
) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED operator-alias forwarder: [realMethodName] is the ORIGINAL
 * Kotlin method name to forward to — this `Scala3DefDef`'s own `name`/`params`/`returnType`/
 * `receiverParam`/`jvmOwner*` are otherwise IDENTICAL to the real method's (same descriptor), so
 * `kettle-tasty-emitter`'s runtime backing needs no dummy values or mask (unlike [Scala3DefaultForward]) —
 * just a pure pass-through call to the real method under this different name.
 */
class Scala3OperatorAlias(val realMethodName: NonEmptyString) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED value-class companion `apply(underlying: U): V` -- the sole
 * construction entry point a derived `@JvmInline value class` supports, present only when its primary
 * constructor is public. Adds NO new TASTY shape (an ordinary companion method through the existing
 * pickler machinery); it exists purely so `RuntimeBackingSpec`/`ValueClassRuntimeBacking` know this
 * method's real body must `INVOKESTATIC` the root class's `box-impl`, and so the facade-forwarder walk
 * does not ALSO try to forward it as an ordinary same-named companion method (which never exists on any
 * real compiled host).
 */
object Scala3ValueClassConstructor : Scala3DefDefSynthesis

/**
 * The TASTY/JVM name of a constructor DEFDEF. A [Scala3DefDef] carrying this name in
 * [Scala3ClassDef.methods] is an AUXILIARY constructor overload — the PRIMARY constructor is still written
 * separately from [Scala3ClassDef.ctorParams] by `Scala3TreePickler.primaryConstructor`, which stays
 * byte-identical: a reduced-arity `Scala3DefDef` named `<init>` pickles as an ORDINARY Scala overload
 * through the pre-existing generic `Scala3TreePickler.defDef()` writer, exactly like every other
 * synthesized overload this file already models ([Scala3DefaultForward]/[Scala3CopyOverload]) — measured
 * to need no new writer, no new node kind, no new modifier flag.
 *
 * [Scala3DefaultForward] is REUSED for a constructor overload rather than adding a new marker type
 * — a constructor overload is distinguished purely by `name == CONSTRUCTOR_NAME`; when so,
 * `kettle-tasty-emitter`'s runtime backing (`CtorDefaultForwarderRuntimeBacking`) knows the forward targets
 * kotlinc's own real marker+mask `<init>` via `INVOKESPECIAL` constructor chaining, never a static
 * `$default` via `INVOKESTATIC` (a JVM `<init>` can never be `INVOKESTATIC`d).
 */
val CONSTRUCTOR_NAME: NonEmptyString = NES("<init>")

/** True when this is [CONSTRUCTOR_NAME] -- the real JVM `<init>` name, never a user-chosen identifier. */
val NonEmptyString.isConstructor: Boolean get() = this == CONSTRUCTOR_NAME

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED reduced-arity companion `apply` of a data class with a defaulted
 * primary-constructor parameter: `Point(1)` for `data class Point(val x: Int, val y: Int = 2)`. It mirrors the
 * reduced-arity `<init>` overload described by [forward], and its runtime body constructs the root class through
 * kotlinc's own marker+mask `<init>` the same way that constructor overload does. Adds NO new TASTY shape (an
 * ordinary companion overload through the existing pickler machinery); the facade-forwarder walk skips it because
 * no real compiled host declares such an `apply`.
 */
class Scala3CtorDefaultApply(val forward: Scala3DefaultForward) : Scala3DefDefSynthesis

/**
 * Marks a [Scala3DefDef] as a SYNTHESIZED PARTIAL-`copy` overload.
 *
 * [suppliedIndices] are the 0-indexed positions, in `Scala3ClassDef.ctorParams` order, of the constructor
 * parameters this overload DOES take as arguments; every other position is sourced at runtime from the
 * receiver's own current field value (`ALOAD 0; GETFIELD this.<name>`), exactly Scala's `copy` semantics
 * for an omitted argument.
 *
 * Deliberately NOT [Scala3DefaultForward]: that type's entire design assumes the omitted value comes from
 * `INVOKESTATIC <name>$default`, i.e. from kotlinc's own compiled default-computation. `copy` is
 * Kettle-synthesized from scratch; no kotlinc `copy$default$N` exists to forward to.
 *
 * Adds NO new TASTY shape: a reduced-arity [Scala3DefDef] pickles as an ordinary Scala overload through the
 * pre-existing generic `Scala3TreePickler.defDef()` writer, and the pickler never reads this field. It
 * exists purely as the signal `kettle-tasty-emitter`'s runtime backing needs.
 */
class Scala3CopyOverload(val suppliedIndices: List<Int>) : Scala3DefDefSynthesis {
    init {
        require(suppliedIndices == suppliedIndices.sorted()) {
            "copyOverload.suppliedIndices must be in ascending constructor-parameter order, got $suppliedIndices"
        }
    }
}

/**
 * The trailing `using Continuation[T]` clause of a suspend-derived [Scala3DefDef], written by
 * `Scala3TreePickler.defDef()` strictly AFTER [Scala3DefDef.params] (the ordinary own clause) and BEFORE
 * [Scala3DefDef.returnType] — the opposite end of the DEFDEF from [Scala3DefDef.contextParams], which
 * stays leading-only and semantically distinct (real Kotlin `context(...)`, never suspend's
 * `Continuation`). [Scala3DefDef.suspendClause] being non-null IS the suspend signal — there is no
 * separate boolean to keep paired with it.
 */
class SuspendClause(val param: Scala3Param, val boxedReturn: SuspendBoxedReturn? = null)

/**
 * Marks a suspend function whose return type is a `@JvmInline` value class over a reference type. kotlinc
 * returns the bare underlying value when the call completes without suspending and the value class box only
 * after a suspension, so the runtime forwarder must box the bare value itself. The box class is
 * [Scala3DefDef.returnType]; [rootUnderlying] is the type `box-impl` takes (the root of a nested chain).
 * [nullableReturn] is true when the declared return is nullable, in which case a `null` result is an absent
 * value and stays `null` instead of being boxed.
 */
data class SuspendBoxedReturn(val rootUnderlying: Scala3TypeRef, val nullableReturn: Boolean)

/** A Scala 3 member whose runtime backing forwards to a member of a real Kotlin JVM class. */
sealed interface Scala3JvmBackedMember {
    /** True when the forwarded-to member is a JVM STATIC (a file facade) rather than an instance method on a
     *  Kotlin `object` singleton reached through its `INSTANCE` field. */
    val jvmOwnerIsStatic: Boolean
}

/**
 * One method signature. Its fields have two different readers:
 * - TASTY shape: [name], [returnType], [typeParams], [receiverParam], [contextParams], [params],
 *   [hasParamClause], [isAbstract] and [suspendClause] are read by `Scala3TreePickler.defDef()`, whose KDoc
 *   (and its helpers' KDoc) carries the encoding rationale.
 * - Runtime backing: [jvmOwnerInternalName], [jvmOwnerIsStatic], [synthesis], [valueClassMangledHost],
 *   [jvmMethodName], [directBridgeReturn], [directBridgeParamIndices], [directBridgeReceiver] and
 *   [valueClassMemberBridge] are never read by the pickler. `RuntimeBackingSpecBuilders` (kettle-tasty-emitter)
 *   turns them into the bytecode patches that forward to the real compiled Kotlin method. Each defaults to
 *   its no-op value, so a construction site sets only the ones that apply.
 */
data class Scala3DefDef(
    val name: NonEmptyString,
    val returnType: Scala3TypeRef,
    val typeParams: List<Scala3TypeParam> = [],
    val receiverParam: Scala3Param? = null,
    /**
     * Scala 3 CONTEXTUAL parameters — the `using` clause of `def f(using logger: Logger)(name: String): R` —
     * a leading clause of `GIVEN`-flagged `PARAM`s BEFORE [receiverParam] and [params]. This is the
     * `using`-clause shape, not the `Foo ?=> R` context-function-value shape; both erase to the identical
     * JVM descriptor and support identical caller syntax.
     */
    val contextParams: List<Scala3Param> = [],
    val params: List<Scala3Param> = [],
    val hasParamClause: Boolean = true,
    /** JVM internal name of the real Kotlin class this method forwards to at runtime, or `null` when unknown. */
    val jvmOwnerInternalName: NonEmptyString? = null,
    override val jvmOwnerIsStatic: Boolean = true,
    /**
     * What this `Scala3DefDef` is beyond an ordinary, unmodified-from-Kotlin method, or `null` for an
     * ordinary one: exactly one of [Scala3DefaultForward]/[Scala3OperatorAlias]/[Scala3CopyOverload]/
     * [Scala3ValueClassConstructor], selecting which forwarding body the runtime backing synthesizes. It adds
     * no TASTY shape: the def pickles as an ordinary method or overload.
     */
    val synthesis: Scala3DefDefSynthesis? = null,
    /**
     * True when a parameter or the return type is a `@JvmInline value class` erased to its underlying
     * primitive/`String` by `Scala3TypeMapping.tableStakesValueClassUnderlying`. kotlinc name-mangles such a
     * method (`-<hash>`), so the runtime backing resolves the real host method by scanning the compiled host
     * `.class` (name prefix plus erased-descriptor match) rather than trusting [name].
     */
    val valueClassMangledHost: Boolean = false,
    /**
     * True when the real Kotlin method is genuinely abstract (`KFunctionDecl.isAbstract`). Kettle pickles no
     * method bodies, so `Scala3TreePickler.defDef()` writes a placeholder rhs unless this is set; see
     * `pickleDefDefRhsPlaceholder`'s KDoc for the dotc rule that makes this necessary. Every
     * Kettle-synthesized `Scala3DefDef` (`copy`/`apply`/`unapply`/`values()`/default-forward/operator-alias/
     * constructor overload) is concrete, hence the `false` default.
     */
    val isAbstract: Boolean = false,
    /** Mirrors [halotukozak.kettle.model.intermediate.KFunctionDecl.jvmMethodName] — the real compiled JVM method
     *  name when `@JvmName` made it diverge from the Kotlin source name, else null. */
    val jvmMethodName: NonEmptyString? = null,
    /**
     * The real JVM name of a class or interface member whose Scala name differs from it (an extension property's
     * `value` over `getValue`), pickled as `@targetName` so a call site links to the compiled method directly. Null
     * for every other member, and for a facade member, whose forwarder is generated under the Scala name.
     */
    val targetName: NonEmptyString? = null,
    /**
     * Non-null ONLY on a suspend-derived DEFDEF; `suspendClause != null` IS the suspend signal. Read by:
     *  - `Scala3TreePickler.defDef()`: pickles [returnType] wrapped as `ORtype(<returnType>,
     *    CoroutineSuspended)` instead of the bare type.
     *  - `VarargOverloadDisambiguation.descriptorsOf`: the descriptor's return component is
     *    `Ljava/lang/Object;` (real dotc erases `T | CoroutineSuspended` to `Object` for every `T`), and
     *    [SuspendClause.param] is appended AFTER [params], mirroring how [contextParams] is prepended
     *    BEFORE [receiverParam]/[params].
     */
    val suspendClause: SuspendClause? = null,
    /**
     * True ONLY when this def's own return type is a DIRECT, non-nullable `kotlin.Result<T>` reference --
     * a position real kotlinc compiles to a bare `java.lang.Object` (never `Lkotlin/Result;`, never a
     * `box-impl` call). The `DIRECT_BOX_BRIDGE` runtime backing patches a bridge method that calls the
     * bare-`Object`-shaped host and boxes its raw result. Computed from the ORIGINAL `KTypeRef`, before
     * `.toScala3()` drops nullability: a nullable or generic-argument-nested `Result` stays `false`, since
     * kotlinc boxes those itself.
     */
    val directBridgeReturn: Boolean = false,
    /**
     * 0-based indices into [params] (never [receiverParam]/[contextParams]) that are each a DIRECT,
     * non-nullable `kotlin.Result<T>` reference -- the parameter-position sibling of [directBridgeReturn].
     * `DIRECT_BOX_BRIDGE` unboxes each marked argument (`unbox-impl`) before forwarding it to the real,
     * bare-`Object`-shaped host method.
     * `RuntimeBackingSpec.DirectBoxBridge.paramBridgedIndices` re-expresses these against the FULL
     * context+receiver+params+trailing descriptor list, never against [params] alone -- see [directBridgeReceiver].
     */
    val directBridgeParamIndices: Set<Int> = [],
    /**
     * True only when [receiverParam] is a DIRECT, non-nullable `kotlin.Result<T>` reference -- the
     * receiver-position sibling of [directBridgeReturn]/[directBridgeParamIndices]. kotlinc compiles this
     * position to a bare `java.lang.Object` too, so `DIRECT_BOX_BRIDGE` unboxes it before the real host call
     * exactly like a marked value parameter.
     */
    val directBridgeReceiver: Boolean = false,
    /**
     * True for a `@JvmInline value class` member whose real compiled method does not exist under this
     * name and descriptor: static-only, or a name-mangled instance form. The emitter patches a real
     * instance method under this name that forwards to the real one.
     */
    val valueClassMemberBridge: Boolean = false,
    /**
     * The Kotlin source name of a [valueClassMangledHost] method whose Scala [name] differs from it -- a top-level
     * factory re-homed as companion `apply`. The runtime backing scans the host for `<hostSourceName>-<hash>`;
     * null means [name] is that prefix.
     */
    val hostSourceName: NonEmptyString? = null,
    /**
     * The reified type parameters of a Kotlin `inline fun <reified T>` whose host body is rewritten into a
     * `ClassTag`-taking variant. Each gets one entry of [reifiedTagParams], a trailing `using ClassTag[T]`
     * clause (`def f[T: ClassTag](...)`) that the real host method does not take.
     */
    val reifiedClassParams: List<NonEmptyString> = [],
    /**
     * The package this method is qualified-private to (`private[pkg] def`), or null for an unrestricted method.
     * Pickled as `PRIVATEqualified` over a reference to the package, so scalac rejects a caller outside it;
     * the compiled method itself stays public.
     */
    val privateWithin: NonEmptyString? = null,
    /**
     * The underlying type each bridged generic value class position wraps, keyed by param index,
     * [BRIDGE_RECEIVER] or [BRIDGE_RETURN]. Absent when unknown; the real host method is then matched on any
     * reference type at that position.
     */
    val directBridgeUnderlying: Map<Int, Scala3TypeRef> = emptyMap(),
) : Scala3JvmBackedMember {
    companion {
        const val BRIDGE_RECEIVER: Int = -1
        const val BRIDGE_RETURN: Int = -2
    }

    /** The trailing `using` parameters for [reifiedClassParams], named as scalac names context-bound evidence. */
    val reifiedTagParams: List<Scala3Param>
        get() = reifiedClassParams.mapIndexed { index, typeParam ->
            Scala3Param(
                NES("evidence\$${index + 1}"),
                Scala3TypeRef(NES("scala.reflect"), NES("ClassTag"), [Scala3TypeRef.TypeParam(typeParam)]),
            )
        }

    init {
        require(!valueClassMangledHost || synthesis !is Scala3OperatorAlias) {
            "$name carries valueClassMangledHost alongside an operatorAlias -- a synthesized forwarder is exactly one kind"
        }
        require(hasParamClause || params.isEmpty()) {
            "$name declares ${params.size} parameters but hasParamClause=false"
        }
        require(synthesis !is Scala3CopyOverload || name == NES("copy")) {
            "$name carries a copyOverload but is not named copy; only CaseClassSynthesis synthesizes these"
        }
        require(synthesis !is Scala3CopyOverload || synthesis.suppliedIndices.size == params.size) {
            "$name: copyOverload supplies ${(synthesis as? Scala3CopyOverload)?.suppliedIndices?.size} indices " +
                "but the DefDef declares ${params.size} parameters"
        }
        require(receiverParam == null || params.none { it.name == receiverParam.name }) {
            "$name's receiver is named '${receiverParam?.name}', which collides with one of its own parameters"
        }
        require(directBridgeParamIndices.all { it in params.indices }) {
            "$name: directBridgeParamIndices $directBridgeParamIndices must all index into params (size ${params.size})"
        }
        require(!directBridgeReceiver || receiverParam != null) {
            "$name: directBridgeReceiver needs a receiverParam"
        }
        require(contextParams.isEmpty() || hasParamClause) {
            "$name declares a using clause but hasParamClause=false; a Kotlin-derived contextual function " +
                "is always fully parenthesized and needs EMPTYCLAUSE after the using clause"
        }
        require(contextParams.map { it.name }.toSet().size == contextParams.size) {
            "$name has duplicate contextual-parameter names: ${contextParams.map { it.name }}"
        }
        require(contextParams.none { cp -> params.any { it.name == cp.name } }) {
            "$name has a contextual parameter whose name collides with one of its own parameters: " +
                contextParams.map { it.name }.filter { n -> params.any { it.name == n } }
        }
        require(receiverParam == null || contextParams.none { it.name == receiverParam.name }) {
            "$name has a contextual parameter named '${receiverParam?.name}', which collides with its receiver"
        }
    }

    /** True when this method pickles with a receiver clause plus TASTY's EXTENSION modifier. */
    val isExtension: Boolean get() = receiverParam != null
}

/** A value: `VALDEF <name> <type tpt>`. No initialiser — see [Scala3DefDef]. */
data class Scala3ValDef(
    val name: NonEmptyString,
    val type: Scala3TypeRef,
    /**
     * JVM internal name of the real Kotlin class this property's getter forwards to at runtime, or `null`
     * when unknown/not applicable (e.g. a case-class constructor accessor, which `RuntimeBackingSpec`'s own
     * `accessors`/`Accessor` mechanism already backs by reading the real field directly — this field is only
     * consulted for a `Scala3ObjectDef.values` entry, i.e. a module/companion-level property).
     */
    val jvmOwnerInternalName: NonEmptyString? = null,
    override val jvmOwnerIsStatic: Boolean = true,
    /**
     * True for a Kotlin `var` property — a class-body one only; a primary-constructor `var` is a distinct
     * shape ([Scala3ClassDef.values]' own PARAM/CASEaccessor encoding, not this VALDEF one) not affected by
     * this field. Real scalac pickles a class-body `var x: T` as a `MUTABLE`-flagged VALDEF (this flag)
     * PLUS a SEPARATE sibling `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE` and
     * `FIELDaccessor` — `Scala3TreePickler.classDef` emits that second DEFDEF only when this is true.
     */
    val isMutable: Boolean = false,
    /**
     * True when the real Kotlin property is genuinely abstract (`KPropertyDecl.isAbstract`; same mechanism
     * as [Scala3DefDef.isAbstract] — see that field's KDoc for the full `normalizeFlags` rationale).
     * `Scala3TreePickler.valDef()` reads this field to decide whether to emit a minimal placeholder rhs.
     *
     * Defaults to `false`, deliberately, preserving every existing and synthesized construction site
     * (mirrors [Scala3DefDef.isAbstract]'s own default rationale).
     *
     * Only matters for a PLAIN-class constructor `val`/class-body property pickled through THIS
     * `VALDEF`-tagged path. A `data class` constructor accessor is NOT affected — it routes through
     * `Scala3ClassDef.caseAccessors` and the TASTY `PARAM` tag instead, which `normalizeFlags`' own
     * `tag != PARAM` guard structurally exempts regardless of flags (which is why case classes have always
     * worked correctly here).
     */
    val isAbstract: Boolean = false,
    /** Mirrors [halotukozak.kettle.model.intermediate.KPropertyDecl.jvmGetterName] — null means kotlinc compiled NO
     *  getter (the `@JvmField`-hoisted shape). Read by `RuntimeBackingSpec` to decide whether this value's
     *  facade forwarder reads a real static FIELD or calls a real getter METHOD. */
    val jvmGetterName: NonEmptyString? = null,
    /** Mirrors [halotukozak.kettle.model.intermediate.KPropertyDecl.jvmFieldName]. */
    val jvmFieldName: NonEmptyString? = null,
    /** Real JVM accessor name when it differs from [name] (e.g. `getContext`); emitted as `@targetName`. */
    val targetName: NonEmptyString? = null,
    /**
     * True for a `@JvmInline value class` property whose real compiled getter does not exist as a real
     * instance-dispatchable form on the root class: static-only (`kotlin.Result.isFailure`, compiled
     * `isFailure-impl(Object): Boolean`, no instance twin). Mirrors [Scala3DefDef.valueClassMemberBridge]
     * -- a property is read-only (zero-arg getter), so it needs none of that field's method-specific
     * param/receiver/suspend gap checks, only the same "no real instance form exists under this name"
     * fact. The emitter patches a real instance method under this name that forwards to the real one.
     */
    val valueClassMemberBridge: Boolean = false,
    /**
     * True for a read-only property whose type is a generic `@JvmInline value class` (`Box<String>`): kotlinc
     * compiles its getter to the erased underlying type under a mangled name, so the emitter patches a getter
     * returning the box class that calls the real one and boxes its result.
     */
    val directBridgeGetter: Boolean = false,
) : Scala3JvmBackedMember

/** One Scala 3 enum case, emitted as a `val` in the enum's companion. */
data class Scala3EnumCase(
    val name: NonEmptyString,
    val ordinal: Int,
    val enumType: Scala3TypeRef,
) {
    init {
        require(ordinal >= 0) { "$name has a negative ordinal $ordinal" }
    }
}

/**
 * A [Scala3Annotation]'s single argument, because dotc's own `Annotations.Child` builds it as
 * `sym.owner.thisType.select(sym.name, sym)` — which is a `TermRef` for a term symbol and a `TypeRef` for
 * a type symbol. Exactly one of these three shapes — a property of the type, not of require()
 * cross-checking four separately-nullable fields (the same idiom [Scala3ClassKind] already uses).
 * Reusing the enum (term) shape for a class child would emit a `TERMREF` where dotc expects a `TYPEREF`.
 * Every shape is described BY NAME; the pickler never writes dotc's address back-references (see
 * Scala3TreePickler's class KDoc, invariant 1).
 */
sealed interface Scala3AnnotationArgument

/** A member term of another declaration, e.g. an enum case `val` in the enum's companion.
 *  Pickles as `TERMREF <name> -> THIS -> TYPEREF <owner>$`. */
data class TermOwnerArg(val owner: Scala3TypeRef, val name: NonEmptyString) : Scala3AnnotationArgument

/** A TOP-LEVEL term, e.g. a Kotlin `object` sealed subtype.
 *  Pickles as `TERMREF <name> -> TERMREFpkg <package>`. */
data class TermPackageArg(val packageName: NonEmptyString?, val name: NonEmptyString) : Scala3AnnotationArgument

/** A TYPE child, e.g. a case-class sealed subtype.
 *  Pickles as the ordinary `TYPEREF <simple> -> TERMREFpkg <package>` pair. */
data class TypeArg(val type: Scala3TypeRef) : Scala3AnnotationArgument

/**
 * An annotation on a declaration. Kettle emits exactly one: `@scala.annotation.internal.Child` on an
 * enum or sealed root, one per child, whose single [argument] identifies that child (`null` for a bare
 * annotation with no argument at all). [type] defaults to [Scala3TypeRef.CHILD_ANNOTATION] since every
 * current call site constructs that one kind -- kept as a real parameter, not hardcoded, in case a
 * second annotation kind is ever needed.
 */
data class Scala3Annotation(
    val type: Scala3TypeRef = Scala3TypeRef.CHILD_ANNOTATION,
    val argument: Scala3AnnotationArgument? = null,
)

/**
 * What a [Scala3ClassDef] IS: exactly one of these five shapes. A sealed type makes "exactly one of
 * these" a property of the type itself rather than four separately-settable boolean flags
 * (`isTrait`/`isCase`/`isEnum`/`isValueClass`) cross-checked by require() -- the same idiom
 * [Scala3DefDefSynthesis] already uses for [Scala3DefDef].
 */
sealed interface Scala3ClassKind

/** A trait -- [Scala3ClassDef.classParent] is always null for this kind; see its own init. */
object Scala3Trait : Scala3ClassKind

/** An ordinary (non-case, non-enum, non-value-class) class. */
object Scala3PlainClass : Scala3ClassKind

/**
 * A case class. [caseAccessors] mirror [Scala3ClassDef.ctorParams] one-to-one by name and order --
 * [Scala3ClassDef]'s own init still checks that match, since [Scala3ClassDef.ctorParams] lives outside
 * this variant.
 */
class Scala3CaseClass(val caseAccessors: List<Scala3ValDef>) : Scala3ClassKind

/** An enum root. */
object Scala3EnumRoot : Scala3ClassKind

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
object Scala3ValueClassRoot : Scala3ClassKind

/**
 * A class or trait: `TYPEDEF <name> TEMPLATE(<typeParams>, <parents>, <members>) [TRAIT]`.
 *
 * Parent encoding:
 *  - a class writes [classParent] as an `APPLY` constructor call, then each [traitParents] entry as an
 *    `IDENTtpt`
 *  - a trait writes its single parent as a BARE type and has no [classParent] at all
 */
data class Scala3ClassDef(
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
) {
    init {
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
    val isValueClass: Boolean get() = kind is Scala3ValueClassRoot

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
data class Scala3TypeAlias(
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
data class Scala3ObjectDef(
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
    val jvmFacadeInternalName: NonEmptyString? = null,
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
        // "synthesis is not a Scala3OperatorAlias" rather than mere method-name is the safe discriminator).
        val nestedClassNames = nestedClasses.map { it.simpleName }.toSet()
        val unpaired = nestedObjects.filterNot { it.simpleName in nestedClassNames }
        val unpairedLooksLikeOrphanedCompanion = unpaired.filter {
            it.methods.any { m -> m.name == NES("apply") && m.synthesis !is Scala3OperatorAlias }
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

    val fullName: NonEmptyString get() = packageName dot simpleName
}

/**
 * Exactly one emitted `.tasty` file and the class files that must sit beside it.
 *
 * A class and its companion object share ONE `.tasty`, so a source unit carries an optional [classDef] and
 * an optional [objectDef] under a shared [rootName]. Companionship in TASTY is same-package + same-name +
 * same file; there is no link node.
 *
 * For a Kotlin file's top-level declarations, [rootName] is `<FileBase>$package` and [objectDef] is the
 * synthetic facade module, with no [classDef].
 */
data class Scala3SourceUnit(
    val packageName: NonEmptyString?,
    val rootName: NonEmptyString,
    val classDef: Scala3ClassDef? = null,
    val objectDef: Scala3ObjectDef? = null,
) {
    init {
        require(classDef != null || objectDef != null) {
            "$packageName.$rootName has neither a class nor an object to emit"
        }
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

    private val dir: String
        get() = if (packageName == null) "" else packageName.toString().replace('.', '/') + "/"

    /** e.g. `kettle/emitted/Pair.tasty`. */
    val tastyPath: String get() = "$dir$rootName.tasty"

    /** The class file that must carry the TASTY + Scala attributes, e.g. `kettle/emitted/Pair.class`. */
    val classPath: String get() = "$dir$rootName.class"

    /** The module class file, e.g. `kettle/emitted/Pair$.class`. Null when there is no object. */
    val moduleClassPath: String? get() = objectDef?.let { "$dir${it.moduleClassName}.class" }

    val fullName: NonEmptyString get() = packageName dot rootName
}

/** True when this reference's owner chain ends at a class declared in the empty (default) package. */
private val Scala3TypeRef.isRootedInEmptyPackage: Boolean
    get() = generateSequence(this) { it.owner }.last() is Scala3TypeRef.EmptyPackageTopLevel
