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
 *  - it rejects any reference carrying type arguments (`requireNoTypeArguments`), so `List<String>` cannot
 *    be emitted until an `APPLIEDtype` ground-truth measurement exists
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
     * The [UnsupportedConstruct] category [ref] would be refused under, or null when it is representable.
     * Pairs with [unrepresentableReason] (08-04): callers refuse a reference through
     * `unrepresentableReason(ref)?.let { refuse(unrepresentableConstruct(ref)!!, ..., it) }`.
     */
    fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? =
        when {
            ref.typeArguments.isNotEmpty() -> UnsupportedConstruct.APPLIED_GENERIC_TYPE
            ref.simpleName.contains('.') -> UnsupportedConstruct.NESTED_TYPE_REFERENCE
            else -> null
        }

    /**
     * Why [ref] cannot be represented in Phase 3, or null when it can.
     *
     * The returned text is used verbatim as part of a `MappedModule.diagnostics` line. Kept, delegating to
     * [unrepresentableConstruct], so nothing else has to change (08-04).
     */
    fun unrepresentableReason(ref: KTypeRef): String? =
        when {
            ref.typeArguments.isNotEmpty() -> {
                "applied generic type ${ref.dottedName} is not representable in Phase 3"
            }

            ref.simpleName.contains('.') -> {
                "nested-class reference ${ref.dottedName} is not representable in Phase 3"
            }

            else -> {
                null
            }
        }

    /** Translates [ref]. Nullability is dropped; see the class KDoc. */
    fun toScala3(ref: KTypeRef): Scala3TypeRef {
        unrepresentableReason(ref)?.let { throw IllegalArgumentException(it) }
        if (ref.isTypeParameterRef) return Scala3TypeRef.typeParam(ref.simpleName)
        BUILTINS[ref.dottedName]?.let { return it }
        return Scala3TypeRef(packageName = ref.packageName, simpleName = ref.simpleName)
    }
}
