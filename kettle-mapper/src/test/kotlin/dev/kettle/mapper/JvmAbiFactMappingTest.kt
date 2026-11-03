package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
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

private val PKG = Name("kettle.companion")
private val SIGNAL_REF = KTypeRef(PKG, Name("Signal"))

/**
 * Mapper level only: proves `KPropertyDecl.jvmGetterName`/`.jvmFieldName` and `KFunctionDecl.jvmMethodName`
 * survive `KotlinToScala3Mapper` into `Scala3ValDef`/`Scala3DefDef`, including inheritance through the
 * operator-alias `primary.copy`.
 */
class JvmAbiFactMappingTest {
    @Test
    fun `a JvmField-hoisted property keeps its null getter and its real field name through mapProperty`() {
        val ready = KPropertyDecl(name = Name("READY"), type = SIGNAL_REF, jvmGetterName = null, jvmFieldName = Name("READY"))
        val holder = KClassDecl(packageName = PKG, simpleName = Name("Signal"), shape = KPlainClass(), properties = [ready])
        val file = KFileDecl(PKG, Name("Signal.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val valDef = result.units
            .single()
            .unit.classDef!!
            .values
            .single { it.name == Name("READY" )}
        assertNull(valDef.jvmGetterName)
        assertEquals(Name("READY"), valDef.jvmFieldName)
    }

    @Test
    fun `an ordinary property carries both its real getter and its real field name through mapProperty`() {
        val plain =
            KPropertyDecl(name = Name("plain"), type = SIGNAL_REF, jvmGetterName = Name("getPlain"), jvmFieldName = Name("plain"))
        val holder = KClassDecl(packageName = PKG, simpleName = Name("Signal"), shape = KPlainClass(), properties = [plain])
        val file = KFileDecl(PKG, Name("Signal.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val valDef = result.units
            .single()
            .unit.classDef!!
            .values
            .single { it.name == Name("plain" )}
        assertEquals(Name("getPlain"), valDef.jvmGetterName)
        assertEquals(Name("plain"), valDef.jvmFieldName)
    }

    @Test
    fun `an JvmName-renamed operator invoke carries jvmMethodName on both the primary DefDef and its apply alias`() {
        val invoke = KFunctionDecl(
            Name("invoke"),
            SIGNAL_REF,
            isOperator = true,
            jvmMethodName = Name("create"),
        )
        val holder = KClassDecl(packageName = PKG, simpleName = Name("Envelope"), shape = KPlainClass(), functions = [invoke])
        val file = KFileDecl(PKG, Name("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        val primary = methods.single { it.name == Name("invoke" )}
        val alias = methods.single { it.name == Name("apply" )}
        assertEquals(Name("create"), primary.jvmMethodName)
        assertEquals(Name("create"), alias.jvmMethodName)
        assertEquals(Name("invoke"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
    }

    @Test
    fun `a plain function with no real-name divergence keeps jvmMethodName null`() {
        val plainFactory = KFunctionDecl(Name("plainFactory"), SIGNAL_REF, jvmMethodName = null)
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = Name("Envelope"),
            shape = KPlainClass(),
            functions = [plainFactory],
        )
        val file = KFileDecl(PKG, Name("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertNull(methods.single { it.name == Name("plainFactory" )}.jvmMethodName)
    }
}
