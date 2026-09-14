package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"

private val STRING_REF = KTypeRef("kotlin", "String")
private val INT_REF = KTypeRef("kotlin", "Int")

/**
 * Unit-level proof (no compiler) that 08-06 widened [Scala3TypeMapping] and [KotlinToScala3Mapper] to map
 * applied generic types (recursively, including through the BUILTINS table) and method-level type
 * parameters, while a genuinely higher-kinded reference (an applied TYPE-PARAMETER reference) stays
 * refused with a categorised [dev.kettle.model.intermediate.UnsupportedFeature].
 *
 * This does NOT prove anything about real TASTY bytes or a real scalac consumer --
 * [AppliedGenericShapeAcceptanceTest][dev.kettle.emitter.AppliedGenericShapeAcceptanceTest] and
 * [GenericSignatureAcceptanceTest][dev.kettle.plugin.GenericSignatureAcceptanceTest] cover that.
 */
class AppliedGenericMappingTest {
    private fun mapModule(module: KModule) = KotlinToScala3Mapper().map(module)

    @Test
    fun `an applied type maps with its arguments intact`() {
        val ref = KTypeRef(PKG, "Box", typeArguments = listOf(STRING_REF))
        val result = ref.toScala3()
        assertEquals(PKG, result.packageName)
        assertEquals("Box", result.simpleName)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), result.typeArguments)
    }

    @Test
    fun `a nested applied type maps recursively`() {
        val boxOfInt = KTypeRef(PKG, "Box", typeArguments = listOf(INT_REF))
        val boxOfBoxOfInt = KTypeRef(PKG, "Box", typeArguments = listOf(boxOfInt))
        val result = boxOfBoxOfInt.toScala3()
        assertEquals(
            "scala.Int",
            result.typeArguments
                .single()
                .typeArguments
                .single()
                .dottedName,
        )
    }

    @Test
    fun `an applied builtin keeps its arguments`() {
        val listOfInt = KTypeRef("kotlin.collections", "List", typeArguments = listOf(INT_REF))
        val result = listOfInt.toScala3()
        assertTrue(result.isApplied)
        assertEquals(listOf(Scala3TypeRef.INT), result.typeArguments)
    }

    @Test
    fun `a higher-kinded reference is refused with a category`() {
        val higherKinded =
            KTypeRef(packageName = "", simpleName = "F", typeArguments = listOf(INT_REF), isTypeParameterRef = true)
        assertNotNull(Scala3TypeMapping.unrepresentableReason(higherKinded))
        assertNotNull(Scala3TypeMapping.unrepresentableConstruct(higherKinded))
    }

    @Test
    fun `a function with an applied parameter type now maps`() {
        val boxOfString = KTypeRef(PKG, "Box", typeArguments = listOf(STRING_REF))
        val fn = KFunctionDecl("take", STRING_REF, valueParameters = listOf(KValueParam("b", boxOfString)))
        val module = KModule(listOf(KFileDecl(PKG, "Tops.kt", topLevelFunctions = listOf(fn))))
        val result = mapModule(module)

        assertTrue(result.unsupported.isEmpty(), "unsupported: ${result.unsupported}")
        val method =
            result.units
                .single()
                .unit.objectDef!!
                .methods
                .single { it.name == "take" }
        assertTrue(method.params[0].type.isApplied)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), method.params[0].type.typeArguments)
    }

    @Test
    fun `a function with its own type parameter now maps`() {
        val fn = KFunctionDecl("identity", KTypeRef.typeParameter("A"), typeParameters = listOf(KTypeParam("A")))
        val module = KModule(listOf(KFileDecl(PKG, "Tops.kt", topLevelFunctions = listOf(fn))))
        val result = mapModule(module)

        assertTrue(result.unsupported.isEmpty(), "unsupported: ${result.unsupported}")
        val method =
            result.units
                .single()
                .unit.objectDef!!
                .methods
                .single { it.name == "identity" }
        assertEquals(listOf("A"), method.typeParams.map { it.name })
    }

    @Test
    fun `a function with a higher-kinded parameter is still refused`() {
        val higherKinded =
            KTypeRef(packageName = "", simpleName = "F", typeArguments = listOf(STRING_REF), isTypeParameterRef = true)
        val fn = KFunctionDecl("take", STRING_REF, valueParameters = listOf(KValueParam("f", higherKinded)))
        val module = KModule(listOf(KFileDecl(PKG, "Tops.kt", topLevelFunctions = listOf(fn))))
        val result = mapModule(module)

        assertEquals(1, result.unsupported.size, "unsupported: ${result.unsupported}")
    }
}
