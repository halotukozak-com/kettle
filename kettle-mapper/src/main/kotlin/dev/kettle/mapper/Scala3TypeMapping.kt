package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.BUILTINS
import dev.kettle.mapper.Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES
import dev.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.assume
import dev.kettle.util.nn
import dev.kettle.util.nullable

/**
 * Translates a Kotlin type reference into the Scala 3 reference Kettle will pickle.
 *
 * Two jobs, deliberately separated:
 *  - [toScala3] performs the translation, assuming the reference is representable
 *  - [unrepresentableReason] decides whether it is, returning the diagnostic text when it is not
 *
 * Callers MUST consult [unrepresentableReason] first; [toScala3] throws on an unrepresentable reference so
 * a missing check surfaces as a loud failure rather than as TASTY that lies about a type.
 *
 * Representability is bounded by `Scala3TreePickler`, not by taste:
 *  - an ORDINARY applied type (`Box<String>`, `List<Int>`) IS representable — `Scala3TreePickler.appliedType()`
 *    emits it as `APPLIEDtpt`, and [toScala3] maps its type arguments RECURSIVELY rather than dropping them
 *  - a HIGHER-KINDED reference — an applied TYPE-PARAMETER reference such as `F<A>` — is NOT representable;
 *    `Scala3TreePickler.requireSupportedReference` throws on exactly that shape and no measured TASTY form
 *    exists for it
 *  - a nested-class dotted simple name (`Outer.Inner`, `IrModuleExtractor`'s rendering of
 *    `ClassId.relativeClassName` for a class nested inside another class's body) IS representable: it maps
 *    via [ownerQualified] to an owner-qualified [Scala3TypeRef] whose owner chain mirrors the dot chain,
 *    reusing the already-proven `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>` shape
 *    `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef` write for `Mirror.Product`. The owner denotes
 *    the outer class's COMPANION OBJECT, which is why that existing OBJECTCLASS-qualifier shape is the
 *    right one and no separate "is the owner an object" discriminator is ever needed. The ONE remaining
 *    refusal is a dot chain with a segment that is not a plain identifier — [PLAIN_IDENTIFIER], shared with
 *    `KotlinToScala3Mapper`'s own name check.
 *
 * Nullability is DISCARDED for REFERENCE types: `String?` becomes plain `String`, `Foo?` becomes plain
 * `Foo`. This is a deliberate design choice, not an oversight: Scala 3's DEFAULT compilation mode (no
 * `-Yexplicit-nulls`, an experimental opt-in flag essentially no real project enables) does not track
 * nullability in its type system at all — `null` is assignable to any reference type regardless of what the
 * Kotlin source declared, and Kotlin's OWN compiled null-check intrinsics (`Intrinsics.checkNotNullParameter`)
 * still enforce non-null parameters at the call boundary independent of anything Scala's type checker does or
 * does not track. Emitting a literal `T | Null` union unconditionally would make the ordinary
 * (non-explicit-nulls) caller strictly worse off for no benefit — see `NullableTypeAcceptanceTest`.
 *
 * Nullability is NOT discarded for Kotlin's 8 JVM-primitive-backed builtins (`Int`, `Long`, `Short`, `Byte`,
 * `Boolean`, `Char`, `Float`, `Double`) — see [NULLABLE_PRIMITIVE_BOXES]. There, nullability changes the
 * REAL compiled JVM descriptor (a nullable `Int?` boxes to `java.lang.Integer`; a non-nullable `Int` stays
 * the primitive `int`), so discarding it would pickle a TASTY signature the real compiled method does not
 * have — a correctness bug, not a style choice, unlike the reference-type case above.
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
    private val BUILTINS: Map<String, Scala3TypeRef> = mapOf(
        "kotlin.Any" to Scala3TypeRef.OBJECT,
        "kotlin.Unit" to Scala3TypeRef.UNIT,
        "kotlin.Nothing" to Scala3TypeRef.NOTHING,
        "kotlin.Int" to Scala3TypeRef("scala", "Int"),
        "kotlin.Long" to Scala3TypeRef("scala", "Long"),
        "kotlin.Short" to Scala3TypeRef("scala", "Short"),
        "kotlin.Byte" to Scala3TypeRef("scala", "Byte"),
        "kotlin.Boolean" to Scala3TypeRef("scala", "Boolean"),
        "kotlin.Char" to Scala3TypeRef("scala", "Char"),
        "kotlin.Float" to Scala3TypeRef("scala", "Float"),
        "kotlin.Double" to Scala3TypeRef("scala", "Double"),
        "kotlin.String" to Scala3TypeRef("java.lang", "String"),
        "kotlin.CharSequence" to Scala3TypeRef("java.lang", "CharSequence"),
        "kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable"),
        "kotlin.Enum" to Scala3TypeRef("java.lang", "Enum"),
        "kotlin.Throwable" to Scala3TypeRef("java.lang", "Throwable"),
        "kotlin.Cloneable" to Scala3TypeRef("java.lang", "Cloneable"),
        "kotlin.Number" to Scala3TypeRef("java.lang", "Number"),
        "kotlin.Annotation" to Scala3TypeRef("java.lang.annotation", "Annotation"),
        "kotlin.collections.Iterable" to Scala3TypeRef("java.lang", "Iterable"),
        "kotlin.collections.MutableIterable" to Scala3TypeRef("java.lang", "Iterable"),
        "kotlin.collections.Iterator" to Scala3TypeRef("java.util", "Iterator"),
        "kotlin.collections.MutableIterator" to Scala3TypeRef("java.util", "Iterator"),
        "kotlin.collections.Collection" to Scala3TypeRef("java.util", "Collection"),
        "kotlin.collections.MutableCollection" to Scala3TypeRef("java.util", "Collection"),
        "kotlin.collections.List" to Scala3TypeRef("java.util", "List"),
        "kotlin.collections.MutableList" to Scala3TypeRef("java.util", "List"),
        "kotlin.collections.Set" to Scala3TypeRef("java.util", "Set"),
        "kotlin.collections.MutableSet" to Scala3TypeRef("java.util", "Set"),
        "kotlin.collections.Map" to Scala3TypeRef("java.util", "Map"),
        "kotlin.collections.MutableMap" to Scala3TypeRef("java.util", "Map"),
        "kotlin.collections.ListIterator" to Scala3TypeRef("java.util", "ListIterator"),
        "kotlin.collections.MutableListIterator" to Scala3TypeRef("java.util", "ListIterator"),
        "kotlin.collections.Map.Entry" to Scala3TypeRef("", "Entry", owner = Scala3TypeRef("java.util", "Map")),
        "kotlin.collections.MutableMap.MutableEntry" to
            Scala3TypeRef("", "Entry", owner = Scala3TypeRef("java.util", "Map")),
    )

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
    private val NULLABLE_PRIMITIVE_BOXES: Map<String, Scala3TypeRef> = mapOf(
        "kotlin.Int" to Scala3TypeRef("java.lang", "Integer"),
        "kotlin.Long" to Scala3TypeRef("java.lang", "Long"),
        "kotlin.Short" to Scala3TypeRef("java.lang", "Short"),
        "kotlin.Byte" to Scala3TypeRef("java.lang", "Byte"),
        "kotlin.Boolean" to Scala3TypeRef("java.lang", "Boolean"),
        "kotlin.Char" to Scala3TypeRef("java.lang", "Character"),
        "kotlin.Float" to Scala3TypeRef("java.lang", "Float"),
        "kotlin.Double" to Scala3TypeRef("java.lang", "Double"),
    )

    /**
     * Kotlin's 8 JVM-primitive-array types (`ByteArray`, `IntArray`, `LongArray`, `ShortArray`,
     * `FloatArray`, `DoubleArray`, `CharArray`, `BooleanArray`) map to `scala.Array[<element>]`.
     *
     * WHY THIS TABLE EXISTS. Each is a Kotlin-compiler "magic" type with NO physical `.class` file on any
     * classpath — the same class of type `kettle-metadata-frontend`'s `MetadataTypeMapper`
     * `KOTLIN_BUILTIN_CLASSIFIERS` set already lists as known-unbacked builtins, and the same shape as
     * `kotlin.FunctionN` (see [isKotlinFunctionType]). Extraction reports `packageName="kotlin",
     * simpleName="ByteArray"` correctly; without an entry here [toScala3] fell through its generic tail and
     * pickled a `TYPEREF ByteArray -> TERMREFpkg kotlin` reference to a class real dotc cannot resolve
     * (`Cannot resolve reference to type kotlin.type.ByteArray`).
     *
     * THE OVERLOAD CONSEQUENCE (measured against real `okhttp3.RequestBody`). One unresolvable candidate makes
     * real dotc's OWN overload-completion machinery throw for the WHOLE `create` name — all 15 overloads, not
     * just the 7 taking `byte[]` — because dotc must complete every alternative's signature to rank them.
     * `unrepresentableReason` already returns `null` for `kotlin.ByteArray`, so the broken overload was always
     * emitted like every other; the fix is purely "make every candidate resolvable" and dotc's own semantics
     * then do the right thing. **No sibling-overload protection logic exists or is needed.**
     *
     * WHY A SEPARATE TABLE FROM [BUILTINS]. A [BUILTINS] value has its mapped type ARGUMENTS re-attached
     * (`it.copy(typeArguments = mappedArguments)`), whereas a primitive-array's Scala target already carries
     * its element as its own single type argument — mixing them would produce `scala.Array[Byte][...]`.
     *
     * WHY ALL EIGHT AND NOT JUST `ByteArray`. The seven siblings are the identical missing-row instance of
     * the same defect; scoping to one row would leave seven near-identical latent bugs for the next real
     * library to trip over.
     *
     * Generic `kotlin.Array<T>` is handled by its own branch in [toScala3] (arity-1, element mapped
     * recursively) and is deliberately NOT a row in this table, because its element is computed rather than
     * looked up.
     *
     * The Scala-side target reuses [Scala3TypeRef.array], proven unchanged since v1.0 by
     * `EnumSynthesis.companionMembers`' `values(): Array[T]` member; [JvmErasure] / `JvmDescriptors`' `Array`
     * special cases were already correct and were simply never being handed an `Array` shape before this fix
     * (which is why the runtime-backing `skipped` list also shrinks — one root cause, two symptoms, one fix).
     */
    private val PRIMITIVE_ARRAY_ELEMENTS: Map<String, Scala3TypeRef> = mapOf(
        "kotlin.ByteArray" to Scala3TypeRef("scala", "Byte"),
        "kotlin.IntArray" to Scala3TypeRef("scala", "Int"),
        "kotlin.LongArray" to Scala3TypeRef("scala", "Long"),
        "kotlin.ShortArray" to Scala3TypeRef("scala", "Short"),
        "kotlin.FloatArray" to Scala3TypeRef("scala", "Float"),
        "kotlin.DoubleArray" to Scala3TypeRef("scala", "Double"),
        "kotlin.CharArray" to Scala3TypeRef("scala", "Char"),
        "kotlin.BooleanArray" to Scala3TypeRef("scala", "Boolean"),
    )

    /**
     * Generic `kotlin.Array<T>`'s dotted name. Unlike [PRIMITIVE_ARRAY_ELEMENTS], its Scala target's
     * element is computed by mapping [KTypeRef.typeArguments]`.single()` recursively, not looked up in a
     * fixed table -- see [KTypeRef.toScala3]'s own `GENERIC_ARRAY` branch.
     */
    private const val GENERIC_ARRAY: String = "kotlin.Array"

    /** Exposed for the test that pins every row of the table. */
    internal val builtinNames: Set<String> get() = BUILTINS.keys

    /** Exposed for the test that pins every row of the primitive-array table. */
    internal val primitiveArrayNames: Set<String> get() = PRIMITIVE_ARRAY_ELEMENTS.keys

    /**
     * A plain Kotlin/Scala identifier segment. Shared with `KotlinToScala3Mapper`'s own declaration-name
     * check so both files refuse the SAME shape of non-identifier text — a nested-class dot chain's own
     * segments are checked against this too.
     */
    internal val PLAIN_IDENTIFIER: Regex = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    /** True when every dot-separated segment of [dottedSimpleName] is a [PLAIN_IDENTIFIER]. */
    private fun isPlainDotChain(dottedSimpleName: String): Boolean =
        dottedSimpleName.split('.').all { PLAIN_IDENTIFIER.matches(it) }

    /** Matches Kotlin's own built-in function-type classifiers: `Function0`, `Function1`, ... `Function22`. */
    private val KOTLIN_FUNCTION_TYPE_NAME: Regex = Regex("^Function[0-9]+$")

    /**
     * True when [this@isKotlinFunctionType] is a Kotlin function type (`(A) -> B`, `() -> R`, or an extension function type
     * `Recv.(A) -> B`, which Kotlin's own IR represents identically as `kotlin.FunctionN<..., R>` with the
     * receiver folded into the leading type argument slot). Measured against real vendored `arrow.core.Option`
     * source: `IrModuleExtractor.toKTypeRef` reads such a reference's `ClassId` literally as `packageName =     * "kotlin"`, `simpleName = "FunctionN"` — Kotlin's SOURCE-level marker interface, which is NOT what the
     * JVM backend actually lowers the call site to (`kotlin.jvm.functions.FunctionN`) and has no `.class`
     * file on any real classpath at all. Left unchanged, this reference passed through [toScala3] into TASTY
     * as a `TYPEREF FunctionN -> TERMREFpkg kotlin`, which real scalac 3.3.8/3.8.4 accepts at PICKLE time (no
     * error) but crashed with `dotty.tools.dotc.core.MissingType: Cannot resolve reference to type
     * kotlin.type.FunctionN` the moment ANY consumer forced full completion of the declaring class's
     * denotation — measurably including an ordinary type-ascription subtype check (`val o: Option[Int] =     * Some(7)`) and pattern-match exhaustiveness checking, NOT only a direct call to the poisoned member
     * itself.
     *
     * [toScala3] renames this reference to the REAL class, `kotlin.jvm.functions.FunctionN` —
     * javap-verified against real `kotlin-stdlib:2.4.0` to declare exactly ONE abstract method
     * (`invoke(P1, ...): R`, its only supertype `kotlin.Function<R>` being an empty marker), a genuine
     * Single Abstract Method (SAM) type. Scala 3's OWN SAM conversion (no bridging code needed anywhere in
     * Kettle) turns a Scala lambda LITERAL passed at a call site expecting that interface into a real
     * instance of it directly — proven with a real `scalac` compile before this fix ever touched Kettle's
     * mapping code. Type arguments are mapped through the ordinary recursive [toScala3] path with NO
     * special-cased boxing: javap-verified that Kotlin already always boxes primitives inside a `FunctionN`
     * type argument (a plain `(Int) -> Int` compiles its parameter as `Function1<? super Integer, Integer>`,
     * never a primitive `int`), and Scala's own generic erasure boxes a bare `Int` type argument identically,
     * so the erased JVM shapes already line up.
     */
    private fun KTypeRef.isKotlinFunctionType(): Boolean =
        packageName == "kotlin" && KOTLIN_FUNCTION_TYPE_NAME.matches(simpleName)

    /** The real, `.class`-backed package [isKotlinFunctionType] renames a Kotlin function type reference into. */
    private const val KOTLIN_REAL_FUNCTION_PACKAGE: String = "kotlin.jvm.functions"

    /** Matches `kotlin.reflect.KFunctionN`: `KFunction0`, `KFunction1`, ... `KFunction22`. */
    private val KOTLIN_REFLECT_FUNCTION_TYPE_NAME: Regex = Regex("^KFunction[0-9]+$")

    /**
     * True for Kotlin's source-level `kotlin.reflect.KFunctionN`. Like `kotlin.FunctionN`, no `.class` exists
     * for any arity: kotlinc erases every arity to the single `kotlin.reflect.KFunction<R>`.
     */
    private fun KTypeRef.isKotlinReflectFunctionType(): Boolean =
        packageName == "kotlin.reflect" && KOTLIN_REFLECT_FUNCTION_TYPE_NAME.matches(simpleName)

    /**
     * Builds the owner-qualified [Scala3TypeRef] for a nested-class dotted simple name, e.g.
     * `("arrow.core", "Either.Left")` -> `Scala3TypeRef("", "Left", owner = Scala3TypeRef("arrow.core",
     * "Either"))`. The owner chain mirrors the dot chain left to right, carrying [packageName] on the
     * OUTERMOST owner only — every deeper owner is itself owner-qualified, per [Scala3TypeRef]'s own
     * invariant that an owner-qualified ref carries an empty [Scala3TypeRef.packageName]. A single-segment
     * name (no dot) degrades to the ordinary top-level [Scala3TypeRef] shape, so callers do not need to
     * branch on nestedness themselves.
     */
    internal fun ownerQualified(
        packageName: String,
        dottedSimpleName: String,
        typeArguments: List<Scala3TypeRef> = emptyList(),
    ): Scala3TypeRef {
        val segments = dottedSimpleName.split('.')
        return if (segments.size == 1) {
            Scala3TypeRef(packageName, dottedSimpleName, typeArguments = typeArguments)
        } else {
            val owner = (0 until segments.size - 1).fold(null) { owner: Scala3TypeRef?, i ->
                Scala3TypeRef(if (i == 0) packageName else "", segments[i], owner = owner)
            }
            Scala3TypeRef("", segments.last(), typeArguments = typeArguments, owner = owner)
        }
    }

    /**
     * True when [ref]'s own underlying is ITSELF a value class (a genuinely nested chain, not merely the
     * table-stakes single level [tableStakesValueClassUnderlying] already erases) AND some level of that
     * chain -- [ref] itself or any intermediate -- implements an interface. Mirrors
     * [tableStakesValueClassUnderlying]'s own per-level [KTypeRef.valueClassHasExtraSupertype] check so a
     * shape that mechanism refuses at a direct position stays refused everywhere else too.
     */
    private fun nestedValueClassChainHasInterfaceLevel(ref: KTypeRef): Boolean =
        ref.valueClassUnderlying?.isValueClass == true &&
            generateSequence(ref) { it.valueClassUnderlying?.takeIf { u -> u.isValueClass } }
                .any { it.valueClassHasExtraSupertype }

    /**
     * The [UnsupportedConstruct] category [ref] (or one of its type arguments) would be refused under, or
     * null when it is representable. Pairs with [unrepresentableReason]: callers refuse a reference
     * through `unrepresentableReason(ref)?.let { refuse(unrepresentableConstruct(ref)!!, ..., it) }`.
     */
    fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? = when {
        // A @JvmInline value class now derives as a real Scala3ClassDef (KotlinToScala3Mapper.mapClassDef)
        // and every reference to it -- generic argument, nullable, Any, interface-implementing -- falls
        // through to ordinary mapping. Only two residuals stay refused here: the class itself declaring
        // its own type parameter(s) (no derivable box/unbox ABI yet), or a NESTED value-class chain with
        // an interface-implementing level (the one shape the direct-position erase mechanism already
        // refuses; this keeps that boundary unchanged rather than silently letting it through).
        // kotlin.Result is exempted by name -- it declares its own type parameter too, but its class-level
        // derivation is separately sanctioned (KotlinToScala3Mapper.mapClassDef), so a reference to it is
        // representable now.
        ref.isValueClass && ref.dottedName != "kotlin.Result" &&
            (ref.typeArguments.isNotEmpty() || nestedValueClassChainHasInterfaceLevel(ref)) -> {
            UnsupportedConstruct.VALUE_CLASS
        }

        // Higher-kinded: an applied type-parameter reference such as `F<A>`. Ordinary applied types
        // (`Box<String>`) ARE representable and fall through to the argument-recursion case below.
        ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> {
            UnsupportedConstruct.HIGHER_KINDED_TYPE
        }

        // kotlin.Array<T> must carry exactly one type argument to map to scala.Array[T] -- see toScala3's
        // GENERIC_ARRAY branch, which requires this arity to call typeArguments.single() safely.
        ref.dottedName == GENERIC_ARRAY && ref.typeArguments.size != 1 -> {
            UnsupportedConstruct.APPLIED_GENERIC_TYPE
        }

        // An ORDINARY dotted nested-class reference (`Either.Left`) is representable via ownerQualified;
        // only a dot chain with a non-identifier segment stays refused.
        ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) -> {
            UnsupportedConstruct.NESTED_TYPE_REFERENCE
        }

        // A type argument is itself a type reference and is subject to every rule above. An abbreviation's
        // own type arguments are checked too -- e.g. an alias to a generic value class -- so a problem there
        // never crashes a construct-lookup caller that passes no fallbackConstruct.
        else -> {
            ref.typeArguments.firstNotNullOfOrNull { unrepresentableConstruct(it) }
                ?: ref.abbreviation?.typeArguments.orEmpty().firstNotNullOfOrNull { unrepresentableConstruct(it) }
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
    fun unrepresentableReason(ref: KTypeRef): String? = when {
        // See unrepresentableConstruct's own KDoc: a value class now derives as a real Scala3ClassDef and
        // most references are representable. Only a generic value class or a nested chain with an
        // interface-implementing level stays refused here. kotlin.Result is exempted by name -- see
        // unrepresentableConstruct.
        ref.isValueClass && ref.dottedName != "kotlin.Result" && ref.typeArguments.isNotEmpty() -> {
            "${ref.dottedName} is a @JvmInline value class declaring its own type parameter(s); its " +
                "box/unbox ABI is not yet representable"
        }

        ref.isValueClass && nestedValueClassChainHasInterfaceLevel(ref) -> {
            "${ref.dottedName} is a @JvmInline value class nested inside another, with an interface-" +
                "implementing level in that chain; not yet representable"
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

        ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) -> {
            "nested-class reference ${ref.dottedName} has a non-identifier path segment and is not representable"
        }

        // A type argument is itself a type reference and is subject to every rule above. Checked after
        // every rule above so an existing reason always wins: an abbreviation's own type arguments (e.g. an
        // alias to a generic value class) are checked last.
        else -> {
            ref.typeArguments.firstNotNullOfOrNull { unrepresentableReason(it) }
                ?: ref.abbreviation?.typeArguments.orEmpty().firstNotNullOfOrNull { unrepresentableReason(it) }
        }
    }

    /**
     * The four Kotlin stdlib unsigned primitives are themselves `@JvmInline value class`es that ALSO
     * implement `Comparable<T>` (`kotlin.UInt : Comparable<UInt>` etc.). The `iface-impl guard` below
     * would otherwise refuse them. They are explicitly sanctioned: erasing `UInt`/`ULong`/`UByte`/`UShort`
     * to their signed underlying at a direct position is the intended behavior. Their `Comparable`
     * supertype is measured-irrelevant to the erase+mangle mechanism (`addU-feOb9K0(II)I` etc. mangle +
     * erase exactly like a plain value class).
     */
    private val SANCTIONED_UNSIGNED_PRIMITIVES: Set<String> = setOf(
        "kotlin.UInt",
        "kotlin.ULong",
        "kotlin.UByte",
        "kotlin.UShort",
    )

    /**
     * The mapped root [Scala3TypeRef] when [ref] is a table-stakes `@JvmInline value class` usable at a
     * DIRECT parameter/return position, else null — in which case the caller falls through to the ordinary
     * [unrepresentableReason] path (representable via class derivation, or still refused).
     *
     * MEASURED (real kotlinc): `constructor-impl` is IDENTITY for a reference-typed underlying regardless
     * of WHICH reference type it is -- a hand-built `value class Names(val all: List<String>)` compiles
     * `fun first(n: Names): String` to a mangled host taking the raw `List<String>` directly, exactly like
     * a `String`-underlying value class. A DIRECT non-nullable position therefore erases whenever the
     * underlying itself is representable, not only when it is one of the eight JVM primitives or `String`.
     *
     * MEASURED (real kotlinc, single-level interface-implementing): a hand-built
     * `value class Ordinal(val v: Int) : Comparable<Ordinal>` used at a direct position (`fun
     * bump(o: Ordinal): Int`) STILL compiles to a mangled host taking the raw `Int` -- interface
     * implementation does not change the direct-position erasure rule for a SINGLE-level value class. Only
     * a NESTED chain with an interface-implementing level stays refused here, matching
     * [nestedValueClassChainHasInterfaceLevel]'s own unchanged boundary.
     *
     * MEASURED: a NULLABLE value class whose root underlying is a JVM REFERENCE type erases exactly like
     * the non-nullable case (a reference already carries null natively, so kotlinc never boxes it). Only a
     * PRIMITIVE-underlying value class needs real boxing when nullable, and stays excluded here -- see
     * `NULLABLE_PRIMITIVE_BOXES` below.
     *
     * [ref] may itself be nested inside another value class any number of levels deep -- the walk follows
     * the chain down to the first non-value-class underlying and erases to THAT.
     *
     * This is deliberately NOT a branch inside [toScala3]: the erase is position-scoped, applied only at
     * `KotlinToScala3Mapper.mapFunction`'s return-type, value-parameter, and extension-receiver sites (a
     * receiver is an ordinary leading parameter at the real compiled ABI) -- `List<Meters>` / `Box<Meters>`
     * / a PRIMITIVE-underlying `Meters?` fall through to class-derivation representability instead, since
     * none of those are a position this function can erase.
     */
    fun tableStakesValueClassUnderlying(ref: KTypeRef): Scala3TypeRef? = nullable {
        // kotlin.Result stays refused unconditionally (see unrepresentableReason's own KDoc) -- its
        // underlying (Any?) would otherwise pass the general representability check below and erase
        // silently, bypassing its dedicated, explicitly-named diagnostic.
        assume(ref.isValueClass && ref.dottedName != "kotlin.Result")

        // A value class declaring its OWN type parameter(s) is never table-stakes-erasable -- its
        // underlying is declared in terms of that class's own (unsubstituted) type parameter, not the
        // caller's applied argument, so walking to it here would leak a bare type-parameter reference the
        // caller never declared. Refused at the class level instead (unrepresentableReason). Regression
        // guard: generalizing the underlying check below to "any representable type" made a bare `List<T>`
        // underlying representable on its own terms, so this guard is now load-bearing, not incidental.
        assume(ref.typeArguments.isEmpty())

        // Walk the nested value-class chain (ref -> its underlying -> ITS underlying -> ...) down to the
        // last value class in the chain -- its own underlying is the root. Only a NESTED chain (length > 1)
        // with an interface-implementing level anywhere in it stays refused -- kotlinc boxes an intermediate
        // level whenever it is used AS the interface, which erase-everywhere cannot represent. A SINGLE
        // level (chain length 1) erases regardless of interface implementation -- see this function's own
        // KDoc for the measured `Ordinal` proof. The four stdlib unsigned primitives are exempt from the
        // nested check too -- see SANCTIONED_UNSIGNED_PRIMITIVES.
        val chain = generateSequence(ref) { it.valueClassUnderlying?.takeIf { u -> u.isValueClass } }.toList()
        if (chain.size > 1) {
            chain.forEach { level ->
                assume(!level.valueClassHasExtraSupertype || level.dottedName in SANCTIONED_UNSIGNED_PRIMITIVES)
                assume(level.typeArguments.isEmpty())
            }
        }
        val underlying = chain.last().valueClassUnderlying.nn()
        assume(!underlying.isValueClass)
        assume(unrepresentableReason(underlying) == null)

        // A nullable ref only erases here when its root underlying is a REFERENCE type -- a PRIMITIVE
        // underlying needs real boxing when nullable (falls through to class-derivation instead, see KDoc).
        if (ref.isNullable) assume(underlying.dottedName !in NULLABLE_PRIMITIVE_BOXES)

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
        val nullableBox = if (isNullable || overridesPrimitiveGenericSupertypeMember) {
            NULLABLE_PRIMITIVE_BOXES[dottedName]
        } else {
            null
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

            simpleName.contains('.') -> ownerQualified(packageName, simpleName, mappedArguments)

            // kotlin.FunctionN -> the REAL kotlin.jvm.functions.FunctionN -- see isKotlinFunctionType.
            this.isKotlinFunctionType() -> Scala3TypeRef(
                packageName = KOTLIN_REAL_FUNCTION_PACKAGE,
                simpleName = simpleName,
                typeArguments = mappedArguments,
            )

            // KFunction<R> has exactly one type parameter, so only the return-type argument survives.
            this.isKotlinReflectFunctionType() -> Scala3TypeRef(
                packageName = "kotlin.reflect",
                simpleName = "KFunction",
                typeArguments = listOf(mappedArguments.last()),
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
