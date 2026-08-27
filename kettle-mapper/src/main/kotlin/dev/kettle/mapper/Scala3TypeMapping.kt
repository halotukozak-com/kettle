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
 *  - it writes a simple name as one `utf8` name-table entry, so the dot-joined simple name
 *    `IrModuleExtractor` produces for a nested class (`Outer.Inner`, from `ClassId.relativeClassName`)
 *    cannot be emitted either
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
     * The [UnsupportedConstruct] category [ref] (or one of its type arguments) would be refused under, or
     * null when it is representable. Pairs with [unrepresentableReason] (08-04): callers refuse a reference
     * through `unrepresentableReason(ref)?.let { refuse(unrepresentableConstruct(ref)!!, ..., it) }`.
     */
    fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? =
        when {
            // Higher-kinded: an applied type-parameter reference such as `F<A>` (08-06). Ordinary applied
            // types (`Box<String>`) ARE representable and fall through to the argument-recursion case below.
            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() -> UnsupportedConstruct.HIGHER_KINDED_TYPE

            ref.simpleName.contains('.') -> UnsupportedConstruct.NESTED_TYPE_REFERENCE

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

            ref.simpleName.contains('.') ->
                "nested-class reference ${ref.dottedName} is not representable in Phase 3"

            // A type argument is itself a type reference and is subject to every rule above.
            else -> ref.typeArguments.firstNotNullOfOrNull { unrepresentableReason(it) }
        }

    /**
     * Translates [ref]. Nullability is dropped; see the class KDoc. Type arguments are mapped RECURSIVELY
     * (08-06) — including through the [BUILTINS] table, whose entries carry no type arguments themselves
     * and must have the mapped arguments re-attached (`it.copy(typeArguments = mappedArguments)`), so e.g.
     * `kotlin.collections.List<String>` does not lose its argument just because its head is table-mapped.
     */
    fun toScala3(ref: KTypeRef): Scala3TypeRef {
        unrepresentableReason(ref)?.let { throw IllegalArgumentException(it) }
        val mappedArguments = ref.typeArguments.map { toScala3(it) }
        // A type-parameter ref reaching here has already been proven argument-free by unrepresentableReason.
        if (ref.isTypeParameterRef) return Scala3TypeRef.typeParam(ref.simpleName)
        BUILTINS[ref.dottedName]?.let { return it.copy(typeArguments = mappedArguments) }
        return Scala3TypeRef(
            packageName = ref.packageName,
            simpleName = ref.simpleName,
            typeArguments = mappedArguments,
        )
    }
}
