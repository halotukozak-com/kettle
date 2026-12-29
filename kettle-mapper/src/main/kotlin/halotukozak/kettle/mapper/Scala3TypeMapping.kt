@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.BUILTINS
import halotukozak.kettle.mapper.Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES
import halotukozak.kettle.mapper.Scala3TypeMapping.PRIMITIVE_ARRAY_ELEMENTS
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable

/**
 * Translates a Kotlin type reference into the Scala 3 reference Kettle will pickle.
 *
 * Two jobs, deliberately separated: [toScala3] performs the translation, assuming the reference is
 * representable; [unrepresentableReason] decides whether it is (see its own KDoc for the exact boundary).
 * Callers MUST consult [unrepresentableReason] first -- [toScala3] throws on an unrepresentable reference
 * so a missing check surfaces as a loud failure rather than as TASTY that lies about a type.
 *
 * Nullability is DISCARDED for REFERENCE types (`String?` -> `String`): Scala 3's default compilation mode
 * does not track nullability at all, and Kotlin's own compiled null-check intrinsics already enforce
 * non-null parameters at the call boundary -- see `NullableTypeAcceptanceTest`. Nullability is NOT
 * discarded for Kotlin's 8 JVM-primitive-backed builtins (see [NULLABLE_PRIMITIVE_BOXES]): there,
 * nullability changes the real compiled JVM descriptor (`Int?` boxes to `java.lang.Integer`), so discarding
 * it would pickle a signature the real compiled method does not have.
 */
internal object Scala3TypeMapping {
    /**
     * [ref]'s simple name with the companion segment folded into the hosted class name:
     * `Widget.Companion.Row` becomes `Widget.Companion$Row`. Unchanged when no prefix of it is hosted.
     */
    private fun hostedSimpleName(ref: KTypeRef, hosted: Set<NonEmptyString>): NonEmptyString {
        val segments = ref.simpleName.split('.')
        val count = (2..segments.size).firstOrNull { ref.packageName dot segments.take(it).joinToString(".") in hosted }
            ?: return ref.simpleName
        val folded = "${segments[count - 2]}$COMPANION_HOST_SEPARATOR${segments[count - 1]}"
        return NES((segments.take(count - 2) + folded + segments.drop(count)).joinToString("."))
    }

    internal const val COMPANION_HOST_SEPARATOR: Char = '$'

    /**
     * Kotlin builtins that must NOT map identity. `kotlin.Any -> java.lang.Object` because every measured
     * Scala 3 class parent is `java.lang.Object`; `kotlin.String -> java.lang.String` because Scala's
     * `String` is a `Predef` alias for exactly that.
     *
     * The `kotlin.collections.*` rows follow the same rule as the `kotlin.FunctionN` rows:
     * `kotlin.collections.List` is a Kotlin-compiler-only SOURCE-level view — Kotlin's official Java-interop
     * "mapped types" table erases it (read-only and mutable alike) to the REAL `java.util.List` at the JVM
     * level, with no `kotlin.collections.List` class file anywhere. Without these rows a `List<Int>`
     * parameter (`examples/arrow-showcase`'s `mapAll(xs: List<Int>, f: (Int) -> Int): List<Int>`) makes
     * `RuntimeBackingSpec` expect `Lkotlin/collections/List;` where kotlinc's real compiled descriptor
     * says `Ljava/util/List;`.
     */
    private val javaLangPkg = NES("java.lang")

    private val NOTHING_NAME = NES("kotlin.Nothing")

    private val UNIT_NAME = NES("kotlin.Unit")

    /** `Unit?` is the `kotlin.Unit` object's class on the JVM, where `Unit` is `void`. */
    private val NULLABLE_UNIT = Scala3TypeRef(NES("kotlin"), NES("Unit"))

