package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3In
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

private val PKG = NES("kettle.sample")

private fun valueClass(
    pkg: String,
    name: String,
    underlying: KTypeRef,
    vararg typeArguments: KTypeRef
) = KTypeRef(
    NES(pkg),
    NES(name),
    typeArguments = typeArguments.toList(),
    isValueClass = true,
    valueClassUnderlying = underlying,
)

private val CENTS = valueClass("kettle.sample", "Cents", KTypeRef.LONG)
private val TAG = valueClass("kettle.sample", "Tag", KTypeRef.STRING)
private val UINT = valueClass("kotlin", "UInt", KTypeRef.INT)
private val FLAG = valueClass("kettle.sample", "Flag", KTypeRef.BOOLEAN)
private val DURATION = valueClass("kotlin.time", "Duration", KTypeRef.LONG)
private val INT_ARRAY = KTypeRef(NES("kotlin"), NES("IntArray"))
private val CHAINED = valueClass("kettle.sample", "Chained", CENTS)

private val BRIDGED_FAMILIES = listOf(
    "Long-rooted" to CENTS,
    "String-rooted" to TAG,
    "Int-rooted unsigned" to UINT,
    "Boolean-rooted" to FLAG,
    "Duration" to DURATION,
)

class GeneralValueClassBridgeTest {
    private fun mapAll(function: KFunctionDecl): List<Scala3DefDef> = KModule(
        [KFileDecl(PKG, NES("Pair.kt"), topLevelFunctions = [function])],
    ).mapped()
        .units
        .single()
        .unit.objectDef
        .shouldNotBeNull()
        .methods
        .filter { it.name == function.name }

    private fun map(function: KFunctionDecl): Scala3DefDef = mapAll(function).first()

    private fun fn(
        type: KTypeRef,
        isSuspend: Boolean = false,
        isAbstract: Boolean = false,
        hasDefault: Boolean = false,
    ) = KFunctionDecl(
        NES("f"),
        type,
        valueParameters = [KValueParam(NES("p"), type, hasDefault = hasDefault)],
        extensionReceiver = KValueParam(NES("receiver"), type),
        isSuspend = isSuspend,
        isAbstract = isAbstract,
    )

    @TestFactory
    fun `a non-generic value class at a bridgeable direct position keeps its own type`() =
        BRIDGED_FAMILIES.map { (label, type) ->
            DynamicTest.dynamicTest(label) {
                val def = map(fn(type))
                def.returnType shouldEqual type.toScala3In([])
                def.params.single().type shouldEqual type.toScala3In([])
                def.receiverParam?.type shouldEqual type.toScala3In([])
                def.directBridgeReturn.shouldBeTrue()
                def.directBridgeReceiver.shouldBeTrue()
                def.directBridgeParamIndices shouldEqual setOf(0)
                def.directBridgeUnderlying[0] shouldEqual
                    type.valueClassUnderlying.shouldNotBeNull().toScala3In([])
                def.valueClassMangledHost.shouldBeTrue()
            }
        }

    @TestFactory
    fun `a defaulted value class parameter keeps its own type in the primary and its default overload`() =
        BRIDGED_FAMILIES.map { (label, type) ->
            DynamicTest.dynamicTest(label) {
                val methods = mapAll(fn(type, hasDefault = true))
                val primary = methods.single { it.synthesis == null }
                primary.params.single().type shouldEqual type.toScala3In([])
                primary.directBridgeParamIndices shouldEqual setOf(0)
                primary.directBridgeReturn.shouldBeTrue()
                primary.directBridgeReceiver.shouldBeTrue()
                primary.valueClassMangledHost.shouldBeTrue()
                val sibling = methods.single { it.synthesis is Scala3DefaultForward }
                sibling.params shouldEqual emptyList()
                sibling.receiverParam?.type shouldEqual type.toScala3In([])
                sibling.returnType shouldEqual type.toScala3In([])
                (sibling.synthesis as Scala3DefaultForward).droppedDirectResultIndices shouldEqual setOf(0)
                sibling.directBridgeUnderlying[0] shouldEqual type.valueClassUnderlying.shouldNotBeNull().toScala3In([])
            }
        }

