package dev.kettle.model.intermediate

import dev.kettle.model.intermediate.KTypeRef.starProjectionSubstitute
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * `KTypeRef.valueClassUnderlying` is an additive, defaulted-null field carrying a `@JvmInline value
 * class`'s single primary-constructor parameter type. It is populated by
 * `IrModuleExtractor.IrType.toKTypeRef` and consumed only by the position-scoped
 * `Scala3TypeMapping.tableStakesValueClassUnderlying` erase path — never from `toScala3`, so every existing
 * `KTypeRef` caller is unaffected.
 */
class KTypeRefTest {
    @Test
    fun `a value-class ref carries its underlying primitive type`() {
        val meters = KTypeRef(
            packageName = NES("kettle.sample"),
            simpleName = NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.DOUBLE,
        )
        assertEquals(NES("kotlin.Double"), meters.valueClassUnderlying?.dottedName)
    }

    @Test
    fun `a value-class ref carries a String underlying type`() {
        val name = KTypeRef(
            packageName = NES("kettle.sample"),
            simpleName = NES("Name"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.STRING,
        )
        assertEquals(NES("kotlin.String"), name.valueClassUnderlying?.dottedName)
    }

    @Test
    fun `an ordinary ref has a null valueClassUnderlying by default`() {
        assertNull(KTypeRef.STRING.valueClassUnderlying)
        assertNull(KTypeRef.typeParameter(NES("T")).valueClassUnderlying)
    }

    @Test
    fun `valueClassUnderlying does not participate in equality surprises - it is a normal data-class field`() {
        val a = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.DOUBLE,
        )
        val b = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.DOUBLE,
        )
        val c = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.STRING,
        )
        assertEquals(a, b)
        assert(a != c) { "a different underlying makes two otherwise-equal refs unequal" }
    }

    @Test
    fun `a covariant star bounded only by Any stands for Any`() {
        assertEquals(
            starProjectionSubstitute(NES("kotlinx.html"), KVariance.OUT, boundedOnlyByAny = true),
            KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")),
        )
    }

    @Test
    fun `a contravariant star stands for Nothing regardless of its bound`() {
        assertEquals(
            starProjectionSubstitute(NES("kettle.core"), KVariance.IN, boundedOnlyByAny = false),
            KTypeRef(packageName = NES("kotlin"), simpleName = NES("Nothing")),
        )
    }

    @Test
    fun `a covariant star with a real bound has no substitute`() {
        assertNull(starProjectionSubstitute(NES("kettle.core"), KVariance.OUT, boundedOnlyByAny = false))
    }

    @Test
    fun `an invariant star has no substitute`() {
        assertNull(
            starProjectionSubstitute(NES("kettle.core"), KVariance.INVARIANT, boundedOnlyByAny = true),
        )
    }

    @Test
    fun `a star against a kotlin dot prefixed target has no substitute even when otherwise eligible`() {
        assertNull(
            starProjectionSubstitute(NES("kotlin.collections"), KVariance.OUT, boundedOnlyByAny = true),
        )
        assertNull(starProjectionSubstitute(NES("kotlin"), KVariance.IN, boundedOnlyByAny = true))
    }

    @Test
    fun `the kotlin dot prefix check does not exclude a package that merely starts with the letters kotlin`() {
        assertEquals(
            starProjectionSubstitute(NES("kotlinx.html"), KVariance.OUT, boundedOnlyByAny = true),
            KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")),
        )
    }
}
