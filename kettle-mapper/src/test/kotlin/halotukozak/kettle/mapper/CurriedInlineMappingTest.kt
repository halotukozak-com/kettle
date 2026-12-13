package halotukozak.kettle.mapper

import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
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
            .mapped(KettleFeatures(curriedInline = true))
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
    fun `without the curriedInline feature only the flat method is mapped`() {
        val fn = KFunctionDecl(
            NES("body"),
            KTypeRef.UNIT,
            valueParameters = [KValueParam(NES("classes"), KTypeRef.STRING), KValueParam(NES("block"), BLOCK)],
        )
        val methods = KModule([KFileDecl(PKG, NES("Dsl.kt"), topLevelFunctions = [fn])])
            .mapped()
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods

        methods.map { it.name.toString() } shouldEqual ["body"]
        methods.filter { it.synthesis is Scala3CurriedInline }.shouldBeEmpty()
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
    fun `an extension function gets a curried twin that keeps its receiver`() {
        val twin = curried(
            KFunctionDecl(
                NES("tag"),
                KTypeRef.UNIT,
                extensionReceiver = KValueParam(NES("receiver"), KTypeRef.STRING),
                valueParameters = [
                    KValueParam(NES("name"), KTypeRef.STRING),
                    KValueParam(NES("block"), BLOCK),
                ],
            ),
        ).single()

        twin.receiverParam
            .shouldNotBeNull()
            .name
            .toString() shouldEqual "receiver"
        twin.params.map { it.name.toString() } shouldEqual ["name"]
    }

    @Test
    fun `an extension on a bounded type parameter gets a twin that keeps the type parameters and the receiver`() {
        val tag = KTypeRef(NES("kettle.sample"), NES("Tag"))
        val twin = curried(
            KFunctionDecl(
                NES("wrap"),
                KTypeRef.STRING,
                typeParameters = [KTypeParam(NES("T"), upperBounds = [tag])],
                extensionReceiver = KValueParam(NES("receiver"), KTypeRef.typeParameter(NES("T"))),
                valueParameters = [
                    KValueParam(NES("classes"), KTypeRef.STRING),
                    KValueParam(NES("block"), BLOCK),
                ],
            ),
        ).single()

        twin.typeParams.map { it.name.toString() } shouldEqual ["T"]
        twin.typeParams
            .single()
            .upperBound.simpleName
            .toString() shouldEqual "Tag"
        twin.receiverParam
            .shouldNotBeNull()
            .type.isTypeParamRef shouldEqual true
        twin.params.map { it.name.toString() } shouldEqual ["classes"]
    }

    @Test
    fun `every omitted-default overload that still ends in the lambda gets its own twin`() {
        val twins = curried(
            KFunctionDecl(
                NES("section"),
                KTypeRef.UNIT,
                valueParameters = [
                    KValueParam(NES("classes"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("count"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("block"), BLOCK),
                ],
            ),
        )

        twins.map { twin -> twin.params.map { it.name.toString() } }.toSet() shouldEqual
            setOf(["classes", "count"], ["classes"], ["count"])
    }

    @Test
    fun `an overload that omitted a defaulted lambda gets no twin on its other parameters`() {
        val twins = curried(
            KFunctionDecl(
                NES("body"),
                KTypeRef.UNIT,
                valueParameters = [
                    KValueParam(NES("classes"), KTypeRef.STRING),
                    KValueParam(NES("block"), BLOCK, hasDefault = true),
                ],
            ),
        )

        twins.map { twin -> (twin.synthesis as Scala3CurriedInline).trailing.name.toString() }.toSet() shouldEqual
            setOf("block")
    }

    @Test
    fun `an extension that is a member of a class gets no curried twin`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [
                KFunctionDecl(
                    NES("tag"),
                    KTypeRef.UNIT,
                    extensionReceiver = KValueParam(NES("receiver"), KTypeRef.STRING),
                    valueParameters = [
                        KValueParam(NES("name"), KTypeRef.STRING),
                        KValueParam(NES("block"), BLOCK),
                    ],
                ),
            ],
        )
        KModule([KFileDecl(PKG, NES("Holder.kt"), classes = [holder])])
            .mapped(KettleFeatures(curriedInline = true))
            .units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .filter { it.synthesis is Scala3CurriedInline }
            .shouldBeEmpty()
    }
}
