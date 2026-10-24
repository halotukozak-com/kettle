package dev.kettle.model.intermediate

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
            packageName = "kettle.sample",
            simpleName = "Meters",
            isValueClass = true,
            valueClassUnderlying = KTypeRef("kotlin", "Double"),
        )
        assertEquals("kotlin.Double", meters.valueClassUnderlying?.dottedName)
    }

    @Test
    fun `a value-class ref carries a String underlying type`() {
        val name = KTypeRef(
            packageName = "kettle.sample",
            simpleName = "Name",
            isValueClass = true,
            valueClassUnderlying = KTypeRef("kotlin", "String"),
        )
        assertEquals("kotlin.String", name.valueClassUnderlying?.dottedName)
    }

    @Test
    fun `an ordinary ref has a null valueClassUnderlying by default`() {
        assertNull(KTypeRef("kotlin", "String").valueClassUnderlying)
        assertNull(KTypeRef.typeParameter("T").valueClassUnderlying)
    }

    @Test
    fun `valueClassUnderlying does not participate in equality surprises - it is a normal data-class field`() {
        val a = KTypeRef(
            "kettle.sample",
            "Meters",
            isValueClass = true,
            valueClassUnderlying = KTypeRef("kotlin", "Double"),
        )
        val b = KTypeRef(
            "kettle.sample",
            "Meters",
            isValueClass = true,
            valueClassUnderlying = KTypeRef("kotlin", "Double"),
        )
        val c = KTypeRef(
            "kettle.sample",
            "Meters",
            isValueClass = true,
            valueClassUnderlying = KTypeRef("kotlin", "String"),
        )
        assertEquals(a, b)
        assert(a != c) { "a different underlying makes two otherwise-equal refs unequal" }
    }

    @Test
    fun `a covariant star bounded only by Any stands for Any`() {
        assertEquals(
            KTypeRef(packageName = "kotlin", simpleName = "Any"),
            KTypeRef.starProjectionSubstitute("kotlinx.html", KVariance.OUT, boundedOnlyByAny = true),
        )
    }

    @Test
    fun `a contravariant star stands for Nothing regardless of its bound`() {
        assertEquals(
            KTypeRef(packageName = "kotlin", simpleName = "Nothing"),
            KTypeRef.starProjectionSubstitute("kettle.core", KVariance.IN, boundedOnlyByAny = false),
        )
    }

    @Test
    fun `a covariant star with a real bound has no substitute`() {
        assertNull(KTypeRef.starProjectionSubstitute("kettle.core", KVariance.OUT, boundedOnlyByAny = false))
    }

    @Test
    fun `an invariant star has no substitute`() {
        assertNull(KTypeRef.starProjectionSubstitute("kettle.core", KVariance.INVARIANT, boundedOnlyByAny = true))
    }

    @Test
    fun `a star against a kotlin dot prefixed target has no substitute even when otherwise eligible`() {
        assertNull(KTypeRef.starProjectionSubstitute("kotlin.collections", KVariance.OUT, boundedOnlyByAny = true))
        assertNull(KTypeRef.starProjectionSubstitute("kotlin", KVariance.IN, boundedOnlyByAny = true))
    }

    @Test
    fun `the kotlin dot prefix check does not exclude a package that merely starts with the letters kotlin`() {
        assertEquals(
            KTypeRef(packageName = "kotlin", simpleName = "Any"),
            KTypeRef.starProjectionSubstitute("kotlinx.html", KVariance.OUT, boundedOnlyByAny = true),
        )
    }
}
