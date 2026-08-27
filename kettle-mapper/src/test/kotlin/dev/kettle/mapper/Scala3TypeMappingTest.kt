package dev.kettle.mapper

import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Scala3TypeMappingTest {
    @Test
    fun `kotlin Int maps to scala Int`() {
        val result = Scala3TypeMapping.toScala3(KTypeRef("kotlin", "Int"))
        assertEquals(Scala3TypeRef("scala", "Int"), result)
    }

    @Test
    fun `kotlin Any maps to the shared OBJECT constant`() {
        val result = Scala3TypeMapping.toScala3(KTypeRef("kotlin", "Any"))
        assertEquals(Scala3TypeRef.OBJECT, result)
    }

    @Test
    fun `kotlin String maps to java lang String`() {
        val result = Scala3TypeMapping.toScala3(KTypeRef("kotlin", "String"))
        assertEquals(Scala3TypeRef("java.lang", "String"), result)
    }

    @Test
    fun `every builtin maps to its documented Scala 3 target`() {
        val expected =
            mapOf(
                "kotlin.Any" to "java.lang.Object",
                "kotlin.Unit" to "scala.Unit",
                "kotlin.Nothing" to "scala.Nothing",
                "kotlin.Int" to "scala.Int",
                "kotlin.Long" to "scala.Long",
                "kotlin.Short" to "scala.Short",
                "kotlin.Byte" to "scala.Byte",
                "kotlin.Boolean" to "scala.Boolean",
                "kotlin.Char" to "scala.Char",
                "kotlin.Float" to "scala.Float",
                "kotlin.Double" to "scala.Double",
                "kotlin.String" to "java.lang.String",
                "kotlin.CharSequence" to "java.lang.CharSequence",
            )
        assertEquals(expected.keys, Scala3TypeMapping.builtinNames, "the builtin table drifted")
        expected.forEach { (kotlinName, scalaName) ->
            val ref = KTypeRef(kotlinName.substringBeforeLast('.'), kotlinName.substringAfterLast('.'))
            assertEquals(scalaName, Scala3TypeMapping.toScala3(ref).dottedName, "mapping for $kotlinName")
        }
    }

    @Test
    fun `user type maps identity`() {
        val result = Scala3TypeMapping.toScala3(KTypeRef("com.example", "Widget"))
        assertEquals(Scala3TypeRef("com.example", "Widget"), result)
    }

    @Test
    fun `type parameter reference maps to typeParam`() {
        val result = Scala3TypeMapping.toScala3(KTypeRef.typeParameter("T"))
        assertEquals(Scala3TypeRef.typeParam("T"), result)
        assertTrue(result.isTypeParamRef)
        assertEquals("", result.packageName)
    }

    @Test
    fun `nullability is discarded`() {
        val nullable = Scala3TypeMapping.toScala3(KTypeRef("kotlin", "Int", isNullable = true))
        val nonNullable = Scala3TypeMapping.toScala3(KTypeRef("kotlin", "Int", isNullable = false))
        assertEquals(nonNullable, nullable)
    }

    // 08-06: an ordinary applied type now maps recursively instead of being refused -- the pickler's
    // APPLIEDtpt writer (appliedType()) was already there and 08-03 measured the signature-position shape.
    @Test
    fun `applied generic type maps with its argument mapped recursively`() {
        val ref = KTypeRef("kotlin.collections", "List", typeArguments = listOf(KTypeRef("kotlin", "String")))
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = Scala3TypeMapping.toScala3(ref)
        assertEquals("kotlin.collections", result.packageName)
        assertEquals("List", result.simpleName)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), result.typeArguments)
        assertTrue(result.isApplied)
    }

    // 08-06: higher-kinded types (an applied TYPE-PARAMETER reference such as `F<A>`) remain refused --
    // Scala3TreePickler.requireSupportedReference has no measured TASTY form for them.
    @Test
    fun `a higher-kinded reference is still unrepresentable`() {
        val ref = KTypeRef(packageName = "", simpleName = "F", typeArguments = listOf(KTypeRef("kotlin", "Int")), isTypeParameterRef = true)
        val reason = Scala3TypeMapping.unrepresentableReason(ref)
        assertTrue(reason != null && reason.contains("higher-kinded type"))
        assertThrows(IllegalArgumentException::class.java) { Scala3TypeMapping.toScala3(ref) }
    }

    @Test
    fun `nested-class dotted simple name is unrepresentable`() {
        val ref = KTypeRef("com.example", "Outer.Inner")
        val reason = Scala3TypeMapping.unrepresentableReason(ref)
        assertTrue(reason != null && reason.contains("nested-class reference"))
    }

    @Test
    fun `representable references have no reason`() {
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef("kotlin", "Any")))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef("com.example", "Widget")))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef.typeParameter("T")))
    }

    @Test
    fun `toScala3 throws for an unrepresentable reference`() {
        val ref = KTypeRef("com.example", "Outer.Inner")
        assertThrows(IllegalArgumentException::class.java) { Scala3TypeMapping.toScala3(ref) }
        assertFalse(Scala3TypeMapping.unrepresentableReason(ref) == null)
    }
}
