package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val T = NES("T")
private val T_REF = KTypeRef.typeParameter(T)

private fun arrayOf(element: KTypeRef): KTypeRef = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [element])

private val REFERENCE_T: Scala3TypeRef = Scala3TypeRef.TypeParam(T, andAnyRef = true)

/** An array element that only `Any` bounds must erase to `Object[]` in Scala, as kotlinc's `Array<T>` does. */
class GenericArrayElementsTest {
    private fun mapTopLevel(fn: KFunctionDecl): Scala3DefDef {
        val result = KModule([KFileDecl(PKG, NES("Top.kt"), topLevelFunctions = [fn])]).mapped()
        result.diagnostics.shouldBeEmpty()
        return result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == fn.name }
    }

    @Test
    fun `an unbounded type parameter becomes a reference element in parameter and return positions`() {
        val def = mapTopLevel(
            KFunctionDecl(
                NES("swapped"),
                arrayOf(T_REF),
                typeParameters = [KTypeParam(T)],
                valueParameters = [KValueParam(NES("values"), arrayOf(T_REF))],
            ),
        )
        def.params.single().type shouldEqual Scala3TypeRef.array(REFERENCE_T)
        def.returnType shouldEqual Scala3TypeRef.array(REFERENCE_T)
    }

    @Test
    fun `a nested array and an extension receiver get the reference element too`() {
        val def = mapTopLevel(
            KFunctionDecl(
                NES("nested"),
                KTypeRef.INT,
                typeParameters = [KTypeParam(T)],
                extensionReceiver = KValueParam(NES("receiver"), arrayOf(T_REF)),
                valueParameters = [KValueParam(NES("values"), arrayOf(arrayOf(T_REF)))],
            ),
        )
        def.receiverParam.shouldNotBeNull().type shouldEqual Scala3TypeRef.array(REFERENCE_T)
        def.params.single().type shouldEqual Scala3TypeRef.array(Scala3TypeRef.array(REFERENCE_T))
    }

    @Test
    fun `a type parameter bounded by a class keeps its plain element`() {
        val def = mapTopLevel(
            KFunctionDecl(
                NES("totalLength"),
                KTypeRef.INT,
                typeParameters = [KTypeParam(T, upperBounds = [KTypeRef.CHAR_SEQUENCE])],
                valueParameters = [KValueParam(NES("values"), arrayOf(T_REF))],
            ),
        )
        def.params.single().type shouldEqual Scala3TypeRef.array(Scala3TypeRef.typeParam(T))
    }

    @Test
    fun `a trailing vararg keeps its plain element because it becomes a repeated parameter`() {
        val def = mapTopLevel(
            KFunctionDecl(
                NES("countAll"),
                KTypeRef.INT,
                typeParameters = [KTypeParam(T)],
                valueParameters = [KValueParam(NES("values"), arrayOf(T_REF), varargElementType = T_REF)],
            ),
        )
        def.params.single().type shouldEqual Scala3TypeRef.array(Scala3TypeRef.typeParam(T))
    }
}