    private val BUILTINS: Map<NonEmptyString, Scala3TypeRef> = mapOf(
        "kotlin.Any" to Scala3TypeRef.OBJECT,
        "kotlin.Unit" to Scala3TypeRef.UNIT,
        "kotlin.Nothing" to Scala3TypeRef.NOTHING,
        "kotlin.Int" to Scala3TypeRef.INT,
        "kotlin.Long" to Scala3TypeRef.LONG,
        "kotlin.Short" to Scala3TypeRef.SHORT,
        "kotlin.Byte" to Scala3TypeRef.BYTE,
        "kotlin.Boolean" to Scala3TypeRef.BOOLEAN,
        "kotlin.Char" to Scala3TypeRef.CHAR,
        "kotlin.Float" to Scala3TypeRef.FLOAT,
        "kotlin.Double" to Scala3TypeRef.DOUBLE,
        "kotlin.String" to Scala3TypeRef.STRING,
        "kotlin.CharSequence" to Scala3TypeRef.CHAR_SEQUENCE,
        "kotlin.Comparable" to Scala3TypeRef(javaLangPkg, NES("Comparable")),
        "kotlin.Enum" to Scala3TypeRef(javaLangPkg, NES("Enum")),
        "kotlin.Throwable" to Scala3TypeRef(javaLangPkg, NES("Throwable")),
        "kotlin.Cloneable" to Scala3TypeRef(javaLangPkg, NES("Cloneable")),
        "kotlin.Number" to Scala3TypeRef(javaLangPkg, NES("Number")),
        "kotlin.Annotation" to Scala3TypeRef(NES("java.lang.annotation"), NES("Annotation")),
        "kotlin.collections.Iterable" to Scala3TypeRef(javaLangPkg, NES("Iterable")),
        "kotlin.collections.MutableIterable" to Scala3TypeRef(javaLangPkg, NES("Iterable")),
        "kotlin.collections.Iterator" to Scala3TypeRef.ITERATOR,
        "kotlin.collections.MutableIterator" to Scala3TypeRef.ITERATOR,
        "kotlin.collections.Collection" to Scala3TypeRef.COLLECTION,
        "kotlin.collections.MutableCollection" to Scala3TypeRef.COLLECTION,
        "kotlin.collections.List" to Scala3TypeRef.LIST,
        "kotlin.collections.MutableList" to Scala3TypeRef.LIST,
        "kotlin.collections.Set" to Scala3TypeRef.SET,
        "kotlin.collections.MutableSet" to Scala3TypeRef.SET,
        "kotlin.collections.Map" to Scala3TypeRef.MAP,
        "kotlin.collections.MutableMap" to Scala3TypeRef.MAP,
        "kotlin.collections.ListIterator" to Scala3TypeRef.LIST_ITERATOR,
        "kotlin.collections.MutableListIterator" to Scala3TypeRef.LIST_ITERATOR,
        "kotlin.collections.Map.Entry" to Scala3TypeRef(null, NES("Entry"), owner = Scala3TypeRef.MAP),
        "kotlin.collections.MutableMap.MutableEntry" to
            Scala3TypeRef(null, NES("Entry"), owner = Scala3TypeRef.MAP),
    ).mapKeys { NES(it.key) }

    /**
     * Kotlin's 8 JVM-primitive-backed builtins box to a DIFFERENT, distinct `java.lang.*` wrapper class
     * when the reference is nullable (`T?`) — unlike every other [BUILTINS] entry (`String`, `Any`, the
     * collection views, ...), which are already reference types with no primitive/boxed distinction to
     * make. Nullability changing the real compiled JVM descriptor here is a genuine CORRECTNESS issue, not
     * the style/design choice the class KDoc's "nullability is discarded" note describes for reference
     * types — javap-verified: `fun findEven(x: Int): Int?` compiles its return type as `java.lang.Integer`,
     * never `int`; leaving it mapped to `scala.Int` (as every non-nullable `Int` correctly is) pickles a
     * TASTY signature the real compiled method does not have.
     */
    private val NULLABLE_PRIMITIVE_BOXES: Map<NonEmptyString, Scala3TypeRef> = mapOf(
        "kotlin.Int" to Scala3TypeRef.INTEGER,
        "kotlin.Long" to Scala3TypeRef(javaLangPkg, NES("Long")),
        "kotlin.Short" to Scala3TypeRef(javaLangPkg, NES("Short")),
        "kotlin.Byte" to Scala3TypeRef(javaLangPkg, NES("Byte")),
        "kotlin.Boolean" to Scala3TypeRef.BOOLEAN_BOXED,
        "kotlin.Char" to Scala3TypeRef.CHARACTER,
        "kotlin.Float" to Scala3TypeRef(javaLangPkg, NES("Float")),
        "kotlin.Double" to Scala3TypeRef(javaLangPkg, NES("Double")),
        // `Unit?` is the `kotlin.Unit` object the host returns; only a non-null `Unit` return is `void`.
        "kotlin.Unit" to Scala3TypeRef(NES("kotlin"), NES("Unit")),
    ).mapKeys { NES(it.key) }

