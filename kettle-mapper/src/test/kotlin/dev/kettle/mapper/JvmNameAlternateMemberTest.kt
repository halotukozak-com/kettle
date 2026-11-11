package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.companion")
private val ENVELOPE_REF = KTypeRef(PKG, NES("Envelope"))

/**
 * Mapper level only: an `@JvmName`-renamed declaration (http4k's own `@JvmName("create") operator fun
 * invoke`) must be reachable from Scala under both the operator-alias name and its real compiled JVM name
 * -- mirrors [JvmAbiFactMappingTest]'s own hand-built-[KModule] shape, adding the alternate-name member.
 */
class JvmNameAlternateMemberTest {
    private fun mapSingle(fn: KFunctionDecl): List<dev.kettle.model.scala3.Scala3DefDef> {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Envelope"),
            shape = KPlainClass(),
            functions = [fn],
        )
        val file = KFileDecl(PKG, NES("Envelope.kt"), classes = [holder])
        val result = KModule([file]).mapped()
        result.diagnostics.shouldBeEmpty()
        return result.units
            .single()
            .unit.classDef!!
            .methods
    }

    @Test
    fun `an JvmName-renamed operator invoke gets THREE members -- invoke, apply and its real name create`() {
        val invoke = KFunctionDecl(
            NES("invoke"),
            ENVELOPE_REF,
            valueParameters = [
                KValueParam(
                    NES("label"),
                    KTypeRef.STRING,
                ),
                KValueParam(NES("size"), KTypeRef.INT),
            ],
            isOperator = true,
            jvmMethodName = NES("create"),
        )
        val methods = mapSingle(invoke)

        assertEquals(listOf("invoke", "apply", "create"), methods.map { it.name.toString() })
        val primary = methods.single { it.name == NES("invoke") }
        val alias = methods.single { it.name == NES("apply") }
        val realName = methods.single { it.name == NES("create") }

        (primary.synthesis is Scala3OperatorAlias).shouldBeFalse()
        assertEquals(NES("invoke"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
        withClue("the alternate-name member is a real, ordinarily-named member") {
            (realName.synthesis is Scala3OperatorAlias).shouldBeFalse()
        }

        assertEquals(NES("create"), primary.jvmMethodName)
        assertEquals(NES("create"), alias.jvmMethodName)
        assertEquals(NES("create"), realName.jvmMethodName)

        assertEquals(primary.params, realName.params)
        assertEquals(primary.returnType, realName.returnType)
        assertEquals(primary.typeParams, realName.typeParams)
        assertEquals(primary.jvmOwnerInternalName, realName.jvmOwnerInternalName)
        assertEquals(primary.jvmOwnerIsStatic, realName.jvmOwnerIsStatic)
    }

    @Test
    fun `NEGATIVE CONTROL A -- no jvmMethodName divergence produces exactly TWO members, no third one`() {
        val invoke = KFunctionDecl(
            NES("invoke"),
            ENVELOPE_REF,
            valueParameters = [
                KValueParam(
                    NES("label"),
                    KTypeRef.STRING,
                ),
                KValueParam(NES("size"), KTypeRef.INT),
            ],
            isOperator = true,
            jvmMethodName = null,
        )
        val methods = mapSingle(invoke)
        assertEquals(listOf("invoke", "apply"), methods.map { it.name.toString() })
    }

    @Test
    fun `NEGATIVE CONTROL B -- a non-operator function with no divergence produces exactly ONE member`() {
        val plainFactory = KFunctionDecl(NES("plainFactory"), ENVELOPE_REF, jvmMethodName = null)
        val methods = mapSingle(plainFactory)
        assertEquals(listOf("plainFactory"), methods.map { it.name.toString() })
    }

    @Test
    fun `NEGATIVE CONTROL C -- a NON-operator function's JvmName divergence still gets an alternate-name member`() {
        // The alternate-name mechanism is NOT gated on isOperator -- @JvmName divergence is independent of
        // the operator modifier.
        val sourceName = KFunctionDecl(
            NES("sourceName"),
            ENVELOPE_REF,
            isOperator = false,
            jvmMethodName = NES("realName"),
        )
        val methods = mapSingle(sourceName)
        assertEquals(listOf("sourceName", "realName"), methods.map { it.name.toString() })
        (methods.single { it.name == NES("sourceName") }.synthesis is Scala3OperatorAlias).shouldBeFalse()
        (methods.single { it.name == NES("realName") }.synthesis is Scala3OperatorAlias).shouldBeFalse()
    }
}
