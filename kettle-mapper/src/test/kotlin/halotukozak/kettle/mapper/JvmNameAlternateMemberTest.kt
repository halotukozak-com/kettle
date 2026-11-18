package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.companion")
private val ENVELOPE_REF = KTypeRef(PKG, NES("Envelope"))

/**
 * Mapper level only: an `@JvmName`-renamed declaration (http4k's own `@JvmName("create") operator fun
 * invoke`) must be reachable from Scala under both the operator-alias name and its real compiled JVM name
 * -- mirrors [JvmAbiFactMappingTest]'s own hand-built-[KModule] shape, adding the alternate-name member.
 */
class JvmNameAlternateMemberTest {
    private fun mapSingle(fn: KFunctionDecl): List<halotukozak.kettle.model.scala3.Scala3DefDef> {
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
            .unit.classDef
            .shouldNotBeNull()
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

        methods.map { it.name.toString() } shouldEqual listOf("invoke", "apply", "create")
        val primary = methods.single { it.name == NES("invoke") }
        val alias = methods.single { it.name == NES("apply") }
        val realName = methods.single { it.name == NES("create") }

        (primary.synthesis is Scala3OperatorAlias).shouldBeFalse()
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldEqual NES("invoke")
        (realName.synthesis is Scala3OperatorAlias).shouldBeFalse()

        primary.jvmMethodName shouldEqual NES("create")
        alias.jvmMethodName shouldEqual NES("create")
        realName.jvmMethodName shouldEqual NES("create")

        realName.params shouldEqual primary.params
        realName.returnType shouldEqual primary.returnType
        realName.typeParams shouldEqual primary.typeParams
        realName.jvmOwnerInternalName shouldEqual primary.jvmOwnerInternalName
        realName.jvmOwnerIsStatic shouldEqual primary.jvmOwnerIsStatic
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
        methods.map { it.name.toString() } shouldEqual listOf("invoke", "apply")
    }

    @Test
    fun `NEGATIVE CONTROL B -- a non-operator function with no divergence produces exactly ONE member`() {
        val plainFactory = KFunctionDecl(NES("plainFactory"), ENVELOPE_REF, jvmMethodName = null)
        val methods = mapSingle(plainFactory)
        methods.map { it.name.toString() } shouldEqual listOf("plainFactory")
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
        methods.map { it.name.toString() } shouldEqual listOf("sourceName", "realName")
        (methods.single { it.name == NES("sourceName") }.synthesis is Scala3OperatorAlias).shouldBeFalse()
        (methods.single { it.name == NES("realName") }.synthesis is Scala3OperatorAlias).shouldBeFalse()
    }
}
