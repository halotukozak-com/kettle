package dev.kettle.model.intermediate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * VALCLASS-01 (Phase 17): `KTypeRef.valueClassUnderlying` is an additive, defaulted-null field carrying a
 * `@JvmInline value class`'s single primary-constructor parameter type. It is populated by
 * `IrModuleExtractor.IrType.toKTypeRef` and consumed only by the position-scoped
 * `Scala3TypeMapping.tableStakesValueClassUnderlying` erase path — never from `toScala3`, so every existing
 * `KTypeRef` caller is unaffected.
 */
class KTypeRefTest {
    @Test
    fun `a value-class ref carries its underlying primitive type`() {
        val meters =
            KTypeRef(
                packageName = "kettle.sample",
                simpleName = "Meters",
                isValueClass = true,
                valueClassUnderlying = KTypeRef("kotlin", "Double"),
            )
        assertEquals("kotlin.Double", meters.valueClassUnderlying?.dottedName)
    }

    @Test
    fun `a value-class ref carries a String underlying type`() {
        val name =
            KTypeRef(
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
        val a =
            KTypeRef(
                "kettle.sample",
                "Meters",
                isValueClass = true,
                valueClassUnderlying = KTypeRef("kotlin", "Double"),
            )
        val b =
            KTypeRef(
                "kettle.sample",
                "Meters",
                isValueClass = true,
                valueClassUnderlying = KTypeRef("kotlin", "Double"),
            )
        val c =
            KTypeRef(
                "kettle.sample",
                "Meters",
                isValueClass = true,
                valueClassUnderlying = KTypeRef("kotlin", "String"),
            )
        assertEquals(a, b)
        assert(a != c) { "a different underlying makes two otherwise-equal refs unequal" }
    }
}