    /**
     * Kotlin's 8 JVM-primitive-array types (`ByteArray`, `IntArray`, ...) map to `scala.Array[<element>]`
     * via [Scala3TypeRef.array]. Each is a Kotlin-compiler "magic" type with no physical `.class` file on
     * any classpath -- the same shape of gap [isKotlinFunctionType] fixes for `kotlin.FunctionN`; without
     * an entry here [toScala3] pickled an unresolvable `TYPEREF ByteArray -> TERMREFpkg kotlin` reference.
     * Measured against real `okhttp3.RequestBody`: one unresolvable overload candidate makes dotc's
     * overload-completion throw for the WHOLE `create` name (all 15 overloads), since dotc must complete
     * every alternative to rank them -- no sibling-overload protection logic exists or is needed once every
     * candidate resolves.
     *
     * A separate table from [BUILTINS] because a primitive-array's Scala target already carries its
     * element as its own type argument (mixing tables would double-apply it); generic `kotlin.Array<T>`
     * stays its own branch in [toScala3] since its element is computed, not looked up.
     */
    private val PRIMITIVE_ARRAY_ELEMENTS: Map<NonEmptyString, Scala3TypeRef> = mapOf(
        "kotlin.ByteArray" to Scala3TypeRef.BYTE,
        "kotlin.IntArray" to Scala3TypeRef.INT,
        "kotlin.LongArray" to Scala3TypeRef.LONG,
        "kotlin.ShortArray" to Scala3TypeRef.SHORT,
        "kotlin.FloatArray" to Scala3TypeRef.FLOAT,
        "kotlin.DoubleArray" to Scala3TypeRef.DOUBLE,
        "kotlin.CharArray" to Scala3TypeRef.CHAR,
        "kotlin.BooleanArray" to Scala3TypeRef.BOOLEAN,
    ).mapKeys { NES(it.key) }

    /**
     * Generic `kotlin.Array<T>`'s dotted name. Unlike [PRIMITIVE_ARRAY_ELEMENTS], its Scala target's
     * element is computed by mapping [KTypeRef.typeArguments]`.single()` recursively, not looked up in a
     * fixed table -- see [KTypeRef.toScala3]'s own `GENERIC_ARRAY` branch.
     */
    private val GENERIC_ARRAY: NonEmptyString = NES("kotlin.Array")

    /** Exposed for the test that pins every row of the table. */
    internal val builtinNames: Set<NonEmptyString> get() = BUILTINS.keys

    /** Exposed for the test that pins every row of the primitive-array table. */
    internal val primitiveArrayNames: Set<NonEmptyString> get() = PRIMITIVE_ARRAY_ELEMENTS.keys

    /**
     * A class-name segment scalac keeps verbatim in the JVM name. A `$` is allowed: scalac emits
     * `object Outer { class `$x` }` as `Outer$$x`, the same name kotlinc uses, so a `$`-named nested
     * class stays reachable. Names with spaces, `-` or other symbols are not.
     */
    internal val PLAIN_IDENTIFIER: Regex = Regex("^[A-Za-z_$][A-Za-z0-9_$]*$")

    /** True when every dot-separated segment of [dottedSimpleName] is a [PLAIN_IDENTIFIER]. */
    private fun isPlainDotChain(dottedSimpleName: NonEmptyString): Boolean =
        dottedSimpleName.split('.').all { PLAIN_IDENTIFIER.matches(it) }

    /** Matches Kotlin's own built-in function-type classifiers: `Function0`, `Function1`, ... `Function22`. */
    private val KOTLIN_FUNCTION_TYPE_NAME: Regex = Regex("^Function[0-9]+$")

