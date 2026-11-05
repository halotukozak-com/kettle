package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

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
    @Test
    fun `an applied type maps with its arguments intact`() {
        val ref = KTypeRef(PKG, NES("Box"), typeArguments = [KTypeRef.STRING])
        val result = ref.toScala3()
        assertEquals(PKG, result.packageName)
        assertEquals(NES("Box"), result.simpleName)
        assertEquals([Scala3TypeRef.STRING], result.typeArguments)
    }

    @Test
    fun `a nested applied type maps recursively`() {
        val boxOfInt = KTypeRef(PKG, NES("Box"), typeArguments = [KTypeRef.INT])
        val boxOfBoxOfInt = KTypeRef(PKG, NES("Box"), typeArguments = [boxOfInt])
        val result = boxOfBoxOfInt.toScala3()
        assertEquals(
            NES("scala.Int"),
            result.typeArguments
                .single()
                .typeArguments
                .single()
                .dottedName,
        )
    }

    @Test
    fun `an applied builtin keeps its arguments`() {
        val listOfInt =
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.INT])
        val result = listOfInt.toScala3()
        assertTrue(result.isApplied)
        assertEquals([Scala3TypeRef.INT], result.typeArguments)
    }

    @Test
    fun `a higher-kinded reference is refused with a category`() {
        val higherKinded = KTypeRef(
            packageName = null,
            simpleName = NES("F"),
            typeArguments = [KTypeRef.INT],
            isTypeParameterRef = true,
        )
        assertNotNull(Scala3TypeMapping.unrepresentableReason(higherKinded))
        assertNotNull(Scala3TypeMapping.unrepresentableConstruct(higherKinded))
    }

    @Test
    fun `a function with an applied parameter type now maps`() {
        val boxOfString = KTypeRef(PKG, NES("Box"), typeArguments = [KTypeRef.STRING])
        val fn =
            KFunctionDecl(
                NES("take"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("b"), boxOfString)],
            )
        val module = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])])
        val result = module.mapped()

        assertTrue(result.unsupported.isEmpty(), "unsupported: ${result.unsupported}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("take") }
        assertTrue(method.params[0].type.isApplied)
        assertEquals([Scala3TypeRef.STRING], method.params[0].type.typeArguments)
    }

    @Test
    fun `a function with its own type parameter now maps`() {
        val fn =
            KFunctionDecl(
                NES("identity"),
                KTypeRef.typeParameter(NES("A")),
                typeParameters = [KTypeParam(NES("A"))],
            )
        val module = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])])
        val result = module.mapped()

        assertTrue(result.unsupported.isEmpty(), "unsupported: ${result.unsupported}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("identity") }
        assertEquals([NES("A")], method.typeParams.map { it.name })
    }

    @Test
    fun `a function with a higher-kinded parameter is still refused`() {
        val higherKinded = KTypeRef(
            packageName = null,
            simpleName = NES("F"),
            typeArguments = [KTypeRef.STRING],
            isTypeParameterRef = true,
        )
        val fn =
            KFunctionDecl(
                NES("take"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("f"), higherKinded)],
            )
        val module = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])])
        val result = module.mapped()

        assertEquals(1, result.unsupported.size, "unsupported: ${result.unsupported}")
    }
}