    @TestFactory
    fun `an abstract shape keeps its own type and is bridged over the mangled host`() =
        BRIDGED_FAMILIES.map { (label, type) ->
            DynamicTest.dynamicTest(label) {
                val def = map(fn(type, isAbstract = true))
                def.isAbstract.shouldBeTrue()
                def.returnType shouldEqual type.toScala3In([])
                def.params.single().type shouldEqual type.toScala3In([])
                def.receiverParam?.type shouldEqual type.toScala3In([])
                def.directBridgeReturn.shouldBeTrue()
                def.directBridgeReceiver.shouldBeTrue()
                def.directBridgeParamIndices shouldEqual setOf(0)
                def.directBridgeUnderlying[0] shouldEqual
                    type.valueClassUnderlying.shouldNotBeNull().toScala3In([])
                def.valueClassMangledHost.shouldBeTrue()
            }
        }

    @TestFactory
    fun `an abstract shape with a defaulted parameter keeps its own type in the primary and its default overload`() =
        BRIDGED_FAMILIES.map { (label, type) ->
            DynamicTest.dynamicTest(label) {
                val methods = mapAll(fn(type, isAbstract = true, hasDefault = true))
                val primary = methods.single { it.synthesis == null }
                primary.isAbstract.shouldBeTrue()
                primary.params.single().type shouldEqual type.toScala3In([])
                primary.directBridgeParamIndices shouldEqual setOf(0)
                primary.directBridgeReceiver.shouldBeTrue()
                primary.directBridgeReturn.shouldBeTrue()
                val sibling = methods.single { it.synthesis is Scala3DefaultForward }
                sibling.isAbstract.shouldBeFalse()
                sibling.receiverParam?.type shouldEqual type.toScala3In([])
                sibling.returnType shouldEqual type.toScala3In([])
            }
        }

    @TestFactory
    fun `an abstract suspend shape keeps erasing to the underlying type`() = BRIDGED_FAMILIES.map { (label, type) ->
        DynamicTest.dynamicTest(label) {
            val def = map(fn(type, isSuspend = true, isAbstract = true))
            def.params.single().type shouldEqual type.valueClassUnderlying.shouldNotBeNull().toScala3In([])
            def.directBridgeParamIndices shouldEqual emptySet()
            def.directBridgeReceiver.shouldBeFalse()
        }
    }

    @TestFactory
    fun `a suspend function with a defaulted parameter keeps the value class at its parameter and receiver`() =
        BRIDGED_FAMILIES.map { (label, type) ->
            DynamicTest.dynamicTest(label) {
                val function = fn(type, isSuspend = true, hasDefault = true).copy(returnType = KTypeRef.STRING)
                val methods = mapAll(function)
                val primary = methods.single { it.synthesis == null }
                primary.params.single().type shouldEqual type.toScala3In([])
                primary.receiverParam?.type shouldEqual type.toScala3In([])
                primary.directBridgeParamIndices shouldEqual setOf(0)
                primary.directBridgeReceiver.shouldBeTrue()
                primary.directBridgeReturn.shouldBeFalse()
                primary.valueClassMangledHost.shouldBeTrue()
                val sibling = methods.single { it.synthesis is Scala3DefaultForward }
                sibling.receiverParam?.type shouldEqual type.toScala3In([])
                (sibling.synthesis as Scala3DefaultForward).droppedDirectResultIndices shouldEqual setOf(0)
            }
        }

