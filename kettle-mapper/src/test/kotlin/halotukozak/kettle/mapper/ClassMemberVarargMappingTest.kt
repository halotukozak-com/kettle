package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val ARRAY_OF_STRING = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STRING])
private val INT_ARRAY = KTypeRef(NES("kotlin"), NES("IntArray"))

/** Hand-built [KModule] fixtures through [KotlinToScala3Mapper]: no TASTY bytes, no scalac. */
class ClassMemberVarargMappingTest {
    private fun post(isAbstract: Boolean = false) = KFunctionDecl(
        NES("post"),
        KTypeRef.STRING,
        valueParameters = [KValueParam(NES("tags"), ARRAY_OF_STRING, varargElementType = KTypeRef.STRING)],
        isAbstract = isAbstract,
    )

    private fun mapHost(shape: KClassShape, fn: KFunctionDecl): MappedModule {
        val host = KClassDecl(packageName = PKG, simpleName = NES("Bus"), shape = shape, functions = [fn])
        return KModule([KFileDecl(PKG, NES("Bus.kt"), classes = [host])]).mapped()
    }

    private fun MappedModule.hostMethods(): List<Scala3DefDef> = units
        .single()
        .unit.classDef
        .shouldNotBeNull()
        .methods

    @Test
    fun `a trailing vararg of a concrete class member keeps the host Array type`() {
        val result = mapHost(KPlainClass(), post())
        result.diagnostics.shouldBeEmpty()
        val param = result
            .hostMethods()
            .single { it.name == NES("post") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.STRING)
    }

    @Test
    fun `a trailing vararg of a non-abstract interface member keeps the host Array type`() {
        val result = mapHost(KInterface(), post())
        result.diagnostics.shouldBeEmpty()
        val param = result
            .hostMethods()
            .single { it.name == NES("post") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.STRING)
    }

    @Test
    fun `a trailing primitive vararg of a concrete class member keeps the host primitive Array type`() {
        val fn = KFunctionDecl(
            NES("sum"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("xs"), INT_ARRAY, varargElementType = KTypeRef.INT)],
        )
        val param = mapHost(KPlainClass(), fn)
            .hostMethods()
            .single { it.name == NES("sum") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.INT)
    }

    @Test
    fun `no companion member is synthesized for a class member vararg`() {
        val result = mapHost(KPlainClass(), post())
        result.units
            .single()
            .unit.objectDef
            ?.methods
            .orEmpty()
            .shouldBeEmpty()
    }

    @Test
    fun `a trailing vararg of an object member keeps its repeated parameter`() {
        val host = KClassDecl(packageName = PKG, simpleName = NES("Registry"), shape = KObject(), functions = [post()])
        val result = KModule([KFileDecl(PKG, NES("Registry.kt"), classes = [host])]).mapped()
        result.diagnostics.shouldBeEmpty()
        val param = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("post") }
            .params
            .single()
        param.isVararg.shouldBeTrue()
    }

    @Test
    fun `a List parameter of a class member keeps its shape`() {
        val listOfString = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.STRING])
        val fn = KFunctionDecl(
            NES("postAll"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("tags"), listOfString)],
        )
        val param = mapHost(KPlainClass(), fn)
            .hostMethods()
            .single { it.name == NES("postAll") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
    }
}
