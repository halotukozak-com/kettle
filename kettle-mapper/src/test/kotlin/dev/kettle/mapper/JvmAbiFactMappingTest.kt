package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.companion")
private val SIGNAL_REF = KTypeRef(PKG, NES("Signal"))

/**
 * Mapper level only: proves `KPropertyDecl.jvmGetterName`/`.jvmFieldName` and `KFunctionDecl.jvmMethodName`
 * survive `KotlinToScala3Mapper` into `Scala3ValDef`/`Scala3DefDef`, including inheritance through the
 * operator-alias `primary.copy`.
 */
class JvmAbiFactMappingTest {
    @Test
    fun `a JvmField-hoisted property keeps its null getter and its real field name through mapProperty`() {
        val ready =
            KPropertyDecl(
                name = NES("READY"),
                type = SIGNAL_REF,
                jvmGetterName = null,
                jvmFieldName = NES("READY"),
            )
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Signal"),
                shape = KPlainClass(),
                properties = [ready],
            )
        val file = KFileDecl(PKG, NES("Signal.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val valDef = result.units
            .single()
            .unit.classDef!!
            .values
            .single { it.name == NES("READY") }
        assertNull(valDef.jvmGetterName)
        assertEquals(NES("READY"), valDef.jvmFieldName)
    }

    @Test
    fun `an ordinary property carries both its real getter and its real field name through mapProperty`() {
        val plain =
            KPropertyDecl(
                name = NES("plain"),
                type = SIGNAL_REF,
                jvmGetterName = NES("getPlain"),
                jvmFieldName = NES("plain"),
            )
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Signal"),
                shape = KPlainClass(),
                properties = [plain],
            )
        val file = KFileDecl(PKG, NES("Signal.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val valDef = result.units
            .single()
            .unit.classDef!!
            .values
            .single { it.name == NES("plain") }
        assertEquals(NES("getPlain"), valDef.jvmGetterName)
        assertEquals(NES("plain"), valDef.jvmFieldName)
    }

    @Test
    fun `an JvmName-renamed operator invoke carries jvmMethodName on both the primary DefDef and its apply alias`() {
        val invoke = KFunctionDecl(
            NES("invoke"),
            SIGNAL_REF,
            isOperator = true,
            jvmMethodName = NES("create"),
        )
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Envelope"),
                shape = KPlainClass(),
                functions = [invoke],
            )
        val file = KFileDecl(PKG, NES("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        val primary = methods.single { it.name == NES("invoke") }
        val alias = methods.single { it.name == NES("apply") }
        assertEquals(NES("create"), primary.jvmMethodName)
        assertEquals(NES("create"), alias.jvmMethodName)
        assertEquals(NES("invoke"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
    }

    @Test
    fun `a plain function with no real-name divergence keeps jvmMethodName null`() {
        val plainFactory = KFunctionDecl(NES("plainFactory"), SIGNAL_REF, jvmMethodName = null)
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Envelope"),
            shape = KPlainClass(),
            functions = [plainFactory],
        )
        val file = KFileDecl(PKG, NES("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertNull(methods.single { it.name == NES("plainFactory") }.jvmMethodName)
    }
}
