package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.companion"
private val ENVELOPE_REF = KTypeRef(PKG, "Envelope")
private val STRING_REF = KTypeRef("kotlin", "String")
private val INT_REF = KTypeRef("kotlin", "Int")

/**
 * Mapper level only: an `@JvmName`-renamed declaration (http4k's own `@JvmName("create") operator fun
 * invoke`) must be reachable from Scala under both the operator-alias name and its real compiled JVM name
 * -- mirrors [JvmAbiFactMappingTest]'s own hand-built-[KModule] shape, adding the alternate-name member.
 */
class JvmNameAlternateMemberTest {
    private fun mapModule(module: KModule) = module.mapped()

    private fun mapSingle(fn: KFunctionDecl): List<dev.kettle.model.scala3.Scala3DefDef> {
        val holder =
            KClassDecl(packageName = PKG, simpleName = "Envelope", shape = KPlainClass(), functions = listOf(fn))
        val file = KFileDecl(PKG, Name("Envelope.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units
            .single()
            .unit.classDef!!
            .methods
    }

    @Test
    fun `an JvmName-renamed operator invoke gets THREE members -- invoke, apply and its real name create`() {
        val invoke = KFunctionDecl(
            "invoke",
            ENVELOPE_REF,
            valueParameters = listOf(KValueParam("label", STRING_REF), KValueParam("size", INT_REF)),
            isOperator = true,
            jvmMethodName = "create",
        )
        val methods = mapSingle(invoke)

        assertEquals(listOf("invoke", "apply", "create"), methods.map { it.name })
        val primary = methods.single { it.name == "invoke" }
        val alias = methods.single { it.name == "apply" }
        val realName = methods.single { it.name == "create" }

        assertTrue(primary.synthesis !is Scala3OperatorAlias)
        assertEquals(Name("invoke"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
        assertTrue(
            realName.synthesis !is Scala3OperatorAlias,
            "the alternate-name member is a real, ordinarily-named member",
        )

        assertEquals("create", primary.jvmMethodName)
        assertEquals("create", alias.jvmMethodName)
        assertEquals("create", realName.jvmMethodName)

        assertEquals(primary.params, realName.params)
        assertEquals(primary.returnType, realName.returnType)
        assertEquals(primary.typeParams, realName.typeParams)
        assertEquals(primary.jvmOwnerInternalName, realName.jvmOwnerInternalName)
        assertEquals(primary.jvmOwnerIsStatic, realName.jvmOwnerIsStatic)
    }

    @Test
    fun `NEGATIVE CONTROL A -- no jvmMethodName divergence produces exactly TWO members, no third one`() {
        val invoke = KFunctionDecl(
            "invoke",
            ENVELOPE_REF,
            valueParameters = listOf(KValueParam("label", STRING_REF), KValueParam("size", INT_REF)),
            isOperator = true,
            jvmMethodName = null,
        )
        val methods = mapSingle(invoke)
        assertEquals(listOf("invoke", "apply"), methods.map { it.name })
    }

    @Test
    fun `NEGATIVE CONTROL B -- a non-operator function with no divergence produces exactly ONE member`() {
        val plainFactory = KFunctionDecl("plainFactory", ENVELOPE_REF, jvmMethodName = null)
        val methods = mapSingle(plainFactory)
        assertEquals(listOf("plainFactory"), methods.map { it.name })
    }

    @Test
    fun `NEGATIVE CONTROL C -- a NON-operator function's JvmName divergence still gets an alternate-name member`() {
        // The alternate-name mechanism is NOT gated on isOperator -- @JvmName divergence is independent of
        // the operator modifier.
        val sourceName = KFunctionDecl("sourceName", ENVELOPE_REF, isOperator = false, jvmMethodName = "realName")
        val methods = mapSingle(sourceName)
        assertEquals(listOf("sourceName", "realName"), methods.map { it.name })
        assertTrue(methods.single { it.name == "sourceName" }.synthesis !is Scala3OperatorAlias)
        assertTrue(methods.single { it.name == "realName" }.synthesis !is Scala3OperatorAlias)
    }
}
