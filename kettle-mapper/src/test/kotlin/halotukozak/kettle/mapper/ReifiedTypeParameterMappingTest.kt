package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.objectClass
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3KTypeInline
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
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
    fun `a reified function with a vararg parameter maps with the repeated parameter first and the evidence last`() {
        val vararg = isA(simple = true).copy(
            valueParameters = [KValueParam(NES("xs"), KTypeRef.ANY, varargElementType = KTypeRef.ANY)],
        )

        val result = mapTop(vararg)

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
        method.params.map { it.name to it.isVararg } shouldEqual [NES("xs") to true]
        method.reifiedTagParams.map { it.name } shouldEqual [NES("evidence\$1")]
        method.reifiedClassParams shouldEqual [NES("T")]
    }

    @Test
    fun `a reified function with a context parameter maps with the context clause first and the evidence last`() {
        val withContext = isA(simple = true).copy(
            contextParameters = [KValueParam(NES("logger"), KTypeRef.STRING)],
        )

        val result = mapTop(withContext)

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
        method.contextParams.map { it.name } shouldEqual [NES("logger")]
        method.params.map { it.name } shouldEqual [NES("x")]
        method.reifiedTagParams.map { it.name } shouldEqual [NES("evidence\$1")]
        method.reifiedClassParams shouldEqual [NES("T")]
    }

    @Test
    fun `a reified function with a context parameter whose host asks for typeOf takes KTypeOf evidence`() {
        val withContext = isA(simple = true).copy(
            contextParameters = [KValueParam(NES("logger"), KTypeRef.STRING)],
            reifiedKTypeParameterNames = [NES("T")],
        )

        val method = mapTop(withContext)
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.reifiedKTypeParams.isNotEmpty() }
        method.reifiedKTypeParams shouldEqual [NES("T")]
        method.contextParams.map { it.name } shouldEqual [NES("logger")]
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

    @Test
    fun `a reified function whose host asks for typeOf maps with a KTypeOf evidence parameter instead of a ClassTag`() {
        val result = mapTop(isA(simple = true).copy(reifiedKTypeParameterNames = [NES("T")]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.reifiedKTypeParams.isNotEmpty() }
        method.reifiedClassParams shouldEqual [NES("T")]
        method.reifiedKTypeParams shouldEqual [NES("T")]
        method.reifiedTagParams.map { it.name } shouldEqual [NES("evidence\$1")]
        method.reifiedTagParams.single().type shouldEqual
            Scala3TypeRef(
                NES("halotukozak.kettle.runtime.reflect"),
                NES("KTypeOf"),
                [Scala3TypeRef.TypeParam(NES("T"))],
                aliasExpansion = Scala3TypeRef(NES("kotlin.reflect"), NES("KType")),
            )
        with(JvmErasure) {
            method.reifiedTagParams
                .single()
                .type
                .descriptor()
                .toString()
        } shouldEqual
            "Lkotlin/reflect/KType;"
    }

    @Test
    fun `only the parameters that reach typeOf take KTypeOf and the others keep a ClassTag in declaration order`() {
        val fn = isA(simple = true).copy(
            typeParameters = [
                KTypeParam(NES("A"), isReified = true),
                KTypeParam(NES("B"), isReified = true),
                KTypeParam(NES("C"), isReified = true),
            ],
            reifiedKTypeParameterNames = [NES("B")],
        )

        val method = mapTop(fn)
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }

        method.reifiedClassParams shouldEqual [NES("A"), NES("B"), NES("C")]
        method.reifiedKTypeParams shouldEqual [NES("B")]
        method.reifiedTagParams.map { it.name } shouldEqual [NES("evidence\$1"), NES("evidence\$2"), NES("evidence\$3")]
        method.reifiedTagParams.map { it.type.simpleName } shouldEqual
            [NES("ClassTag"), NES("KTypeOf"), NES("ClassTag")]
    }

    @Test
    fun `a host whose markers never reach typeOf keeps the ClassTag variant`() {
        val method = mapTop(isA(simple = true))
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }

        method.reifiedKTypeParams.shouldBeEmpty()
        method.reifiedTagParams.single().type shouldEqual
            Scala3TypeRef(NES("scala.reflect"), NES("ClassTag"), [Scala3TypeRef.TypeParam(NES("T"))])
    }

    @Test
    fun `the default overload of a typeOf host carries the KTypeOf evidence too`() {
        val result = mapTop(isA(simple = true, hasDefault = true).copy(reifiedKTypeParameterNames = [NES("T")]))

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.reifiedKTypeParams.isNotEmpty() }
        methods.size shouldEqual 2
        methods.map { it.reifiedKTypeParams }.distinct() shouldEqual [[NES("T")]]
    }

    @Test
    fun `a suspend host that asks for typeOf maps with a KTypeOf evidence parameter`() {
        val result = mapTop(isA(simple = true, isSuspend = true).copy(reifiedKTypeParameterNames = [NES("T")]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.reifiedKTypeParams.isNotEmpty() }
        method.reifiedKTypeParams shouldEqual [NES("T")]
        method.suspendClause.shouldNotBeNull()
    }

    @Test
    fun `a suspend host that asks for typeOf and is not simple is still refused`() {
        val fn = isA(simple = false, isSuspend = true).copy(reifiedKTypeParameterNames = [NES("T")])

        mapTop(fn).unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `a typeOf host that is not simple is still refused`() {
        val fn = isA(simple = false).copy(reifiedKTypeParameterNames = [NES("T")])

        mapTop(fn).unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `a typeOf host with a vararg parameter takes KTypeOf evidence after the repeated parameter`() {
        val fn = isA(simple = true).copy(
            valueParameters = [KValueParam(NES("xs"), KTypeRef.ANY, varargElementType = KTypeRef.ANY)],
            reifiedKTypeParameterNames = [NES("T")],
        )

        val result = mapTop(fn)

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.reifiedKTypeParams.isNotEmpty() }
        method.params.map { it.isVararg } shouldEqual [true]
        method.reifiedKTypeParams shouldEqual [NES("T")]
    }

    private fun mapMember(fn: KFunctionDecl, shape: halotukozak.kettle.model.intermediate.KClassShape) = KModule(
        [KFileDecl(PKG, NES("Host.kt"), classes = [KClassDecl(PKG, NES("Host"), shape, functions = [fn])])],
    ).mapped()

    @Test
    fun `a reified member of a top-level class maps with a ClassTag`() {
        val result = mapMember(isA(simple = true), KPlainClass())

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
            .reifiedClassParams shouldEqual [NES("T")]
    }

    @Test
    fun `a reified member of an enum class maps with a ClassTag`() {
        val shape = KEnumClass(entries = [KEnumEntry(NES("ON"), hasBodyOverride = true)])
        val result = mapMember(isA(simple = true), shape)

        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("isA") }
            .reifiedClassParams shouldEqual [NES("T")]
    }

    @Test
    fun `a reified member of a nested class maps with its evidence parameter`() {
        val nested = KClassDecl(PKG, NES("Inner"), KPlainClass(), functions = [isA(simple = true)])
        val host = KClassDecl(PKG, NES("Host"), KPlainClass(), nested = [nested])
        val result = KModule([KFileDecl(PKG, NES("Host.kt"), classes = [host])]).mapped()

        result.unsupported.shouldBeEmpty()
    }

    @Test
    fun `a reified member of a class with a value class in its signature maps with a ClassTag`() {
        val valueClass = KTypeRef(PKG, NES("Id")).copy(isValueClass = true)
        val result = mapMember(isA(simple = true).copy(returnType = valueClass), KPlainClass())

        result.unsupported.shouldBeEmpty()
    }

    @Test
    fun `a reified member of a class that asks for typeOf maps to an inline twin and a flat method taking KTypeOf`() {
        val result = mapMember(isA(simple = true).copy(reifiedKTypeParameterNames = [NES("T")]), KPlainClass())

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        val twin = methods.single { it.name == NES("isA") }
        val flat = methods.single { it.name != NES("isA") }
        twin.isInlineTwin shouldEqual true
        twin.reifiedClassParams.shouldBeEmpty()
        (twin.synthesis as Scala3KTypeInline).flatName shouldEqual flat.name
        flat.reifiedKTypeParams shouldEqual [NES("T")]
    }

    @Test
    fun `a simple-marker reified member of an object maps with its evidence parameter and is not refused`() {
        val result = mapMember(isA(simple = true).copy(reifiedKTypeParameterNames = [NES("T")]), KObject())

        result.unsupported.shouldBeEmpty()
        val method = result
            .objectClass()
            .methods
            .single { it.reifiedKTypeParams.isNotEmpty() }
        method.jvmOwnerIsStatic shouldEqual false
        method.reifiedClassParams shouldEqual [NES("T")]
        method.reifiedKTypeParams shouldEqual [NES("T")]
    }

    @Test
    fun `a suspend reified member of an object is still refused`() {
        val result = mapMember(isA(simple = true, isSuspend = true), KObject())

        result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
    }

    @Test
    fun `the refusal of a suspend reified member names the suspend member`() {
        val result = mapMember(isA(simple = true, isSuspend = true), KObject())

        result.unsupported
            .single()
            .reason
            .toString() shouldContain "it is a suspend member"
    }
}