    /**
     * True when [this@isKotlinFunctionType] is a Kotlin function type (`(A) -> B`, or an extension
     * function type `Recv.(A) -> B`, folded into the leading type-argument slot) -- Kotlin's source-level
     * `kotlin.FunctionN` marker has no `.class` file; the JVM backend lowers every call site to
     * `kotlin.jvm.functions.FunctionN`. Left unmapped, a `TYPEREF FunctionN -> TERMREFpkg kotlin` reference
     * passes PICKLE but crashes real scalac with `MissingType: Cannot resolve reference to type
     * kotlin.type.FunctionN` the moment any consumer forces full completion of the declaring class
     * (measurably including an ordinary subtype check or pattern-match exhaustiveness, not only a direct
     * call).
     *
     * [toScala3] renames it to `kotlin.jvm.functions.FunctionN`, a genuine SAM type (javap-verified: exactly
     * one abstract method) -- Scala 3's own SAM conversion then turns a lambda literal into a real instance
     * with no bridging code. Type arguments map through the ordinary recursive [toScala3] path with no
     * special boxing: Kotlin already always boxes primitives inside a `FunctionN` type argument, and
     * Scala's generic erasure boxes identically, so the erased JVM shapes already line up.
     */
    internal val KTypeRef.isKotlinFunctionType: Boolean
        get() = packageName == NES("kotlin") && KOTLIN_FUNCTION_TYPE_NAME.matches(simpleName)

    /** The real, `.class`-backed package [isKotlinFunctionType] renames a Kotlin function type reference into. */
    private val KOTLIN_REAL_FUNCTION_PACKAGE: NonEmptyString = NES("kotlin.jvm.functions")

    /** The highest arity kotlin-stdlib ships a numbered `kotlin.jvm.functions.FunctionN` class for. */
    private const val MAX_NUMBERED_FUNCTION_ARITY: Int = 22

    /** The single vararg interface kotlin-stdlib uses for every function type above [MAX_NUMBERED_FUNCTION_ARITY]. */
    private val KOTLIN_VARARG_FUNCTION_NAME: NonEmptyString = NES("FunctionN")

    /**
     * True for a function type that has no numbered class: `Function23` and above. kotlinc lowers those to the
     * vararg `FunctionN<R>`, which has the result as its only type parameter.
     */
    private fun KTypeRef.isFunctionAboveNumberedRange(): Boolean {
        val arity = simpleName.toString().removePrefix("Function").toIntOrNull()
        return arity == null || arity > MAX_NUMBERED_FUNCTION_ARITY
    }

    /**
     * A Kotlin function type's `Any` result stays `scala.Any`, not `java.lang.Object`: a Scala lambda returning a
     * primitive does not conform to `Object` (#790), and both erase to the same descriptor. The result of a suspend
     * function type (preceded by its `Continuation`) is the `Object` the coroutine protocol encodes, so it is kept.
     */
    private fun List<Scala3TypeRef>.withAnyResult(function: KTypeRef): List<Scala3TypeRef> {
        val arguments = function.typeArguments
        val isAnyResult = arguments.lastOrNull()?.dottedName == KOTLIN_ANY
        val isSuspendResult = arguments.getOrNull(arguments.size - 2)?.dottedName == KOTLIN_CONTINUATION
        return if (isAnyResult && !isSuspendResult) dropLast(1) + Scala3TypeRef.ANY else this
    }

    private fun List<Scala3TypeRef>.resultArgument(function: KTypeRef): Scala3TypeRef =
        withAnyResult(function).resultArgument()

    private val KOTLIN_ANY: NonEmptyString = NES("kotlin.Any")

    private val KOTLIN_CONTINUATION: NonEmptyString = NES("kotlin.coroutines.Continuation")

    /** The result slot of a function type; a star projection in every slot (`KFunction1<*, *>`) leaves no arguments. */
    private fun List<Scala3TypeRef>.resultArgument(): Scala3TypeRef = lastOrNull() ?: Scala3TypeRef.ANY_REF_WILDCARD

    /** Matches `kotlin.reflect.KFunctionN`: `KFunction0`, `KFunction1`, ... `KFunction22`. */
    private val KOTLIN_REFLECT_FUNCTION_TYPE_NAME: Regex = Regex("^KFunction[0-9]+$")

