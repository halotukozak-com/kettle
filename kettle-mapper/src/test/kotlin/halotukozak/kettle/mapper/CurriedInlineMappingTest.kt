package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val BLOCK = KTypeRef(NES("kotlin"), NES("Function1"), typeArguments = [KTypeRef.STRING, KTypeRef.UNIT])

class CurriedInlineMappingTest {
    private fun methods(fn: KFunctionDecl): List<Scala3DefDef> =
        KModule([KFileDecl(PKG, NES("Dsl.kt"), topLevelFunctions = [fn])])
            .mapped()
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods

    private fun curried(fn: KFunctionDecl): List<Scala3DefDef> =
        methods(fn).filter { it.synthesis is Scala3CurriedInline }

    @Test
    fun `a function ending in a lambda gets a curried twin with the lambda in a second clause`() {
        val twin = curried(
            KFunctionDecl(
                NES("body"),
                KTypeRef.UNIT,
                valueParameters = [
                    KValueParam(NES("classes"), KTypeRef.STRING),
                    KValueParam(NES("block"), BLOCK),
                ],
            ),
        ).single()

        twin.params.map { it.name.toString() } shouldEqual ["classes"]
        (twin.synthesis as Scala3CurriedInline).trailing.name.toString() shouldEqual "block"
        twin.targetName.toString() shouldEqual "body\$curried"
    }

    @Test
    fun `a lone lambda parameter needs no curried twin`() {
        curried(
            KFunctionDecl(NES("run"), KTypeRef.UNIT, valueParameters = [KValueParam(NES("block"), BLOCK)]),
        ).shouldBeEmpty()
    }

    @Test
    fun `a function whose last parameter is not a lambda gets no curried twin`() {
        curried(
            KFunctionDecl(
                NES("plain"),
                KTypeRef.UNIT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.STRING),
                    KValueParam(NES("b"), KTypeRef.STRING),
                ],
            ),
        ).shouldBeEmpty()
    }

    @Test
    fun `an extension function gets no curried twin`() {
        curried(
            KFunctionDecl(
                NES("tag"),
                KTypeRef.UNIT,
                extensionReceiver = KValueParam(NES("receiver"), KTypeRef.STRING),
                valueParameters = [
                    KValueParam(NES("name"), KTypeRef.STRING),
                    KValueParam(NES("block"), BLOCK),
                ],
            ),
        ).shouldBeEmpty()
    }
}
