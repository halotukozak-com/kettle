package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.companion"
private val SIGNAL_REF = KTypeRef(PKG, "Signal")

/**
 * Mapper level only: proves `KPropertyDecl.jvmGetterName`/`.jvmFieldName` and `KFunctionDecl.jvmMethodName`
 * survive `KotlinToScala3Mapper` into `Scala3ValDef`/`Scala3DefDef`, including inheritance through the
 * operator-alias `primary.copy`.
 */
class JvmAbiFactMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a JvmField-hoisted property keeps its null getter and its real field name through mapProperty`() {
        val ready = KPropertyDecl(name = "READY", type = SIGNAL_REF, jvmGetterName = null, jvmFieldName = "READY")
        val holder =
            KClassDecl(packageName = PKG, simpleName = "Signal", shape = KPlainClass(), properties = listOf(ready))
        val file = KFileDecl(PKG, Name("Signal.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val valDef = result.units
            .single()
            .unit.classDef!!
            .values
            .single { it.name == "READY" }
        assertNull(valDef.jvmGetterName)
        assertEquals("READY", valDef.jvmFieldName)
    }

    @Test
    fun `an ordinary property carries both its real getter and its real field name through mapProperty`() {
        val plain = KPropertyDecl(name = "plain", type = SIGNAL_REF, jvmGetterName = "getPlain", jvmFieldName = "plain")
        val holder =
            KClassDecl(packageName = PKG, simpleName = "Signal", shape = KPlainClass(), properties = listOf(plain))
        val file = KFileDecl(PKG, Name("Signal.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val valDef = result.units
            .single()
            .unit.classDef!!
            .values
            .single { it.name == "plain" }
        assertEquals("getPlain", valDef.jvmGetterName)
        assertEquals("plain", valDef.jvmFieldName)
    }

    @Test
    fun `an JvmName-renamed operator invoke carries jvmMethodName on both the primary DefDef and its apply alias`() {
        val invoke = KFunctionDecl(
            "invoke",
            SIGNAL_REF,
            isOperator = true,
            jvmMethodName = "create",
        )
        val holder =
            KClassDecl(packageName = PKG, simpleName = "Envelope", shape = KPlainClass(), functions = listOf(invoke))
        val file = KFileDecl(PKG, Name("Envelope.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        val primary = methods.single { it.name == "invoke" }
        val alias = methods.single { it.name == "apply" }
        assertEquals("create", primary.jvmMethodName)
        assertEquals("create", alias.jvmMethodName)
        assertEquals(Name("invoke"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
    }

    @Test
    fun `a plain function with no real-name divergence keeps jvmMethodName null`() {
        val plainFactory = KFunctionDecl("plainFactory", SIGNAL_REF, jvmMethodName = null)
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = "Envelope",
                shape = KPlainClass(),
                functions = listOf(plainFactory),
            )
        val file = KFileDecl(PKG, Name("Envelope.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertNull(methods.single { it.name == "plainFactory" }.jvmMethodName)
    }
}
