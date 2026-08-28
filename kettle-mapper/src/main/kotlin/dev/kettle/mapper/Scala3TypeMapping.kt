package dev.kettle.mapper

import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef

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
 * Nullability is DISCARDED: `T?` becomes plain `T`. FIDELITY-03 defers the `T | Null` decision to v2 and
 * STATE.md records it as an open concern; plain `T` is the v1 choice, made explicitly here rather than by
 * omission.
 */
object Scala3TypeMapping {
    /**
     * Kotlin builtins that must NOT map identity. `kotlin.Any -> java.lang.Object` because every measured
     * Scala 3 class parent is `java.lang.Object` (03-01 Shapes 1/2); `kotlin.String -> java.lang.String`
     * because Scala's `String` is a `Predef` alias for exactly that.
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
        )

    /** Exposed for the test that pins every row of the table. */
    internal val builtinNames: Set<String> get() = BUILTINS.keys

    /**
     * A plain Kotlin/Scala identifier segment. Shared with `KotlinToScala3Mapper`'s own declaration-name
     * check (08-04) so both files refuse the SAME shape of non-identifier text — a nested-class dot chain's
     * own segments (08-07) are checked against this too.
     */
    internal val PLAIN_IDENTIFIER: Regex = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    /** True when every dot-separated segment of [dottedSimpleName] is a [PLAIN_IDENTIFIER]. */
    private fun isPlainDotChain(dottedSimpleName: String): Boolean = dottedSimpleName.split('.').all { PLAIN_IDENTIFIER.matches(it) }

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
            // Higher-kinded: an APPLIED TYPE-PARAMETER reference such as `F<A>`. Scala3TreePickler's
            // requireSupportedReference throws on exactly this shape and no measured TASTY form exists
            // (04-04). Ordinary applied types (`Box<String>`) ARE representable -- 08-03 measured the
            // signature-position APPLIEDtpt shape and the pickler has emitted it since 04-01.
            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() ->
                "higher-kinded type ${ref.dottedName} is not representable; an applied type-parameter " +
                    "reference has no measured TASTY form"

            ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) ->
                "nested-class reference ${ref.dottedName} has a non-identifier path segment and is not representable"

            // A type argument is itself a type reference and is subject to every rule above.
            else -> ref.typeArguments.firstNotNullOfOrNull { unrepresentableReason(it) }
        }

    /**
     * Translates [ref]. Nullability is dropped; see the class KDoc. Type arguments are mapped RECURSIVELY
     * (08-06) — including through the [BUILTINS] table, whose entries carry no type arguments themselves
     * and must have the mapped arguments re-attached (`it.copy(typeArguments = mappedArguments)`), so e.g.
     * `kotlin.collections.List<String>` does not lose its argument just because its head is table-mapped.
     *
     * 08-07: a nested-class dotted simple name routes through [ownerQualified] instead of the ordinary
     * top-level/[BUILTINS] path — a dotted name can never be a [BUILTINS] key (every key is a plain,
     * undotted simple name), so checking it first changes no existing behaviour.
     */
    fun toScala3(ref: KTypeRef): Scala3TypeRef {
        unrepresentableReason(ref)?.let { throw IllegalArgumentException(it) }
        val mappedArguments = ref.typeArguments.map { toScala3(it) }
        // A type-parameter ref reaching here has already been proven argument-free by unrepresentableReason.
        if (ref.isTypeParameterRef) return Scala3TypeRef.typeParam(ref.simpleName)
        if (ref.simpleName.contains('.')) return ownerQualified(ref.packageName, ref.simpleName, mappedArguments)
        BUILTINS[ref.dottedName]?.let { return it.copy(typeArguments = mappedArguments) }
        return Scala3TypeRef(
            packageName = ref.packageName,
            simpleName = ref.simpleName,
            typeArguments = mappedArguments,
        )
    }
}
