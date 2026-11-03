@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.BUILTINS
import dev.kettle.mapper.Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES
import dev.kettle.mapper.Scala3TypeMapping.PRIMITIVE_ARRAY_ELEMENTS
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import dev.kettle.util.assume
import dev.kettle.util.nn
import dev.kettle.util.nullable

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
object Scala3TypeMapping {
    /**
     * Kotlin builtins that must NOT map identity. `kotlin.Any -> java.lang.Object` because every measured
     * Scala 3 class parent is `java.lang.Object`; `kotlin.String -> java.lang.String` because Scala's
     * `String` is a `Predef` alias for exactly that.
     *
     * The `kotlin.collections.*` rows are the SAME shape of bug `kotlin.FunctionN` had:
     * `kotlin.collections.List` is a Kotlin-compiler-only SOURCE-level view — Kotlin's official Java-interop
     * "mapped types" table erases it (read-only and mutable alike) to the REAL `java.util.List` at the JVM
     * level, with no `kotlin.collections.List` class file anywhere. Found by building
     * `examples/arrow-showcase`'s own `mapAll(xs: List<Int>, f: (Int) -> Int): List<Int>`: once the function
     * type parameter stopped being refused, the SAME function's `List<Int>` parameter surfaced this second,
     * previously-hidden mismatch (`RuntimeBackingSpec` expected `Lkotlin/collections/List;`, kotlinc's real
     * compiled descriptor said `Ljava/util/List;`) — proof this was a real, live gap, not a hypothetical one.
     */
    private val javaLangPkg = Name("java.lang")

    private val BUILTINS: Map<Name, Scala3TypeRef> = mapOf(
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
        "kotlin.Comparable" to Scala3TypeRef(javaLangPkg, Name("Comparable")),
        "kotlin.Enum" to Scala3TypeRef(javaLangPkg, Name("Enum")),
        "kotlin.Throwable" to Scala3TypeRef(javaLangPkg, Name("Throwable")),
        "kotlin.Cloneable" to Scala3TypeRef(javaLangPkg, Name("Cloneable")),
        "kotlin.Number" to Scala3TypeRef(javaLangPkg, Name("Number")),
        "kotlin.Annotation" to Scala3TypeRef(Name("java.lang.annotation"), Name("Annotation")),
        "kotlin.collections.Iterable" to Scala3TypeRef(javaLangPkg, Name("Iterable")),
        "kotlin.collections.MutableIterable" to Scala3TypeRef(javaLangPkg, Name("Iterable")),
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
        "kotlin.collections.Map.Entry" to Scala3TypeRef(null, Name("Entry"), owner = Scala3TypeRef.MAP),
        "kotlin.collections.MutableMap.MutableEntry" to
            Scala3TypeRef(null, Name("Entry"), owner = Scala3TypeRef.MAP),
    ).mapKeys { Name(it.key) }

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
    private val NULLABLE_PRIMITIVE_BOXES: Map<Name, Scala3TypeRef> = mapOf(
        "kotlin.Int" to Scala3TypeRef.INTEGER,
        "kotlin.Long" to Scala3TypeRef(javaLangPkg, Name("Long")),
        "kotlin.Short" to Scala3TypeRef(javaLangPkg, Name("Short")),
        "kotlin.Byte" to Scala3TypeRef(javaLangPkg, Name("Byte")),
        "kotlin.Boolean" to Scala3TypeRef.BOOLEAN_BOXED,
        "kotlin.Char" to Scala3TypeRef.CHARACTER,
        "kotlin.Float" to Scala3TypeRef(javaLangPkg, Name("Float")),
        "kotlin.Double" to Scala3TypeRef(javaLangPkg, Name("Double")),
    ).mapKeys { Name(it.key) }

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
    private val PRIMITIVE_ARRAY_ELEMENTS: Map<Name, Scala3TypeRef> = mapOf(
        "kotlin.ByteArray" to Scala3TypeRef.BYTE,
        "kotlin.IntArray" to Scala3TypeRef.INT,
        "kotlin.LongArray" to Scala3TypeRef.LONG,
        "kotlin.ShortArray" to Scala3TypeRef.SHORT,
        "kotlin.FloatArray" to Scala3TypeRef.FLOAT,
        "kotlin.DoubleArray" to Scala3TypeRef.DOUBLE,
        "kotlin.CharArray" to Scala3TypeRef.CHAR,
        "kotlin.BooleanArray" to Scala3TypeRef.BOOLEAN,
    ).mapKeys { Name(it.key) }

