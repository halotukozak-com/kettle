package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val PAIR_OF_STRING_INT =
    KTypeRef(NES("kotlin"), NES("Pair"), typeArguments = [KTypeRef.STRING, KTypeRef.INT])
private val ARRAY_OF_STRING =
    KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STRING])
private val ARRAY_OF_PAIR =
    KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [PAIR_OF_STRING_INT])
private val INT_ARRAY = KTypeRef(NES("kotlin"), NES("IntArray"))

/**
 * Mapper-level coverage only: hand-built [KModule] fixtures run straight through [KotlinToScala3Mapper],
 * no TASTY bytes and no scalac (`RepeatedParamShapeAcceptanceTest` covers the pickled/scalac side).
 * Mirrors `DefaultArgumentMappingTest`'s harness idiom.
 */
class VarargMappingTest {
    private fun mapHolder(fn: KFunctionDecl, holderName: String = "Holder"): MappedModule {
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES(holderName),
                shape = KPlainClass(),
                functions = [fn],
            )
        val file = KFileDecl(PKG, NES("$holderName.kt"), classes = [holder])
        return KModule([file]).mapped()
    }

    private fun MappedModule.methods(): List<Scala3DefDef> = units
        .single()
        .unit.classDef!!
        .methods

    @Test
    fun `a trailing vararg of a concrete reference element type maps with isVararg true`() {
        val fn = KFunctionDecl(
            NES("echo"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(
                    NES("parts"),
                    ARRAY_OF_STRING,
                    varargElementType = KTypeRef.STRING,
                ),
            ],
        )
        val result = mapHolder(fn)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val param = result
            .methods()
            .single { it.name == NES("echo") }
            .params
            .single()
        assertTrue(param.isVararg)
        assertEquals(Scala3TypeRef.array(Scala3TypeRef.STRING), param.type)
    }

    @Test
    fun `a trailing vararg of a parametrized element type maps with isVararg true and the applied element preserved`() {
        val fn = KFunctionDecl(
            NES("echoPairs"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(
                    NES("pairs"),
                    ARRAY_OF_PAIR,
                    varargElementType = PAIR_OF_STRING_INT,
                ),
            ],
        )
        val result = mapHolder(fn)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val param = result
            .methods()
            .single { it.name == NES("echoPairs") }
            .params
            .single()
        assertTrue(param.isVararg)
        assertEquals(
            NES("Pair"),
            param.type.typeArguments
                .single()
                .simpleName,
        )
    }

    @Test
    fun `an ordinary Array parameter at the same position maps with isVararg false and the same Array type`() {
        val fn = KFunctionDecl(
            NES("countArray"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("parts"), ARRAY_OF_STRING)],
        )
        val result = mapHolder(fn)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val param = result
            .methods()
            .single { it.name == NES("countArray") }
            .params
            .single()
        assertFalse(param.isVararg)
        assertEquals(Scala3TypeRef.array(Scala3TypeRef.STRING), param.type)
    }

    @Test
    fun `a non-last vararg is refused, absent from the mapped output, with a located diagnostic`() {
        val fn = KFunctionDecl(
            NES("leadingVararg"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(NES("parts"), ARRAY_OF_STRING, varargElementType = KTypeRef.STRING),
                KValueParam(NES("tail"), KTypeRef.INT),
            ],
        )
        val result = mapHolder(fn)
        assertTrue(
            result.methods().none { it.name == NES("leadingVararg") },
            "leadingVararg must not be mapped",
        )
        assertEquals(1, result.unsupported.size)
        val diagnostic = result.diagnostics.single()
        assertTrue(diagnostic.contains("leadingVararg"), "diagnostic: $diagnostic")
        assertTrue(diagnostic.contains("not the last parameter"), "diagnostic: $diagnostic")
    }

    @Test
    fun `a primitive-element vararg is refused, absent from the mapped output, with a located diagnostic`() {
        val fn = KFunctionDecl(
            NES("sum"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("xs"), INT_ARRAY, varargElementType = KTypeRef.INT)],
        )
        val result = mapHolder(fn)
        assertTrue(result.methods().none { it.name == NES("sum") }, "sum must not be mapped")
        assertEquals(1, result.unsupported.size)
        val diagnostic = result.diagnostics.single()
        assertTrue(diagnostic.contains("sum"), "diagnostic: $diagnostic")
        assertTrue(diagnostic.contains("JVM-primitive element type"), "diagnostic: $diagnostic")
    }
}