    @TestFactory
    fun `a suspend function returning a value class keeps it at its parameter and receiver`() =
        BRIDGED_FAMILIES.flatMap { (label, type) ->
            listOf(false, true).map { hasDefault ->
                DynamicTest.dynamicTest("$label default=$hasDefault") {
                    val def = mapAll(fn(type, isSuspend = true, hasDefault = hasDefault))
                        .single { it.synthesis == null }
                    def.params.single().type shouldEqual type.toScala3In([])
                    def.receiverParam?.type shouldEqual type.toScala3In([])
                    def.directBridgeParamIndices shouldEqual setOf(0)
                    def.directBridgeReceiver.shouldBeTrue()
                    def.directBridgeReturn.shouldBeFalse()
                }
            }
        }

    @TestFactory
    fun `a defaulted suspend function with a vararg returning a value class keeps it at its parameter`() =
        BRIDGED_FAMILIES.map { (label, type) ->
            DynamicTest.dynamicTest(label) {
                val function = KFunctionDecl(
                    NES("f"),
                    type,
                    valueParameters = [
                        KValueParam(NES("p"), type),
                        KValueParam(NES("d"), KTypeRef.INT, hasDefault = true),
                        KValueParam(NES("rest"), INT_ARRAY, varargElementType = KTypeRef.INT),
                    ],
                    isSuspend = true,
                )
                val primary = mapAll(function).single { it.synthesis == null }
                primary.params.first().type shouldEqual type.toScala3In([])
                primary.directBridgeParamIndices shouldEqual setOf(0)
                primary.directBridgeReturn.shouldBeFalse()
                primary.valueClassMangledHost.shouldBeTrue()
            }
        }

    @TestFactory
    fun `a defaulted member of a value class keeps a value class parameter`() = BRIDGED_FAMILIES.map { (label, type) ->
        DynamicTest.dynamicTest(label) {
            val owner = valueClass("kettle.sample", "Owner", KTypeRef.LONG)
            val function = KFunctionDecl(
                NES("f"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("p"), type, hasDefault = true)],
            )
            with(KotlinToScala3Mapper()) {
                function.bridgesParameter(function.valueParameters.single(), ownerIsValueClass = true).shouldBeTrue()
                function
                    .copy(isSuspend = true)
                    .bridgesParameter(function.valueParameters.single(), ownerIsValueClass = true)
                    .shouldBeFalse()
                owner.isBridgedNonGenericValueClass.shouldBeTrue()
            }
        }
    }

    @Test
    fun `a nested chain of value classes is bridged as its direct class over the root underlying type`() {
        val def = map(fn(CHAINED))
        def.params.single().type shouldEqual CHAINED.toScala3In([])
        def.directBridgeParamIndices shouldEqual setOf(0)
        def.directBridgeUnderlying[0] shouldEqual KTypeRef.LONG.toScala3In([])
    }

    @Test
    fun `a nullable value class is not a direct bridged position`() {
        val def = map(
            KFunctionDecl(
                NES("f"),
                KTypeRef.UNIT,
                valueParameters = [KValueParam(NES("p"), TAG.copy(isNullable = true))],
            ),
        )
        def.directBridgeParamIndices shouldEqual emptySet()
    }

    @Test
    fun `kotlin Result is never a bridged non-generic value class`() {
        val result = valueClass("kotlin", "Result", KTypeRef.STRING)
        with(KotlinToScala3Mapper()) { result.isBridgedNonGenericValueClass.shouldBeFalse() }
    }

    @Test
    fun `a value class with its own type parameter is not a bridged non-generic value class`() {
        with(KotlinToScala3Mapper()) {
            valueClass("kettle.sample", "Box", KTypeRef.STRING, KTypeRef.STRING)
                .isBridgedNonGenericValueClass
                .shouldBeFalse()
        }
    }

    @Test
    fun `a vararg of a value class keeps its array wrapper erased`() {
        val array = valueClass("kotlin", "UIntArray", KTypeRef.INT)
        val function = KFunctionDecl(
            NES("f"),
            KTypeRef.UNIT,
            valueParameters = [KValueParam(NES("p"), array, varargElementType = KTypeRef.INT)],
        )
        with(KotlinToScala3Mapper()) {
            function.bridgesParameter(function.valueParameters.single(), ownerIsValueClass = false).shouldBeFalse()
        }
    }
}