    /**
     * True for Kotlin's source-level `kotlin.reflect.KFunctionN`. Like `kotlin.FunctionN`, no `.class` exists
     * for any arity: kotlinc erases every arity to the single `kotlin.reflect.KFunction<R>`.
     */
    private fun KTypeRef.isKotlinReflectFunctionType(): Boolean =
        packageName == NES("kotlin.reflect") && KOTLIN_REFLECT_FUNCTION_TYPE_NAME.matches(simpleName)

    /**
     * Builds the owner-qualified [Scala3TypeRef] for a nested-class dotted simple name, e.g.
     * `("arrow.core", "Either.Left")` -> `Scala3TypeRef("", Name("Left"), owner = Scala3TypeRef("arrow.core",
     * "Either"))`. The owner chain mirrors the dot chain left to right, carrying [packageName] on the
     * OUTERMOST owner only — every deeper owner is itself owner-qualified, per [Scala3TypeRef]'s own
     * invariant that an owner-qualified ref carries an empty [Scala3TypeRef.packageName]. A single-segment
     * name (no dot) degrades to the ordinary top-level [Scala3TypeRef] shape, so callers do not need to
     * branch on nestedness themselves.
     */
    internal fun ownerQualified(
        packageName: NonEmptyString?,
        dottedSimpleName: NonEmptyString,
        typeArguments: List<Scala3TypeRef> = [],
    ): Scala3TypeRef {
        val segments = dottedSimpleName.split('.')
        return if (segments.size == 1) {
            Scala3TypeRef.inPackage(packageName, dottedSimpleName, typeArguments)
        } else {
            val owner = (0 until segments.size - 1).fold(null) { owner: Scala3TypeRef?, i ->
                if (owner == null) {
                    Scala3TypeRef.inPackage(packageName, NES(segments[i]))
                } else {
                    Scala3TypeRef(null, NES(segments[i]), owner = owner)
                }
            }
            Scala3TypeRef(null, NES(segments.last()), typeArguments = typeArguments, owner = owner)
        }
    }

    internal data class UnrepresentableInfo(val construct: UnsupportedConstruct, val reason: String)

    /**
     * Why `ref` cannot be represented, and the [UnsupportedConstruct] category it is refused under, or null
     * when it can be represented.
     *
     * [UnrepresentableInfo.reason] is used verbatim as part of a `MappedModule.diagnostics` line.
     *
     * An ordinary applied type (`Box<String>`) is representable — `Scala3TreePickler.appliedType()` emits
     * `APPLIEDtpt`, matching the measured signature-position shape. Higher-kinded references cannot occur:
     * `KTypeRef` rejects a type-parameter reference that carries type arguments.
     *
     * An ORDINARY dotted nested-class reference (`Either.Left`) is representable too — see
     * [ownerQualified]. Only a dot chain with a non-identifier segment stays refused.
     */
    internal fun unrepresentableInfo(
        ref: KTypeRef,
        genericValueClassBridged: Boolean = false,
        direct: Boolean = true,
    ): UnrepresentableInfo? = unrepresentableInfoOf(Position(ref, direct, genericValueClassBridged))

    // `Position.direct` is true for the reference a declaration site itself carries and false for any type
    // argument nested inside it. `genericValueClassBridged` is true only for a site whose generic value class is
    // bridged at runtime (a function parameter, return or receiver, or a read-only property).
    private data class Position(
        val ref: KTypeRef,
        val direct: Boolean,
        val genericValueClassBridged: Boolean
    )

