package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.BUILTINS
import dev.kettle.mapper.Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES
import dev.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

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
 *    emits it as `APPLIEDtpt` (measured by 08-03 at signature-position depth), and [toScala3] maps its type
 *    arguments RECURSIVELY (08-06) rather than dropping them
 *  - a HIGHER-KINDED reference — an applied TYPE-PARAMETER reference such as `F<A>` — is NOT representable;
 *    `Scala3TreePickler.requireSupportedReference` throws on exactly that shape and no measured TASTY form
 *    exists for it (04-04, reconfirmed 08-03)
 *  - a nested-class dotted simple name (`Outer.Inner`, `IrModuleExtractor`'s rendering of
 *    `ClassId.relativeClassName` for a class nested inside another class's body) IS representable (08-07):
 *    it maps via [ownerQualified] to an owner-qualified [Scala3TypeRef] whose owner chain mirrors the dot
 *    chain, reusing the already-proven `TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>`
 *    shape `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef` write for `Mirror.Product`. The owner
 *    denotes the outer class's COMPANION OBJECT (08-03-SUMMARY.md's `## Feasibility verdict for 08-07`),
 *    which is why that existing OBJECTCLASS-qualifier shape is the right one and no separate "is the owner
 *    an object" discriminator is ever needed. The ONE remaining refusal is a dot chain with a segment that is not a
 *    plain identifier — [PLAIN_IDENTIFIER], shared with `KotlinToScala3Mapper`'s own name check.
 *
 * Nullability is DISCARDED for REFERENCE types: `String?` becomes plain `String`, `Foo?` becomes plain
 * `Foo`. This is a deliberate design choice, not an oversight (found 2026-08-29, verifying FIDELITY-03):
 * Scala 3's DEFAULT compilation mode (no `-Yexplicit-nulls`, an experimental opt-in flag essentially no
 * real project enables) does not track nullability in its type system at all — `null` is assignable to any
 * reference type regardless of what the Kotlin source declared, and Kotlin's OWN compiled null-check
 * intrinsics (`Intrinsics.checkNotNullParameter`) still enforce non-null parameters at the call boundary
 * independent of anything Scala's type checker does or does not track. Emitting a literal `T | Null` union
 * unconditionally would make the ordinary (non-explicit-nulls) caller strictly worse off for no benefit —
 * see `NullableTypeAcceptanceTest`.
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
     * Scala 3 class parent is `java.lang.Object` (03-01 Shapes 1/2); `kotlin.String -> java.lang.String`
     * because Scala's `String` is a `Predef` alias for exactly that.
     *
     * The `kotlin.collections.*` rows (added alongside the FIDELITY-07 fix, 2026-08-28) are the SAME shape
     * of bug `kotlin.FunctionN` had: `kotlin.collections.List` is a Kotlin-compiler-only SOURCE-level view —
     * Kotlin's official Java-interop "mapped types" table erases it (read-only and mutable alike) to the
     * REAL `java.util.List` at the JVM level, with no `kotlin.collections.List` class file anywhere. Found
     * by building `examples/arrow-showcase`'s own `mapAll(xs: List<Int>, f: (Int) -> Int): List<Int>`: once
     * FIDELITY-07 stopped refusing the function-typed parameter, the SAME function's `List<Int>` parameter
     * surfaced this second, previously-hidden mismatch (`RuntimeBackingSpec` expected
     * `Lkotlin/collections/List;`, kotlinc's real compiled descriptor said `Ljava/util/List;`) — proof this
     * was a real, live gap, not a hypothetical one.
     */
    private val BUILTINS: Map<String, Scala3TypeRef> =
        mapOf(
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
            // FBOUND-01 (Phase 37, plan 37-06): found by plan 37-05 building its own bound-aware-erasure
            // test fixture -- kotlin.Comparable is a Kotlin-compiler-only SOURCE-level view (the same shape
            // FIDELITY-07/the kotlin.collections.* rows above already fixed): kotlinc's real Java-interop
            // "mapped types" table erases it to the REAL java.lang.Comparable at the JVM level, with no
            // kotlin.Comparable class file anywhere. Without this row, a real `T : Comparable<T>` bound
            // mapped to `Scala3TypeRef("kotlin", "Comparable", ...)`, which JvmDescriptors/JvmErasure's
            // (unchanged, correct) applied-type-drop-args erasure then erased to `Lkotlin/Comparable;` --
            // NOT kotlinc's real, javap-measured `Ljava/lang/Comparable;` -- so RuntimeBackingSpec still
            // skipped the module-facade forwarder for the exact self-referencing Comparable shape
            // plan 37-05's own typeParamBounds threading was built to fix.
            "kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable"),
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
        )

    /**
     * FIDELITY-03: Kotlin's 8 JVM-primitive-backed builtins box to a DIFFERENT, distinct `java.lang.*`
     * wrapper class when the reference is nullable (`T?`) — unlike every other [BUILTINS] entry (`String`,
     * `Any`, the collection views, ...), which are already reference types with no primitive/boxed
     * distinction to make. Nullability changing the real compiled JVM descriptor here is a genuine
     * CORRECTNESS issue, not the style/design choice the class KDoc's "nullability is discarded" note
     * describes for reference types — javap-verified: `fun findEven(x: Int): Int?` compiles its return type
     * as `java.lang.Integer`, never `int`; leaving it mapped to `scala.Int` (as every non-nullable `Int`
     * correctly is) pickles a TASTY signature the real compiled method does not have.
     */
    private val NULLABLE_PRIMITIVE_BOXES: Map<String, Scala3TypeRef> =
        mapOf(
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
     * BYTEARRAY-01 (Phase 32): Kotlin's 8 JVM-primitive-array types (`ByteArray`, `IntArray`, `LongArray`,
     * `ShortArray`, `FloatArray`, `DoubleArray`, `CharArray`, `BooleanArray`) map to `scala.Array[<element>]`.
     *
     * WHY THIS TABLE EXISTS. Each is a Kotlin-compiler "magic" type with NO physical `.class` file on any
     * classpath — the same class of type `kettle-metadata-frontend`'s `MetadataTypeMapper`
     * `KOTLIN_BUILTIN_CLASSIFIERS` set already lists as known-unbacked builtins, and the same shape FIDELITY-07
     * fixed once for `kotlin.FunctionN` (see [isKotlinFunctionType]). Extraction reports
     * `packageName="kotlin", simpleName="ByteArray"` correctly; without an entry here [toScala3] fell through
     * its generic tail and pickled a `TYPEREF ByteArray -> TERMREFpkg kotlin` reference to a class real dotc
     * cannot resolve (`Cannot resolve reference to type kotlin.type.ByteArray`).
     *
     * THE OVERLOAD CONSEQUENCE (measured against real `okhttp3.RequestBody`). One unresolvable candidate makes
     * real dotc's OWN overload-completion machinery throw for the WHOLE `create` name — all 15 overloads, not
     * just the 7 taking `byte[]` — because dotc must complete every alternative's signature to rank them.
     * `unrepresentableReason` already returns `null` for `kotlin.ByteArray`, so the broken overload was always
     * emitted like every other; the fix is purely "make every candidate resolvable" and dotc's own semantics
     * then do the right thing. **No sibling-overload protection logic exists or is needed** (32-RESEARCH.md
     * § "Overload-poisoning mechanism", empirically confirmed at rung 3).
     *
     * WHY A SEPARATE TABLE FROM [BUILTINS]. A [BUILTINS] value has its mapped type ARGUMENTS re-attached
     * (`it.copy(typeArguments = mappedArguments)`), whereas a primitive-array's Scala target already carries
     * its element as its own single type argument — mixing them would produce `scala.Array[Byte][...]`.
     *
     * WHY ALL EIGHT AND NOT JUST `ByteArray` (32-RESEARCH.md Pitfall 3). The seven siblings are the identical
     * missing-row instance of the same defect; scoping to one row would leave seven near-identical latent bugs
     * for the next real library to trip over.
     *
     * WHY GENERIC `kotlin.Array<T>` IS DELIBERATELY NOT HERE (32-RESEARCH.md Open Question 1 — routed to v1.5,
     * pinned by `Scala3TypeMappingTest`'s `generic kotlin Array is deliberately NOT primitive-array-mapped`
     * test):
     *  (1) it is not named by BYTEARRAY-01 or BYTEARRAY-02's text — the eight primitive-array types ARE the
     *      identical missing-table-row instance of the root cause the requirement names, whereas `Array<T>` is
     *      a genuinely distinct shape;
     *  (2) ROADMAP's v1.4 rule "No speculative gap-hunting: if a sixth gap surfaces during v1.4's own work it
     *      becomes a v1.5 candidate, not silently folded into this milestone";
     *  (3) unlike the eight fixed rows, `Array<T>` carries a real UNMEASURED design question — its element is
     *      a full recursive `KTypeRef`, not a fixed primitive, so nullability/boxing, variance, and the
     *      `[Ljava/lang/Object;`-vs-`[Ljava/lang/String;` erasure choice all need their own ground-truth
     *      measurement, which 32-RESEARCH.md explicitly did NOT do (its confidence for OQ1 is MEDIUM, the only
     *      non-HIGH claim in that file).
     *
     * The Scala-side target reuses [Scala3TypeRef.array], proven unchanged since Phase 4/v1.0 by
     * `EnumSynthesis.companionMembers`' `values(): Array[T]` member; [JvmErasure] / `JvmDescriptors`' `Array`
     * special cases were already correct and were simply never being handed an `Array` shape before this fix
     * (which is why the runtime-backing `skipped` list also shrinks — one root cause, two symptoms, one fix).
     */
    private val PRIMITIVE_ARRAY_ELEMENTS: Map<String, Scala3TypeRef> =
        mapOf(
            "kotlin.ByteArray" to Scala3TypeRef("scala", "Byte"),
            "kotlin.IntArray" to Scala3TypeRef("scala", "Int"),
            "kotlin.LongArray" to Scala3TypeRef("scala", "Long"),
            "kotlin.ShortArray" to Scala3TypeRef("scala", "Short"),
            "kotlin.FloatArray" to Scala3TypeRef("scala", "Float"),
            "kotlin.DoubleArray" to Scala3TypeRef("scala", "Double"),
            "kotlin.CharArray" to Scala3TypeRef("scala", "Char"),
            "kotlin.BooleanArray" to Scala3TypeRef("scala", "Boolean"),
        )

    /** Exposed for the test that pins every row of the table. */
    internal val builtinNames: Set<String> get() = BUILTINS.keys

    /** Exposed for the test that pins every row of the primitive-array table (BYTEARRAY-01). */
    internal val primitiveArrayNames: Set<String> get() = PRIMITIVE_ARRAY_ELEMENTS.keys

    /**
     * A plain Kotlin/Scala identifier segment. Shared with `KotlinToScala3Mapper`'s own declaration-name
     * check (08-04) so both files refuse the SAME shape of non-identifier text — a nested-class dot chain's
     * own segments (08-07) are checked against this too.
     */
    internal val PLAIN_IDENTIFIER: Regex = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    /** True when every dot-separated segment of [dottedSimpleName] is a [PLAIN_IDENTIFIER]. */
    private fun isPlainDotChain(dottedSimpleName: String): Boolean = dottedSimpleName.split('.').all { PLAIN_IDENTIFIER.matches(it) }

    /** Matches Kotlin's own built-in function-type classifiers: `Function0`, `Function1`, ... `Function22`. */
    private val KOTLIN_FUNCTION_TYPE_NAME: Regex = Regex("^Function[0-9]+$")

    /**
     * True when [ref] is a Kotlin function type (`(A) -> B`, `() -> R`, or an extension function type
     * `Recv.(A) -> B`, which Kotlin's own IR represents identically as `kotlin.FunctionN<..., R>` with the
     * receiver folded into the leading type argument slot). 08-08 measured (real vendored `arrow.core.Option`
     * source, `ArrowOptionAcceptanceTest`'s own investigation) that `IrModuleExtractor.toKTypeRef` reads such
     * a reference's `ClassId` literally as `packageName = "kotlin"`, `simpleName = "FunctionN"` — Kotlin's
     * SOURCE-level marker interface, which is NOT what the JVM backend actually lowers the call site to
     * (`kotlin.jvm.functions.FunctionN`) and has no `.class` file on any real classpath at all. Left
     * unchanged, this reference passed through [toScala3] into TASTY as a `TYPEREF FunctionN -> TERMREFpkg
     * kotlin`, which real scalac 3.3.8/3.8.4 accepts at PICKLE time (no error) but crashed with
     * `dotty.tools.dotc.core.MissingType: Cannot resolve reference to type kotlin.type.FunctionN` the moment
     * ANY consumer forced full completion of the declaring class's denotation — measurably including an
     * ordinary type-ascription subtype check (`val o: Option[Int] = Some(7)`) and pattern-match exhaustiveness
     * checking, NOT only a direct call to the poisoned member itself.
     *
     * FIDELITY-07 (`.planning/REQUIREMENTS.md`, fixed 2026-08-28): [toScala3] now renames this reference to
     * the REAL class, `kotlin.jvm.functions.FunctionN` — javap-verified against real `kotlin-stdlib:2.4.0`
     * to declare exactly ONE abstract method (`invoke(P1, ...): R`, its only supertype `kotlin.Function<R>`
     * being an empty marker), a genuine Single Abstract Method (SAM) type. Scala 3's OWN SAM conversion (no
     * bridging code needed anywhere in Kettle) turns a Scala lambda LITERAL passed at a call site expecting
     * that interface into a real instance of it directly — proven with a real `scalac` compile before this
     * fix ever touched Kettle's mapping code. Type arguments are mapped through the ordinary recursive
     * [toScala3] path with NO special-cased boxing: javap-verified that Kotlin already always boxes
     * primitives inside a `FunctionN` type argument (a plain `(Int) -> Int` compiles its parameter as
     * `Function1<? super Integer, Integer>`, never a primitive `int`), and Scala's own generic erasure boxes
     * a bare `Int` type argument identically, so the erased JVM shapes already line up.
     */
    private fun isKotlinFunctionType(ref: KTypeRef): Boolean =
        ref.packageName == "kotlin" && KOTLIN_FUNCTION_TYPE_NAME.matches(ref.simpleName)

    /** The real, `.class`-backed package [isKotlinFunctionType] renames a Kotlin function type reference into. */
    private const val KOTLIN_REAL_FUNCTION_PACKAGE: String = "kotlin.jvm.functions"

    /**
     * Builds the owner-qualified [Scala3TypeRef] for a nested-class dotted simple name (08-07), e.g.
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
        if (segments.size == 1) return Scala3TypeRef(packageName, dottedSimpleName, typeArguments = typeArguments)
        var owner: Scala3TypeRef? = null
        for (i in 0 until segments.size - 1) {
            owner = Scala3TypeRef(if (i == 0) packageName else "", segments[i], owner = owner)
        }
        return Scala3TypeRef("", segments.last(), typeArguments = typeArguments, owner = owner)
    }

    /**
     * The [UnsupportedConstruct] category [ref] (or one of its type arguments) would be refused under, or
     * null when it is representable. Pairs with [unrepresentableReason] (08-04): callers refuse a reference
     * through `unrepresentableReason(ref)?.let { refuse(unrepresentableConstruct(ref)!!, ..., it) }`.
     */
    fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? =
        when {
            // FIDELITY-07 (fixed 2026-08-28): a Kotlin function type is representable now -- see
            // isKotlinFunctionType's KDoc. No longer refused here.

            // VALCLASS-02 (17-03): kotlin.Result<T> is a @JvmInline value class over `Any?` -- refused
            // under the SAME category as any other value class, but with an explicit named diagnostic (see
            // unrepresentableReason). Checked by dotted name so it is caught even if a given IR read did not
            // flag `isValueClass` on the stdlib type.
            ref.dottedName == "kotlin.Result" -> UnsupportedConstruct.VALUE_CLASS

            // FUTURE-05 (found 2026-08-29): a @JvmInline value class -- see KTypeRef.isValueClass's own
            // KDoc for the measured ABI reasons (private/synthetic real constructor, kotlinc's own
            // undocumented parameter-position name mangling) this is refused rather than silently mapped
            // as an ordinary class.
            ref.isValueClass -> UnsupportedConstruct.VALUE_CLASS

            // Higher-kinded: an applied type-parameter reference such as `F<A>` (08-06). Ordinary applied
            // types (`Box<String>`) ARE representable and fall through to the argument-recursion case below.
            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> UnsupportedConstruct.HIGHER_KINDED_TYPE

            // 08-07: an ORDINARY dotted nested-class reference (`Either.Left`) is representable via
            // ownerQualified; only a dot chain with a non-identifier segment stays refused.
            ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) -> UnsupportedConstruct.NESTED_TYPE_REFERENCE

            // A type argument is itself a type reference and is subject to every rule above (08-06).
            else -> ref.typeArguments.firstNotNullOfOrNull { unrepresentableConstruct(it) }
        }

    /**
     * Why [ref] cannot be represented in v1, or null when it can.
     *
     * The returned text is used verbatim as part of a `MappedModule.diagnostics` line. Kept, delegating to
     * [unrepresentableConstruct], so nothing else has to change (08-04).
     *
     * 08-06: an ordinary applied type (`Box<String>`) is representable — `Scala3TreePickler.appliedType()`
     * emits `APPLIEDtpt`, matching 08-03's measured signature-position shape. Only a HIGHER-KINDED reference
     * (an applied type-parameter reference such as `F<A>`) has no measured TASTY form and stays refused,
     * matching `Scala3TreePickler.requireSupportedReference`'s exact boundary.
     *
     * 08-07: an ORDINARY dotted nested-class reference (`Either.Left`) is now representable too — see
     * [ownerQualified]. Only a dot chain with a non-identifier segment stays refused.
     */
    fun unrepresentableReason(ref: KTypeRef): String? =
        when {
            // FIDELITY-07 (fixed 2026-08-28): representable now -- see isKotlinFunctionType's KDoc.

            // VALCLASS-02 (17-03): kotlin.Result<T> is a @JvmInline value class whose underlying is `Any?`.
            // It already fails the value-class allowlist below, but an EXPLICIT, named diagnostic is
            // required by ROADMAP success criterion 4 -- so the located message says "kotlin.Result" rather
            // than the generic value-class wording. Same UnsupportedConstruct.VALUE_CLASS category.
            ref.dottedName == "kotlin.Result" -> {
                "kotlin.Result<T> is a @JvmInline value class over kotlin.Any?; its erased compiled ABI " +
                    "(a static constructor-impl over java.lang.Object, box/unbox indirection, kotlinc " +
                    "parameter-position name mangling) is not representable"
            }

            // FUTURE-05 (found 2026-08-29): a @JvmInline value class's real compiled ABI (private/synthetic
            // <init>, a static constructor-impl factory, kotlinc's own undocumented parameter-position name
            // mangling) is fundamentally incompatible with ordinary-class mapping -- measured directly: a
            // Kettle-emitted value class TYPECHECKED fine from a real Scala 3 consumer and THREW
            // InvocationTargetException at runtime the moment a value-class-typed function was actually
            // called. See KTypeRef.isValueClass's own KDoc.
            ref.isValueClass -> {
                "${ref.dottedName} is a @JvmInline value class; its real compiled ABI " +
                    "(a private/synthetic constructor, parameter-position name mangling) is not representable"
            }

            // Higher-kinded: an APPLIED TYPE-PARAMETER reference such as `F<A>`. Scala3TreePickler's
            // requireSupportedReference throws on exactly this shape and no measured TASTY form exists
            // (04-04). Ordinary applied types (`Box<String>`) ARE representable -- 08-03 measured the
            // signature-position APPLIEDtpt shape and the pickler has emitted it since 04-01.
            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> {
                "higher-kinded type ${ref.dottedName} is not representable; an applied type-parameter " +
                    "reference has no measured TASTY form"
            }

            ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) -> {
                "nested-class reference ${ref.dottedName} has a non-identifier path segment and is not representable"
            }

            // A type argument is itself a type reference and is subject to every rule above.
            else -> {
                ref.typeArguments.firstNotNullOfOrNull { unrepresentableReason(it) }
            }
        }

    /**
     * VALCLASS-01 (Phase 17): the primitive/`String` underlying types a `@JvmInline value class` is allowed
     * to erase to at a direct non-nullable parameter/return position — the same set as [BUILTINS]'s
     * primitive + `String` rows. Every other underlying (a collection, another class, a nested value class)
     * keeps the whole value class refused by the unchanged [unrepresentableReason] chain.
     */
    private val VALUE_CLASS_UNDERLYING_ALLOWLIST: Set<String> =
        setOf(
            "kotlin.Int",
            "kotlin.Long",
            "kotlin.Short",
            "kotlin.Byte",
            "kotlin.Boolean",
            "kotlin.Char",
            "kotlin.Float",
            "kotlin.Double",
            "kotlin.String",
        )

    /**
     * VALCLASS-02 (17-03): the four Kotlin stdlib unsigned primitives are themselves `@JvmInline value
     * class`es that ALSO implement `Comparable<T>` (`kotlin.UInt : Comparable<UInt>` etc.). The
     * `iface-impl guard` below would otherwise refuse them, directly contradicting
     * `17-VALUE-CLASS-VERDICT.md`'s `valclass-02 route: rides-01`. They are explicitly sanctioned: erasing
     * `UInt`/`ULong`/`UByte`/`UShort` to their signed underlying at a direct position IS the VALCLASS-02
     * deliverable. Their `Comparable` supertype is measured-irrelevant to the erase+mangle mechanism
     * (17-01: `addU-feOb9K0(II)I` etc. mangle + erase exactly like a plain value class).
     */
    private val SANCTIONED_UNSIGNED_PRIMITIVES: Set<String> =
        setOf("kotlin.UInt", "kotlin.ULong", "kotlin.UByte", "kotlin.UShort")

    /**
     * VALCLASS-01: the mapped underlying [Scala3TypeRef] when [ref] is a table-stakes `@JvmInline value
     * class` usable at a DIRECT non-nullable parameter/return position (single primitive/`String` field),
     * else null — in which case the caller falls through to the ordinary [unrepresentableReason] path,
     * which still refuses every non-table-stakes value-class shape (generic position, nullable, `Any`
     * position, non-primitive underlying, nested value class).
     *
     * This is deliberately NOT a branch inside [toScala3]: the erase is position-scoped, applied only at
     * `KotlinToScala3Mapper.mapFunction`'s return-type and value-parameter sites, so `List<Meters>` /
     * `Box<Meters>` / `Meters?` / a `Meters` extension receiver all stay refused by construction.
     */
    fun tableStakesValueClassUnderlying(ref: KTypeRef): Scala3TypeRef? =
        nullable {
            assumeNot(!ref.isValueClass || ref.isNullable)
            val underlying = ref.valueClassUnderlying
            assumeNotNull(underlying)
            assumeNot(underlying.isValueClass) // nested value class -> refuse
            assume(underlying.dottedName in VALUE_CLASS_UNDERLYING_ALLOWLIST)
            // VALCLASS-02 (17-03, `iface-impl guard: targeted`): a value class that implements an interface
            // (`Ordinal : Comparable<Ordinal>`) is kept refused -- kotlinc boxes it whenever it is used AS the
            // interface, which erase-everywhere cannot represent (a scope decision per 17-CONTEXT.md, even
            // though 17-01 measured that a direct-position `bump(o: Ordinal)` would still functionally erase).
            // The four stdlib unsigned primitives are exempt: they implement `Comparable` but are a
            // VALCLASS-02 deliverable -- see SANCTIONED_UNSIGNED_PRIMITIVES.
            assumeNot(ref.valueClassHasExtraSupertype && ref.dottedName !in SANCTIONED_UNSIGNED_PRIMITIVES)

            underlying.toScala3() // reuses BUILTINS; underlying is a proven-representable primitive/String
        }

    /**
     * Translates [this@toScala3]. Nullability is dropped; see the class KDoc. Type arguments are mapped RECURSIVELY
     * (08-06) — including through the [BUILTINS] table, whose entries carry no type arguments themselves
     * and must have the mapped arguments re-attached (`it.copy(typeArguments = mappedArguments)`), so e.g.
     * `kotlin.collections.List<String>` does not lose its argument just because its head is table-mapped.
     *
     * 08-07: a nested-class dotted simple name routes through [ownerQualified] instead of the ordinary
     * top-level/[BUILTINS] path — a dotted name can never be a [BUILTINS] key (every key is a plain,
     * undotted simple name), so checking it first changes no existing behaviour.
     */
    fun KTypeRef.toScala3(): Scala3TypeRef {
        unrepresentableReason(this)?.let { throw IllegalArgumentException(it) }
        val mappedArguments = typeArguments.map { it.toScala3() }
        // A type-parameter ref reaching here has already been proven argument-free by unrepresentableReason.
        if (isTypeParameterRef) return Scala3TypeRef.typeParam(simpleName)
        if (simpleName.contains('.')) return ownerQualified(packageName, simpleName, mappedArguments)
        // FIDELITY-07: kotlin.FunctionN -> the REAL kotlin.jvm.functions.FunctionN -- see isKotlinFunctionType.
        if (isKotlinFunctionType(this)) {
            return Scala3TypeRef(
                packageName = KOTLIN_REAL_FUNCTION_PACKAGE,
                simpleName = simpleName,
                typeArguments = mappedArguments,
            )
        }
        // FIDELITY-03: a nullable Kotlin primitive (Int?, Boolean?, ...) boxes to a real, distinct
        // java.lang.* class -- checked BEFORE the ordinary BUILTINS lookup so the ordinary (non-nullable)
        // path below is completely unchanged.
        if (isNullable) {
            NULLABLE_PRIMITIVE_BOXES[dottedName]?.let { return it.copy(typeArguments = mappedArguments) }
        }
        BUILTINS[dottedName]?.let { return it.copy(typeArguments = mappedArguments) }
        // BYTEARRAY-01: one of Kotlin's 8 JVM-primitive-array types -> scala.Array[<element>], via the
        // already-proven Scala3TypeRef.array factory. Kept a SEPARATE lookup, not a BUILTINS row: the array
        // target already carries its element as its own single type argument (see PRIMITIVE_ARRAY_ELEMENTS).
        PRIMITIVE_ARRAY_ELEMENTS[dottedName]?.let { return Scala3TypeRef.array(it) }
        return Scala3TypeRef(
            packageName = packageName,
            simpleName = simpleName,
            typeArguments = mappedArguments,
        )
    }
}

class Break : CancellationException() {
    override fun fillInStackTrace(): Throwable? = null

    companion object {
        context(_: BreakContext)
        operator fun <T> invoke(): Unit = throw Break()
    }
}

class BreakContext

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
fun assume(pred: Boolean) {
    contract { returns() implies (pred) }
    if (!pred) throw Break()
}

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
fun assumeNot(pred: Boolean) {
    contract { returns() implies (!pred) }
    assume(!pred)
}

@OptIn(ExperimentalContracts::class)
context(_: BreakContext)
fun <T> assumeNotNull(e: T?) {
    contract { returns() implies (e != null) }
    assume(e != null)
}

inline fun <T> nullable(op: context(BreakContext) () -> T): T? =
    context(BreakContext()) {
        try {
            op()
        } catch (_: Break) {
            null
        }
    }

inline fun breakable(op: context(BreakContext) () -> Unit): Unit =
    context(BreakContext()) {
        try {
            op()
        } catch (_: Break) {
        }
    }
