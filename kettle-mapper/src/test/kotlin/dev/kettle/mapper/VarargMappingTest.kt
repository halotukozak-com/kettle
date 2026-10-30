package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val STRING_REF = KTypeRef("kotlin", "String")
private val INT_REF = KTypeRef("kotlin", "Int")
private val PAIR_OF_STRING_INT = KTypeRef("kotlin", "Pair", typeArguments = listOf(STRING_REF, INT_REF))
private val ARRAY_OF_STRING = KTypeRef("kotlin", "Array", typeArguments = listOf(STRING_REF))
private val ARRAY_OF_PAIR = KTypeRef("kotlin", "Array", typeArguments = listOf(PAIR_OF_STRING_INT))
private val INT_ARRAY = KTypeRef("kotlin", "IntArray")

/**
 * Mapper-level coverage only: hand-built [KModule] fixtures run straight through [KotlinToScala3Mapper],
 * no TASTY bytes and no scalac (`RepeatedParamShapeAcceptanceTest` covers the pickled/scalac side).
 * Mirrors `DefaultArgumentMappingTest`'s harness idiom.
 */
class VarargMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    private fun mapHolder(fn: KFunctionDecl, holderName: String = "Holder"): MappedModule {
        val holder =
            KClassDecl(packageName = PKG, simpleName = holderName, shape = KPlainClass(), functions = listOf(fn))
        val file = KFileDecl(PKG, Name("$holderName.kt"), classes = listOf(holder))
        return mapModule(KModule(listOf(file)))
    }

    private fun MappedModule.methods(): List<Scala3DefDef> = units
        .single()
        .unit.classDef!!
        .methods

    @Test
    fun `a trailing vararg of a concrete reference element type maps with isVararg true`() {
        val fn = KFunctionDecl(
            "echo",
            INT_REF,
            valueParameters = listOf(KValueParam("parts", ARRAY_OF_STRING, varargElementType = STRING_REF)),
        )
        val result = mapHolder(fn)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val param = result
            .methods()
            .single { it.name == "echo" }
            .params
            .single()
        assertTrue(param.isVararg)
        assertEquals(Scala3TypeRef.array(Scala3TypeRef("java.lang", "String")), param.type)
    }

    @Test
    fun `a trailing vararg of a parametrized element type maps with isVararg true and the applied element preserved`() {
        val fn = KFunctionDecl(
            "echoPairs",
            INT_REF,
            valueParameters = listOf(KValueParam("pairs", ARRAY_OF_PAIR, varargElementType = PAIR_OF_STRING_INT)),
        )
        val result = mapHolder(fn)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val param = result
            .methods()
            .single { it.name == "echoPairs" }
            .params
            .single()
        assertTrue(param.isVararg)
        assertEquals(
            "Pair",
            param.type.typeArguments
                .single()
                .simpleName,
        )
    }

    @Test
    fun `an ordinary Array parameter at the same position maps with isVararg false and the same Array type`() {
        val fn = KFunctionDecl(
            "countArray",
            INT_REF,
            valueParameters = listOf(KValueParam("parts", ARRAY_OF_STRING)),
        )
        val result = mapHolder(fn)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val param = result
            .methods()
            .single { it.name == "countArray" }
            .params
            .single()
        assertFalse(param.isVararg)
        assertEquals(Scala3TypeRef.array(Scala3TypeRef("java.lang", "String")), param.type)
    }

    @Test
    fun `a non-last vararg is refused, absent from the mapped output, with a located diagnostic`() {
        val fn = KFunctionDecl(
            "leadingVararg",
            INT_REF,
            valueParameters = listOf(
                KValueParam("parts", ARRAY_OF_STRING, varargElementType = STRING_REF),
                KValueParam("tail", INT_REF),
            ),
        )
        val result = mapHolder(fn)
        assertTrue(result.methods().none { it.name == "leadingVararg" }, "leadingVararg must not be mapped")
        assertEquals(1, result.unsupported.size)
        val diagnostic = result.diagnostics.single()
        assertTrue(diagnostic.contains("leadingVararg"), "diagnostic: $diagnostic")
        assertTrue(diagnostic.contains("not the last parameter"), "diagnostic: $diagnostic")
    }

    @Test
    fun `a primitive-element vararg is refused, absent from the mapped output, with a located diagnostic`() {
        val fn = KFunctionDecl(
            "sum",
            INT_REF,
            valueParameters = listOf(KValueParam("xs", INT_ARRAY, varargElementType = INT_REF)),
        )
        val result = mapHolder(fn)
        assertTrue(result.methods().none { it.name == "sum" }, "sum must not be mapped")
        assertEquals(1, result.unsupported.size)
        val diagnostic = result.diagnostics.single()
        assertTrue(diagnostic.contains("sum"), "diagnostic: $diagnostic")
        assertTrue(diagnostic.contains("JVM-primitive element type"), "diagnostic: $diagnostic")
    }
}