    private val unrepresentableInfoOf =
        DeepRecursiveFunction<Position, UnrepresentableInfo?> { (ref, direct, bridged) ->
            when {
                // A generic value class (other than kotlin.Result) in a direct declaration position erases to its
                // own unboxed underlying under a mangled host name; unless the site bridges it, only the boxed
                // type-argument position is representable.
                direct && !bridged && ref.isValueClass && ref.dottedName != KOTLIN_RESULT_DOTTED_NAME &&
                    ref.typeArguments.isNotEmpty() ->
                    UnrepresentableInfo(
                        UnsupportedConstruct.VALUE_CLASS,
                        "${ref.dottedName} is a @JvmInline value class declaring its own type parameter(s); its " +
                            "direct parameter, return, receiver and property positions are not yet representable " +
                            "(only construction, member access and use as a type argument are)",
                    )

                '.' in ref.simpleName && !isPlainDotChain(ref.simpleName) ->
                    UnrepresentableInfo(
                        UnsupportedConstruct.NESTED_TYPE_REFERENCE,
                        "nested-class reference ${ref.dottedName} has a non-identifier path segment and is not representable",
                    )

                // A type argument is itself a type reference and is subject to every rule above. Checked after
                // every rule above so an existing reason always wins: an abbreviation's own type arguments (e.g. an
                // alias to a generic value class) are checked last.
                else -> ref.typeArguments.firstNotNullOfOrNull {
                    callRecursive(Position(it, direct = false, genericValueClassBridged = false))
                }
                    ?: ref.abbreviation
                        ?.typeArguments
                        ?.firstNotNullOfOrNull {
                            callRecursive(Position(it, direct = false, genericValueClassBridged = false))
                        }
            }
        }

    internal fun unrepresentableReason(ref: KTypeRef): String? = unrepresentableInfo(ref)?.reason

    internal fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? = unrepresentableInfo(ref)?.construct

    /**
     * The mapped root [Scala3TypeRef] when [ref] is a table-stakes `@JvmInline value class` usable at a
     * DIRECT parameter/return position, else null (caller falls through to [unrepresentableReason]).
     *
     * MEASURED (real kotlinc): a direct non-nullable position erases to the root underlying's type
     * whenever that underlying is itself representable -- true regardless of reference type, interface
     * implementation, or nesting depth, since kotlinc's mangled host always takes the raw underlying. A
     * NULLABLE value class erases the same way only when its root underlying is a JVM REFERENCE type
     * (which already carries null natively) -- a PRIMITIVE underlying needs real boxing when nullable and
     * stays excluded (see [NULLABLE_PRIMITIVE_BOXES]).
     *
     * Deliberately NOT a branch inside [toScala3]: the erasure is position-scoped, applied only at
     * `KotlinToScala3Mapper.mapFunction`'s return-type/value-parameter/extension-receiver sites -- a
     * `List<Meters>` or a primitive-underlying `Meters?` falls through to class-derivation representability
     * instead.
     */
    internal fun tableStakesValueClassUnderlying(ref: KTypeRef): Scala3TypeRef? = nullable {
        // kotlin.Result stays refused unconditionally (see unrepresentableReason's own KDoc) -- its
        // underlying (Any?) would otherwise pass the general representability check below and erase
        // silently, bypassing its dedicated, explicitly-named diagnostic.
        assume(ref.isValueClass && ref.dottedName != KOTLIN_RESULT_DOTTED_NAME)

        // A value class declaring its OWN type parameter(s) is never table-stakes-erasable -- its
        // underlying is declared in terms of that class's own (unsubstituted) type parameter, not the
        // caller's applied argument, so walking to it here would leak a bare type-parameter reference the
        // caller never declared. Refused at the class level instead (unrepresentableReason). Regression
        // guard: generalizing the underlying check below to "any representable type" made a bare `List<T>`
        // underlying representable on its own terms, so this guard is now load-bearing, not incidental.
        assume(ref.typeArguments.isEmpty())

        // kotlinc flattens every level of a nested chain to the root's JVM type, interfaces or not.
        val chain = generateSequence(ref) { it.valueClassUnderlying?.takeIf { u -> u.isValueClass } }.toList()
        if (chain.size > 1) {
            for ((val typeArguments) in chain) {
                assume(typeArguments.isEmpty())
            }
        }
        val underlying = chain.last().valueClassUnderlying.nn()
        assume(!underlying.isValueClass)
        assume(unrepresentableReason(underlying) == null)

        // A nullable ref only erases here when its root underlying is a REFERENCE type -- a PRIMITIVE
        // underlying needs real boxing when nullable (falls through to class-derivation instead, see KDoc).
        assume(!ref.isNullable || underlying.dottedName !in NULLABLE_PRIMITIVE_BOXES)

        underlying.toScala3In([]) // value-class underlyings are never declared in a companion
    }

