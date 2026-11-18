package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("halotukozak.kettle.mapper.reified")

private fun plainInline(hostHoldsReifiedMarker: Boolean?) = KFunctionDecl(
    name = NES("plainInline"),
    returnType = KTypeRef.typeParameter(NES("T")),
    typeParameters = [KTypeParam(NES("T"), isReified = true)],
    valueParameters = [KValueParam(NES("x"), KTypeRef.typeParameter(NES("T")))],
    hostHoldsReifiedMarker = hostHoldsReifiedMarker,
)

private fun mapTop(fn: KFunctionDecl) = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])]).mapped()

/** A reified function maps as an ordinary generic one exactly when its host holds no reified marker. */
class ReifiedUnusedParameterMappingTest {
    @Test
    fun `a reified function whose host holds no marker maps as an ordinary generic function`() {
        val result = mapTop(plainInline(hostHoldsReifiedMarker = false))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("plainInline") }
        method.typeParams shouldHaveSize 1
        method.typeParams.single().name shouldEqual NES("T")
    }

    @Test
    fun `a reified function whose host holds a marker is still refused`() {
        val result = mapTop(plainInline(hostHoldsReifiedMarker = true))

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `a reified function with an unknown marker state is still refused`() {
        val result = mapTop(plainInline(hostHoldsReifiedMarker = null))

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }
}
