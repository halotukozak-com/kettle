package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

private val PKG = NES("halotukozak.kettle.mapper.reifiedvariant")

private fun isA(
    simple: Boolean,
    hasDefault: Boolean = false,
    marker: Boolean? = true,
) = KFunctionDecl(
    name = NES("isA"),
    returnType = KTypeRef.BOOLEAN,
    typeParameters = [KTypeParam(NES("T"), isReified = true)],
    valueParameters = [KValueParam(NES("x"), KTypeRef.ANY.copy(isNullable = true), hasDefault = hasDefault)],
    hostHoldsReifiedMarker = marker,
    reifiedMarkersAreSimple = simple,
)

private fun mapTop(fn: KFunctionDecl) = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])]).mapped()

/** A reified function whose host holds only simple markers maps with one trailing `using ClassTag[T]` parameter per reified type parameter. */
class ReifiedTypeParameterMappingTest {
    @Test
    fun `a simple-marker reified function maps with a trailing using ClassTag parameter and is not refused`() {
        val result = mapTop(isA(simple = true))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
        method.typeParams shouldHaveSize 1
        method.params.map { it.name } shouldBe [NES("x")]
        method.reifiedTagParams.map { it.name } shouldBe [NES("evidence\$1")]
        method.reifiedTagParams.single().type shouldBe
            Scala3TypeRef(NES("scala.reflect"), NES("ClassTag"), [Scala3TypeRef.TypeParam(NES("T"))])
        method.reifiedClassParams shouldBe [NES("T")]
    }

    @Test
    fun `a reified function with a non-simple marker is still refused`() {
        val result = mapTop(isA(simple = false))

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `a simple-marker reified function with a default value parameter is still refused`() {
        val result = mapTop(isA(simple = true, hasDefault = true))

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `a marker-free reified function keeps mapping without a ClassTag parameter`() {
        val result = mapTop(isA(simple = true, marker = false))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
        method.reifiedClassParams.shouldBeEmpty()
        method.params shouldHaveSize 1
    }
}