    /**
     * True when the root underlying type of the value class [ref] is a JVM primitive. A suspend function
     * returning such a value class always delivers the box; over a reference type the immediate result is
     * the bare underlying value while a resumed result is the box.
     */
    internal fun valueClassHasPrimitiveRoot(ref: KTypeRef): Boolean {
        val root = generateSequence(ref) { it.valueClassUnderlying }.last()
        return root.dottedName in NULLABLE_PRIMITIVE_BOXES
    }

    /**
     * Translates [this@toScala3]. Nullability is dropped; see the class KDoc. Type arguments are mapped
     * RECURSIVELY — including through the [BUILTINS] table, whose entries carry no type arguments
     * themselves and must have the mapped arguments re-attached (`it.withTypeArguments(mappedArguments)`),
     * so e.g. `kotlin.collections.List<String>` does not lose its argument just because its head is
     * table-mapped.
     *
     * [BUILTINS] is checked BEFORE the generic dotted-simple-name/[ownerQualified] path: a few keys
     * (`kotlin.collections.Map.Entry`, ...) are themselves nested classifiers, so a dotted name CAN be a
     * [BUILTINS] key. Anything dotted that misses the table still falls through to [ownerQualified] below.
     */
    public fun KTypeRef.toScala3In(hosted: Set<NonEmptyString>): Scala3TypeRef {
        // Checked once for the whole tree: the check itself recurses into every type argument. A generic value
        // class at the root is accepted here because the sites that bridge it run their own refusal first.
        val reason = unrepresentableInfo(this, genericValueClassBridged = true)?.reason
        require(reason == null) { reason.orEmpty() }
        return typeMapper(hosted)(this)
    }

    private fun typeMapper(hosted: Set<NonEmptyString>) = TypeMapper(hosted).function

