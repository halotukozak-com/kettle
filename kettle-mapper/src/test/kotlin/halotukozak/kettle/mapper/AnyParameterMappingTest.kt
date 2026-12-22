package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class AnyParameterMappingTest {
    private fun map(returnType: KTypeRef, paramType: KTypeRef): Scala3DefDef {
        val fn = KFunctionDecl(
            NES("take"),
            returnType,
            valueParameters = [KValueParam(NES("a"), paramType)],
        )
        val host = KClassDecl(packageName = PKG, simpleName = NES("Host"), shape = KPlainClass(), functions = [fn])
        return KModule([KFileDecl(PKG, NES("Host.kt"), classes = [host])])
            .mapped()
            .units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("take") }
    }

    @Test
    fun `a non-null Any parameter maps to scala Any and the Any return stays Object`() {
        val def = map(KTypeRef.ANY, KTypeRef.ANY)
        def.params.single().type shouldEqual Scala3TypeRef.ANY
        def.returnType shouldEqual Scala3TypeRef.OBJECT
    }

    @Test
    fun `a nullable Any parameter stays Object`() {
        map(KTypeRef.UNIT, KTypeRef.ANY.copy(isNullable = true)).params.single().type shouldEqual Scala3TypeRef.OBJECT
    }
}
