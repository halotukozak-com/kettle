package dev.kettle.model.intermediate

import dev.kettle.model.intermediate.KTypeRef.starProjectionSubstitute
import dev.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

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

    @Test
    fun `a flat named ref exposes its package and is not a type-parameter ref`() {
        val ref = KTypeRef(NES("com.example"), NES("Widget"))
        assertEquals(NES("com.example"), ref.packageName)
        ref.isTypeParameterRef.shouldBeFalse()
        assertEquals(NES("com.example.Widget"), ref.dottedName)
        assertEquals("com.example.Widget", ref.toString())
    }

    @Test
    fun `typeParameter builds a package-less type-parameter ref`() {
        val ref = KTypeRef.typeParameter(NES("T"))
        assertNull(ref.packageName)
        ref.isTypeParameterRef.shouldBeTrue()
        assertEquals("T", ref.toString())
    }

    @Test
    fun `a flat type-parameter ref equals the typeParameter factory result`() {
        val flat = KTypeRef(null, NES("T"), isTypeParameterRef = true)
        val factory = KTypeRef.typeParameter(NES("T"))
        assertEquals(factory, flat)
        assertEquals(factory.hashCode(), flat.hashCode())
    }

    @Test
    fun `a type-parameter ref with a package is rejected with the invariant message`() {
        val error = assertThrows<IllegalArgumentException> {
            KTypeRef(NES("kotlin"), NES("T"), isTypeParameterRef = true)
        }
        assertEquals(
            "a type-parameter ref must have an empty package and a named type must have one; got " +
                "packageName='kotlin', isTypeParameterRef=true",
            error.message,
        )
    }

    @Test
    fun `a named ref without a package is rejected with the invariant message`() {
        val error = assertThrows<IllegalArgumentException> {
            KTypeRef(null, NES("T"))
        }
        assertEquals(
            "a type-parameter ref must have an empty package and a named type must have one; got " +
                "packageName='null', isTypeParameterRef=false",
            error.message,
        )
    }

    @Test
    fun `copying a non-invariant field keeps a type-parameter ref package-less`() {
        val ref = KTypeRef.typeParameter(NES("R")).copy(isNullable = true)
        ref.isTypeParameterRef.shouldBeTrue()
        assertNull(ref.packageName)
        ref.isNullable.shouldBeTrue()
        assertEquals(KTypeRef(null, NES("R"), isTypeParameterRef = true, isNullable = true), ref)
    }

    @Test
    fun `copying a non-invariant field keeps a named ref package`() {
        val ref = KTypeRef.INT.copy(overridesPrimitiveGenericSupertypeMember = true)
        assertEquals(NES("kotlin"), ref.packageName)
        ref.isTypeParameterRef.shouldBeFalse()
        assertNotEquals(KTypeRef.INT, ref)
    }

    @Test
    fun `a type-parameter ref with type arguments is rejected as higher-kinded`() {
        val error = assertThrows<IllegalArgumentException> {
            KTypeRef(null, NES("F"), typeArguments = [KTypeRef.INT], isTypeParameterRef = true)
        }
        assertEquals(
            "a type-parameter reference cannot carry type arguments (Kotlin has no higher-kinded types); got " +
                "F with 1 type argument(s)",
            error.message,
        )
        assertThrows<IllegalArgumentException> {
            KTypeRef.typeParameter(NES("F")).copy(typeArguments = [KTypeRef.INT])
        }
    }

    @Test
    fun `a Named shape builds the same ref as the flat bridge`() {
        val ref = KTypeRef(KTypeRef.Named(NES("com.example")), NES("Widget"))
        assertEquals(KTypeRef(NES("com.example"), NES("Widget")), ref)
        assertEquals(NES("com.example"), ref.packageName)
    }

    @Test
    fun `the TypeParam shape builds the same ref as typeParameter`() {
        val ref = KTypeRef(KTypeRef.TypeParam, NES("T"))
        assertEquals(KTypeRef.typeParameter(NES("T")), ref)
        ref.isTypeParameterRef.shouldBeTrue()
    }

    @Test
    fun `the flat bridge picks the Named shape for a packaged ref`() {
        assertEquals(KTypeRef.Named(NES("kotlin")), KTypeRef(NES("kotlin"), NES("Int")).shape)
        assertEquals(KTypeRef.TypeParam, KTypeRef.typeParameter(NES("T")).shape)
    }
}