    private class TypeMapper(private val hosted: Set<NonEmptyString>) {
        val function = DeepRecursiveFunction<KTypeRef, Scala3TypeRef> { ref ->
            // A use site written through a platform-class alias (abbreviation != null) maps to the ALIAS name,
            // carrying the expansion (this ref, minus its own abbreviation) as aliasExpansion -- every erasure
            // function routes through that expansion, never this alias-named ref's own name. Checked first so
            // the existing body below runs completely unchanged when abbreviation is null.
            val abbrev = ref.abbreviation
            if (abbrev != null) {
                return@DeepRecursiveFunction Scala3TypeRef(
                    packageName = abbrev.packageName,
                    simpleName = abbrev.simpleName,
                    typeArguments = abbrev.typeArguments.map { callRecursive(it) },
                    aliasExpansion = callRecursive(ref.copy(abbreviation = null)),
                    aliasModule = $$"$${abbrev.facadeBaseName}$package",
                )
            }
            // A use-site `in` projection (`Column<in S>`, Java `? super S`) is `? >: S`; left invariant, a call with an `Int`
            // column cannot meet `S <: T`, `T <: Comparable<T>`, since scalac's `Int` is not a `Comparable`.
            // An `out` projection is `? <: S` alike. An array keeps its element type, on which its erasure depends.
            val isArray = ref.dottedName == GENERIC_ARRAY
            val mappedArguments = ref.typeArguments.map { argument ->
                val mapped = callRecursive(argument)
                when {
                    argument.useSiteVariance == KVariance.IN ->
                        Scala3TypeRef.BoundedWildcard(upperBound = Scala3TypeRef.ANY, lowerBound = mapped)

                    argument.useSiteVariance == KVariance.OUT && !isArray -> Scala3TypeRef.BoundedWildcard(mapped)

                    else -> mapped
                }
            }
            // A nullable Kotlin primitive (Int?, Boolean?, ...) boxes to a real, distinct java.lang.* class --
            // checked BEFORE the ordinary BUILTINS lookup so the ordinary (non-nullable) path below is
            // completely unchanged. The SAME table is reused for a non-nullable RETURN position that overrides
            // a generic supertype's own bare type parameter, bound here to a primitive -- real kotlinc's
            // specialized override is ALWAYS boxed there too (`Integer of()`, never `int of()`); the two
            // triggers never disagree where they could both apply, so a plain `||` is enough.
            val nullableBox = ifOrNull(ref.isNullable || ref.overridesPrimitiveGenericSupertypeMember) {
                NULLABLE_PRIMITIVE_BOXES[ref.dottedName]
            } ?: NULLABLE_UNIT.takeIf { ref.isNullable && ref.dottedName == UNIT_NAME }
            val builtin = BUILTINS[ref.dottedName]
            // One of Kotlin's 8 JVM-primitive-array types -> scala.Array[<element>], via the already-proven
            // Scala3TypeRef.array factory. Kept a SEPARATE lookup, not a BUILTINS row: the array target
            // already carries its element as its own single type argument (see PRIMITIVE_ARRAY_ELEMENTS).
            val primitiveArrayElement = PRIMITIVE_ARRAY_ELEMENTS[ref.dottedName]
            when {
                // A type-parameter ref reaching here has already been proven argument-free by unrepresentableReason.
                ref.isTypeParameterRef -> Scala3TypeRef.typeParam(ref.simpleName)

                ref.isStarProjection -> Scala3TypeRef.ANY_REF_WILDCARD

                // Checked BEFORE the generic dotted-simpleName/ownerQualified branch below: a handful of
                // BUILTINS keys (kotlin.collections.Map.Entry, ...) are themselves nested classifiers, and must
                // resolve to their real java.util-owner-chain target rather than fall through to a fabricated
                // kotlin.collections.Map.Entry reference with no real .class file.
                nullableBox != null -> nullableBox.withTypeArguments(mappedArguments)

                // `Nothing?` holds exactly `null`, which is `scala.Null`; `scala.Nothing` has no value to assign.
                ref.isNullable && ref.dottedName == NOTHING_NAME -> Scala3TypeRef.NULL

                builtin != null -> builtin.withTypeArguments(mappedArguments)

                // A use of a Kotlin object as a type is the singleton type `X.type`. The branches above already took
                // `Unit` and `Nothing` (both Kotlin objects) through the builtin table, so they never reach here; a
                // nullable object keeps the ordinary reference, since `X.type` has no null value to carry.
                ref.isObject && !ref.isNullable ->
                    Scala3TypeRef.ModuleSingleton(ownerQualified(ref.packageName, hostedSimpleName(ref, hosted)))

                '.' in ref.simpleName -> ownerQualified(ref.packageName, hostedSimpleName(ref, hosted), mappedArguments)

                // Above the numbered range only the result type argument survives, as for KFunction below.
                ref.isKotlinFunctionType && ref.isFunctionAboveNumberedRange() -> Scala3TypeRef(
                    packageName = KOTLIN_REAL_FUNCTION_PACKAGE,
                    simpleName = KOTLIN_VARARG_FUNCTION_NAME,
                    typeArguments = [mappedArguments.resultArgument(ref)],
                )

                // kotlin.FunctionN -> the REAL kotlin.jvm.functions.FunctionN -- see isKotlinFunctionType.
                ref.isKotlinFunctionType -> Scala3TypeRef(
                    packageName = KOTLIN_REAL_FUNCTION_PACKAGE,
                    simpleName = ref.simpleName,
                    typeArguments = mappedArguments.withAnyResult(ref),
                )

                // KFunction<R> has exactly one type parameter, so only the return-type argument survives.
                ref.isKotlinReflectFunctionType() -> Scala3TypeRef(
                    packageName = NES("kotlin.reflect"),
                    simpleName = NES("KFunction"),
                    typeArguments = [mappedArguments.resultArgument()],
                )

                primitiveArrayElement != null -> Scala3TypeRef.array(primitiveArrayElement)

                // Generic kotlin.Array<T> -> scala.Array[T], element mapped recursively.
                ref.dottedName == GENERIC_ARRAY -> {
                    check(mappedArguments.size == 1) {
                        "kotlin.Array must carry exactly one type argument; got ${mappedArguments.size}"
                    }
                    // `Array<Int>` is `Integer[]` on the JVM while `Array[Int]` erases to `int[]`: a primitive-backed
                    // element stays boxed so the pickled signature is the one kotlinc compiled.
                    val boxedElement = NULLABLE_PRIMITIVE_BOXES[ref.typeArguments.single().dottedName]
                    Scala3TypeRef.array(boxedElement ?: mappedArguments.single())
                }

                else -> Scala3TypeRef.inPackage(ref.packageName, ref.simpleName, mappedArguments)
            }
        }
    }
}
