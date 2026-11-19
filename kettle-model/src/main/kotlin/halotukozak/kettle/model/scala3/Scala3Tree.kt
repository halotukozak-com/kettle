package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.DeepRecursiveFunction2
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.invoke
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

/** Appends each reference to one shared [StringBuilder], so a nested type argument is not copied once per level. */
private val toStringFunction: DeepRecursiveFunction2<Scala3TypeRef, StringBuilder, Unit> =
    DeepRecursiveFunction { (ref, out) ->
        out.append(ref.dottedName.toString())
        if (ref.typeArguments.isNotEmpty()) {
            out.append('[')
            for ((index, argument) in ref.typeArguments.withIndex()) {
                if (index > 0) out.append(", ")
                callRecursive(argument, out)
            }
            out.append(']')
        }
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
    ) : Scala3TypeRef(),
        PackageRooted {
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
    ) : Scala3TypeRef(),
        PackageRooted {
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

    final override fun toString(): String = buildString { toStringFunction(this@Scala3TypeRef, this) }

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

/** True when this reference's owner chain ends at a class declared in the empty (default) package. */
internal val Scala3TypeRef.isRootedInEmptyPackage: Boolean
    get() = generateSequence(this) { it.owner }.last() is Scala3TypeRef.EmptyPackageTopLevel