    /**
     * Generic `kotlin.Array<T>`'s dotted name. Unlike [PRIMITIVE_ARRAY_ELEMENTS], its Scala target's
     * element is computed by mapping [KTypeRef.typeArguments]`.single()` recursively, not looked up in a
     * fixed table -- see [KTypeRef.toScala3]'s own `GENERIC_ARRAY` branch.
     */
    private val GENERIC_ARRAY: Name = Name("kotlin.Array")

    /** Exposed for the test that pins every row of the table. */
    internal val builtinNames: Set<Name> get() = BUILTINS.keys

    /** Exposed for the test that pins every row of the primitive-array table. */
    internal val primitiveArrayNames: Set<Name> get() = PRIMITIVE_ARRAY_ELEMENTS.keys

    /**
     * A plain Kotlin/Scala identifier segment. Shared with `KotlinToScala3Mapper`'s own declaration-name
     * check so both files refuse the SAME shape of non-identifier text — a nested-class dot chain's own
     * segments are checked against this too.
     */
    internal val PLAIN_IDENTIFIER: Regex = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    /** True when every dot-separated segment of [dottedSimpleName] is a [PLAIN_IDENTIFIER]. */
    private fun isPlainDotChain(dottedSimpleName: Name): Boolean =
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
    internal fun KTypeRef.isKotlinFunctionType(): Boolean =
        packageName == Name("kotlin") && KOTLIN_FUNCTION_TYPE_NAME.matches(simpleName)

    /** The real, `.class`-backed package [isKotlinFunctionType] renames a Kotlin function type reference into. */
    private val KOTLIN_REAL_FUNCTION_PACKAGE: Name = Name("kotlin.jvm.functions")

    /** Matches `kotlin.reflect.KFunctionN`: `KFunction0`, `KFunction1`, ... `KFunction22`. */
    private val KOTLIN_REFLECT_FUNCTION_TYPE_NAME: Regex = Regex("^KFunction[0-9]+$")

