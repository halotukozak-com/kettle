package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val METERS_REF =
    KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)
private val RESULT_REF = KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
private val STRING_ARRAY_REF = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STRING])

class NonIdentifierNameCombinationsTest {
    private fun topLevel(vararg functions: KFunctionDecl) =
        KModule([KFileDecl(PKG, NES("Names.kt"), topLevelFunctions = functions.toList())]).mapped()

    private fun varargParam() = KValueParam(NES("parts"), STRING_ARRAY_REF, varargElementType = KTypeRef.STRING)

    @Test
    fun `a non-identifier name with a last vararg maps with a repeated parameter`() {
        val result = topLevel(KFunctionDecl(NES("join all"), KTypeRef.STRING, valueParameters = [varargParam()]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.name.toString() shouldEqual "join all"
        method.params
            .single()
            .isVararg
            .shouldBeTrue()
    }

    @Test
    fun `a non-identifier name on a class member with a vararg maps without a diagnostic`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [KFunctionDecl(NES("join all"), KTypeRef.STRING, valueParameters = [varargParam()])],
        )
        val result = KModule([KFileDecl(PKG, NES("Holder.kt"), classes = [holder])]).mapped()

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldContain
            "join all"
    }

    @Test
    fun `a non-identifier name with a value-class parameter maps with the mangled host`() {
        val result = topLevel(
            KFunctionDecl(NES("add meters"), KTypeRef.INT, valueParameters = [KValueParam(NES("m"), METERS_REF)]),
        )

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.valueClassMangledHost.shouldBeTrue()
        method.params.single().type shouldEqual Scala3TypeRef(PKG, NES("Meters"))
    }

    @Test
    fun `a non-identifier name with a value-class receiver maps with the mangled host`() {
        val result = topLevel(
            KFunctionDecl(NES("double it"), KTypeRef.DOUBLE, extensionReceiver = KValueParam(NES("self"), METERS_REF)),
        )

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
            .valueClassMangledHost
            .shouldBeTrue()
    }

    @Test
    fun `a non-identifier name with a direct Result parameter and return maps with the box bridges`() {
        val result = topLevel(
            KFunctionDecl(NES("try it"), RESULT_REF, valueParameters = [KValueParam(NES("r"), RESULT_REF)]),
        )

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.directBridgeReturn.shouldBeTrue()
        method.directBridgeParamIndices shouldEqual setOf(0)
    }

    @Test
    fun `a plain non-identifier name with none of the combinations keeps its single method`() {
        val result = topLevel(KFunctionDecl(NES("plain name"), KTypeRef.INT))

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual
            listOf("plain name")
    }
}
