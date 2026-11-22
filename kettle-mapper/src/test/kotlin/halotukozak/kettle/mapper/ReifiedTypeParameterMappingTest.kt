package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val PKG = NES("halotukozak.kettle.mapper.reifiedvariant")

private fun isA(
    simple: Boolean,
    hasDefault: Boolean = false,
    marker: Boolean? = true,
    isSuspend: Boolean = false,
) = KFunctionDecl(
    name = NES("isA"),
    returnType = KTypeRef.BOOLEAN,
    typeParameters = [KTypeParam(NES("T"), isReified = true)],
    valueParameters = [KValueParam(NES("x"), KTypeRef.ANY.copy(isNullable = true), hasDefault = hasDefault)],
    hostHoldsReifiedMarker = marker,
    reifiedMarkersAreSimple = simple,
    isSuspend = isSuspend,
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
        method.params.map { it.name } shouldEqual [NES("x")]
        method.reifiedTagParams.map { it.name } shouldEqual [NES("evidence\$1")]
        method.reifiedTagParams.single().type shouldEqual
            Scala3TypeRef(NES("scala.reflect"), NES("ClassTag"), [Scala3TypeRef.TypeParam(NES("T"))])
        method.reifiedClassParams shouldEqual [NES("T")]
    }

    @Test
    fun `a reified function with a non-simple marker is still refused`() {
        val result = mapTop(isA(simple = false))

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `a simple-marker reified function with a default value parameter maps the primary and the default overload with a ClassTag each`() {
        val result = mapTop(isA(simple = true, hasDefault = true))

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("isA") }
        methods.map { it.params.size }.sorted() shouldEqual [0, 1]
        methods.map { it.reifiedClassParams }.distinct() shouldEqual [[NES("T")]]
        methods.single { it.params.isEmpty() }.synthesis.shouldBeInstanceOf<Scala3DefaultForward>()
    }

    @Test
    fun `a reified function with a vararg parameter is still refused`() {
        val vararg = isA(simple = true).copy(
            valueParameters = [KValueParam(NES("xs"), KTypeRef.ANY, varargElementType = KTypeRef.ANY)],
        )

        mapTop(vararg).unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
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

    @Test
    fun `a suspend reified function whose markers are simple maps with a ClassTag parameter`() {
        val result = mapTop(isA(simple = true, isSuspend = true))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
        method.reifiedClassParams shouldEqual [NES("T")]
        method.suspendClause.shouldNotBeNull()
    }

    @Test
    fun `a suspend reified function whose markers are not simple is still refused`() {
        val result = mapTop(isA(simple = false, isSuspend = true))

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }
}