    /**
     * True for Kotlin's source-level `kotlin.reflect.KFunctionN`. Like `kotlin.FunctionN`, no `.class` exists
     * for any arity: kotlinc erases every arity to the single `kotlin.reflect.KFunction<R>`.
     */
    private fun KTypeRef.isKotlinReflectFunctionType(): Boolean =
        packageName == Name("kotlin.reflect") && KOTLIN_REFLECT_FUNCTION_TYPE_NAME.matches(simpleName)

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
        packageName: Name?,
        dottedSimpleName: Name,
        typeArguments: List<Scala3TypeRef> = [],
    ): Scala3TypeRef {
        val segments = dottedSimpleName.split('.')
        return if (segments.size == 1) {
            Scala3TypeRef(packageName, dottedSimpleName, typeArguments = typeArguments)
        } else {
            val owner = (0 until segments.size - 1).fold(null) { owner: Scala3TypeRef?, i ->
                Scala3TypeRef(ifOrNull(i == 0) { packageName }, Name(segments[i]), owner = owner)
            }
            Scala3TypeRef(null, Name(segments.last()), typeArguments = typeArguments, owner = owner)
        }
    }

    /**
     * The [UnsupportedConstruct] category [ref] (or one of its type arguments) would be refused under, or
     * null when it is representable. Mirrors [unrepresentableReason]'s branches exactly (see its KDoc for
     * why); callers refuse via `unrepresentableReason(ref)?.let { refuse(unrepresentableConstruct(ref)!!, ..., it) }`.
     */
    val unrepresentableConstruct = DeepRecursiveFunction<KTypeRef, UnsupportedConstruct?> { ref ->
        when {
            // Value class declaring its own type parameter(s); kotlin.Result is exempt.
            ref.isValueClass && ref.dottedName != Name("kotlin.Result") && ref.typeArguments.isNotEmpty() -> {
                UnsupportedConstruct.VALUE_CLASS
            }

            // Higher-kinded: an applied type-parameter reference such as `F<A>`.
            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> {
                UnsupportedConstruct.HIGHER_KINDED_TYPE
            }

            // kotlin.Array<T> must carry exactly one type argument to map to scala.Array[T].
            ref.dottedName == GENERIC_ARRAY && ref.typeArguments.size != 1 -> {
                UnsupportedConstruct.APPLIED_GENERIC_TYPE
            }

            // Dot chain with a non-identifier segment (an ordinary nested-class reference is representable).
            '.' in ref.simpleName && !isPlainDotChain(ref.simpleName) -> {
                UnsupportedConstruct.NESTED_TYPE_REFERENCE
            }

            // Recurse into type arguments, then the abbreviation's own type arguments.
            else -> {
                ref.typeArguments.firstNotNullOfOrNull { callRecursive(it) }
                    ?: ref.abbreviation
                        ?.typeArguments
                        .orEmpty()
                        .firstNotNullOfOrNull { callRecursive(it) }
            }
        }
    }

    /**
     * Why [ref] cannot be represented in v1, or null when it can.
     *
     * The returned text is used verbatim as part of a `MappedModule.diagnostics` line. Kept, delegating to
     * [unrepresentableConstruct], so nothing else has to change.
     *
     * An ordinary applied type (`Box<String>`) is representable — `Scala3TreePickler.appliedType()` emits
     * `APPLIEDtpt`, matching the measured signature-position shape. Only a HIGHER-KINDED reference (an
     * applied type-parameter reference such as `F<A>`) has no measured TASTY form and stays refused,
     * matching `Scala3TreePickler.requireSupportedReference`'s exact boundary.
     *
     * An ORDINARY dotted nested-class reference (`Either.Left`) is representable too — see
     * [ownerQualified]. Only a dot chain with a non-identifier segment stays refused.
     */
    val unrepresentableReason = DeepRecursiveFunction<KTypeRef, String?> { ref ->
        when {
            // Only a value class declaring its own type parameter(s) stays refused; kotlin.Result is exempt.
            ref.isValueClass && ref.dottedName != Name("kotlin.Result") && ref.typeArguments.isNotEmpty() -> {
                "${ref.dottedName} is a @JvmInline value class declaring its own type parameter(s); its " +
                    "box/unbox ABI is not yet representable"
            }

            // Higher-kinded: an APPLIED TYPE-PARAMETER reference such as `F<A>`. Scala3TreePickler's
            // requireSupportedReference throws on exactly this shape and no measured TASTY form exists.
            // Ordinary applied types (`Box<String>`) ARE representable -- the signature-position APPLIEDtpt
            // shape is measured and the pickler has emitted it since v1.0.
            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> {
                "higher-kinded type ${ref.dottedName} is not representable; an applied type-parameter " +
                    "reference has no measured TASTY form"
            }

            ref.dottedName == GENERIC_ARRAY && ref.typeArguments.size != 1 -> {
                "kotlin.Array must carry exactly one type argument to map to scala.Array; got " +
                    "${ref.typeArguments.size}"
            }

            '.' in ref.simpleName && !isPlainDotChain(ref.simpleName) -> {
                "nested-class reference ${ref.dottedName} has a non-identifier path segment and is not representable"
            }

            // A type argument is itself a type reference and is subject to every rule above. Checked after
            // every rule above so an existing reason always wins: an abbreviation's own type arguments (e.g. an
            // alias to a generic value class) are checked last.
            else -> {
                ref.typeArguments.firstNotNullOfOrNull { callRecursive(it) }
                    ?: ref.abbreviation
                        ?.typeArguments
                        .orEmpty()
                        .firstNotNullOfOrNull { callRecursive(it) }
            }
        }
    }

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
    fun tableStakesValueClassUnderlying(ref: KTypeRef): Scala3TypeRef? = nullable {
        // kotlin.Result stays refused unconditionally (see unrepresentableReason's own KDoc) -- its
        // underlying (Any?) would otherwise pass the general representability check below and erase
        // silently, bypassing its dedicated, explicitly-named diagnostic.
        assume(ref.isValueClass && ref.dottedName != Name("kotlin.Result"))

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
            for ((_, _, typeArguments) in chain) {
                assume(typeArguments.isEmpty())
            }
        }
        val underlying = chain.last().valueClassUnderlying.nn()
        assume(!underlying.isValueClass)
        assume(unrepresentableReason(underlying) == null)

        // A nullable ref only erases here when its root underlying is a REFERENCE type -- a PRIMITIVE
        // underlying needs real boxing when nullable (falls through to class-derivation instead, see KDoc).
        assume(!ref.isNullable || underlying.dottedName !in NULLABLE_PRIMITIVE_BOXES)

        underlying.toScala3() // reuses toScala3; underlying is a proven-representable type
    }

    /**
     * Translates [this@toScala3]. Nullability is dropped; see the class KDoc. Type arguments are mapped
     * RECURSIVELY — including through the [BUILTINS] table, whose entries carry no type arguments
     * themselves and must have the mapped arguments re-attached (`it.copy(typeArguments = mappedArguments)`),
     * so e.g. `kotlin.collections.List<String>` does not lose its argument just because its head is
     * table-mapped.
     *
     * [BUILTINS] is checked BEFORE the generic dotted-simple-name/[ownerQualified] path: a few keys
     * (`kotlin.collections.Map.Entry`, ...) are themselves nested classifiers, so a dotted name CAN be a
     * [BUILTINS] key. Anything dotted that misses the table still falls through to [ownerQualified] below.
     */
    fun KTypeRef.toScala3(): Scala3TypeRef {
        val reason = unrepresentableReason(this)
        require(reason == null) { reason.orEmpty() }
        // A use site written through a platform-class alias (abbreviation != null) maps to the ALIAS name,
        // carrying the expansion (this ref, minus its own abbreviation) as aliasExpansion -- every erasure
        // function routes through that expansion, never this alias-named ref's own name. Checked first so
        // the existing body below runs completely unchanged when abbreviation is null.
        val abbrev = abbreviation
        if (abbrev != null) {
            return Scala3TypeRef(
                packageName = abbrev.packageName,
                simpleName = abbrev.simpleName,
                typeArguments = abbrev.typeArguments.map { it.toScala3() },
                aliasExpansion = copy(abbreviation = null).toScala3(),
                aliasModule = $$"$${abbrev.facadeBaseName}$package",
            )
        }
        val mappedArguments = typeArguments.map { it.toScala3() }
        // A nullable Kotlin primitive (Int?, Boolean?, ...) boxes to a real, distinct java.lang.* class --
        // checked BEFORE the ordinary BUILTINS lookup so the ordinary (non-nullable) path below is
        // completely unchanged. The SAME table is reused for a non-nullable RETURN position that overrides
        // a generic supertype's own bare type parameter, bound here to a primitive -- real kotlinc's
        // specialized override is ALWAYS boxed there too (`Integer of()`, never `int of()`); the two
        // triggers never disagree where they could both apply, so a plain `||` is enough.
        val nullableBox = ifOrNull(isNullable || overridesPrimitiveGenericSupertypeMember) {
            NULLABLE_PRIMITIVE_BOXES[dottedName]
        }
        val builtin = BUILTINS[dottedName]
        // One of Kotlin's 8 JVM-primitive-array types -> scala.Array[<element>], via the already-proven
        // Scala3TypeRef.array factory. Kept a SEPARATE lookup, not a BUILTINS row: the array target
        // already carries its element as its own single type argument (see PRIMITIVE_ARRAY_ELEMENTS).
        val primitiveArrayElement = PRIMITIVE_ARRAY_ELEMENTS[dottedName]
        return when {
            // A type-parameter ref reaching here has already been proven argument-free by unrepresentableReason.
            isTypeParameterRef -> Scala3TypeRef.typeParam(simpleName)

            // Checked BEFORE the generic dotted-simpleName/ownerQualified branch below: a handful of
            // BUILTINS keys (kotlin.collections.Map.Entry, ...) are themselves nested classifiers, and must
            // resolve to their real java.util-owner-chain target rather than fall through to a fabricated
            // kotlin.collections.Map.Entry reference with no real .class file.
            nullableBox != null -> nullableBox.copy(typeArguments = mappedArguments)

            builtin != null -> builtin.copy(typeArguments = mappedArguments)

            '.' in simpleName -> ownerQualified(packageName, simpleName, mappedArguments)

            // kotlin.FunctionN -> the REAL kotlin.jvm.functions.FunctionN -- see isKotlinFunctionType.
            isKotlinFunctionType() -> Scala3TypeRef(
                packageName = KOTLIN_REAL_FUNCTION_PACKAGE,
                simpleName = simpleName,
                typeArguments = mappedArguments,
            )

            // KFunction<R> has exactly one type parameter, so only the return-type argument survives.
            isKotlinReflectFunctionType() -> Scala3TypeRef(
                packageName = Name("kotlin.reflect"),
                simpleName = Name("KFunction"),
                typeArguments = [mappedArguments.last()],
            )

            primitiveArrayElement != null -> Scala3TypeRef.array(primitiveArrayElement)

            // Generic kotlin.Array<T> -> scala.Array[T], element mapped recursively. `single()` is safe:
            // unrepresentableReason already refuses every non-arity-1 shape before toScala3 can be reached
            // (see the `require` at the top of this function).
            dottedName == GENERIC_ARRAY -> Scala3TypeRef.array(mappedArguments.single())

            else -> Scala3TypeRef(
                packageName = packageName,
                simpleName = simpleName,
                typeArguments = mappedArguments,
            )
        }
    }
}
