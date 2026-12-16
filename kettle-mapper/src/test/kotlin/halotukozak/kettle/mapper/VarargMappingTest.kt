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
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val PAIR_OF_STRING_INT =
    KTypeRef(NES("kotlin"), NES("Pair"), typeArguments = [KTypeRef.STRING, KTypeRef.INT])
private val ARRAY_OF_STRING =
    KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STRING])
private val ARRAY_OF_PAIR =
    KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [PAIR_OF_STRING_INT])
private val INT_ARRAY = KTypeRef(NES("kotlin"), NES("IntArray"))

/**
 * Mapper-level coverage only: hand-built [KModule] fixtures run straight through [KotlinToScala3Mapper],
 * no TASTY bytes and no scalac (`RepeatedParamShapeAcceptanceTest` covers the pickled/scalac side).
 * Mirrors `DefaultArgumentMappingTest`'s harness idiom.
 */
class VarargMappingTest {
    private fun mapHolder(fn: KFunctionDecl, holderName: String = "Holder"): MappedModule {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES(holderName),
            shape = KPlainClass(),
            functions = [fn],
        )
        val file = KFileDecl(PKG, NES("$holderName.kt"), classes = [holder])
        return KModule([file]).mapped()
    }

    private fun mapTopLevel(fn: KFunctionDecl): List<Scala3DefDef> {
        val result = KModule([KFileDecl(PKG, NES("Top.kt"), topLevelFunctions = [fn])]).mapped()
        result.diagnostics.shouldBeEmpty()
        return result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
    }

    private fun MappedModule.methods(): List<Scala3DefDef> = units
        .single()
        .unit.classDef
        .shouldNotBeNull()
        .methods

    @Test
    fun `a trailing vararg of a top-level function maps with isVararg true`() {
        val fn = KFunctionDecl(
            NES("echo"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(
                    NES("parts"),
                    ARRAY_OF_STRING,
                    varargElementType = KTypeRef.STRING,
                ),
            ],
        )
        val param = mapTopLevel(fn)
            .single { it.name == NES("echo") }
            .params
            .single()
        param.isVararg.shouldBeTrue()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.STRING)
    }

    @Test
    fun `a trailing vararg of a parametrized element type on a top-level function maps with isVararg true and the applied element preserved`() {
        val fn = KFunctionDecl(
            NES("echoPairs"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(
                    NES("pairs"),
                    ARRAY_OF_PAIR,
                    varargElementType = PAIR_OF_STRING_INT,
                ),
            ],
        )
        val param = mapTopLevel(fn)
            .single { it.name == NES("echoPairs") }
            .params
            .single()
        param.isVararg.shouldBeTrue()
        param.type.typeArguments
            .single()
            .simpleName shouldEqual NES("Pair")
    }

    @Test
    fun `an ordinary Array parameter at the same position maps with isVararg false and the same Array type`() {
        val fn = KFunctionDecl(
            NES("countArray"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("parts"), ARRAY_OF_STRING)],
        )
        val result = mapHolder(fn)
        result.diagnostics.shouldBeEmpty()
        val param = result
            .methods()
            .single { it.name == NES("countArray") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.STRING)
    }

    @Test
    fun `a non-last vararg maps to a plain Array parameter at its original position`() {
        val fn = KFunctionDecl(
            NES("leadingVararg"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(NES("parts"), ARRAY_OF_STRING, varargElementType = KTypeRef.STRING),
                KValueParam(NES("tail"), KTypeRef.INT),
            ],
        )
        val result = mapHolder(fn)
        result.diagnostics.shouldBeEmpty()
        val params = result.methods().single { it.name == NES("leadingVararg") }.params
        params.map { it.name } shouldEqual [NES("parts"), NES("tail")]
        params.first().isVararg.shouldBeFalse()
        params.first().type shouldEqual Scala3TypeRef.array(Scala3TypeRef.STRING)
    }

    @Test
    fun `a trailing vararg of an abstract member maps to a plain Array parameter`() {
        val fn = KFunctionDecl(
            NES("listen"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(NES("tags"), ARRAY_OF_STRING, varargElementType = KTypeRef.STRING),
            ],
            isAbstract = true,
        )
        val result = mapHolder(fn)
        result.diagnostics.shouldBeEmpty()
        val param = result
            .methods()
            .single { it.name == NES("listen") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.STRING)
    }

    @Test
    fun `a non-last primitive-element vararg maps to a plain primitive Array parameter at its original position`() {
        val fn = KFunctionDecl(
            NES("leadingInts"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(NES("xs"), INT_ARRAY, varargElementType = KTypeRef.INT),
                KValueParam(NES("tail"), KTypeRef.INT),
            ],
        )
        val result = mapHolder(fn)
        result.diagnostics.shouldBeEmpty()
        val params = result.methods().single { it.name == NES("leadingInts") }.params
        params.first().isVararg.shouldBeFalse()
        params.first().type shouldEqual Scala3TypeRef.array(Scala3TypeRef.INT)
    }

    @Test
    fun `a trailing primitive-element vararg of a top-level function maps with isVararg true for every primitive`() {
        val primitives = mapOf(
            "ByteArray" to Scala3TypeRef.BYTE,
            "ShortArray" to Scala3TypeRef.SHORT,
            "CharArray" to Scala3TypeRef.CHAR,
            "IntArray" to Scala3TypeRef.INT,
            "LongArray" to Scala3TypeRef.LONG,
            "FloatArray" to Scala3TypeRef.FLOAT,
            "DoubleArray" to Scala3TypeRef.DOUBLE,
            "BooleanArray" to Scala3TypeRef.BOOLEAN,
        )
        val functions = primitives.keys.map { arrayName ->
            KFunctionDecl(
                NES("sum$arrayName"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("xs"), KTypeRef(NES("kotlin"), NES(arrayName)), varargElementType = KTypeRef.INT),
                ],
            )
        }
        val result = KModule([KFileDecl(PKG, NES("Top.kt"), topLevelFunctions = functions)]).mapped()
        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        for ((arrayName, element) in primitives) {
            val param = methods.single { it.name == NES("sum$arrayName") }.params.single()
            param.isVararg.shouldBeTrue()
            param.type shouldEqual Scala3TypeRef.array(element)
        }
    }

    @Test
    fun `a trailing primitive-element vararg of a class member maps to a plain primitive Array parameter`() {
        val fn = KFunctionDecl(
            NES("sum"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("xs"), INT_ARRAY, varargElementType = KTypeRef.INT)],
        )
        val result = mapHolder(fn)
        result.diagnostics.shouldBeEmpty()
        val param = result
            .methods()
            .single { it.name == NES("sum") }
            .params
            .single()
        param.isVararg.shouldBeFalse()
        param.type shouldEqual Scala3TypeRef.array(Scala3TypeRef.INT)
    }

    @Test
    fun `a vararg whose parameter erases to a value class underlying type is mapped`() {
        val meters = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.INT,
        )
        val fn = KFunctionDecl(
            NES("total"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("xs"), meters, varargElementType = meters)],
        )
        val result = mapHolder(fn)
        result.methods().filter { it.name == NES("total") } shouldHaveSize 1
        result.unsupported.shouldBeEmpty()
    }

    @Test
    fun `omitting a defaulted parameter of the vararg's element type takes the vararg in a list of its own`() {
        val fn = KFunctionDecl(
            NES("mix"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(NES("head"), KTypeRef.STRING),
                KValueParam(NES("count"), KTypeRef.INT, hasDefault = true),
                KValueParam(NES("tag"), KTypeRef.STRING, hasDefault = true),
                KValueParam(NES("rest"), INT_ARRAY, varargElementType = KTypeRef.INT),
            ],
        )
        val result = KModule([KFileDecl(PKG, NES("Top.kt"), topLevelFunctions = [fn])]).mapped()
        result.diagnostics.shouldBeEmpty()
        val shapes = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { def -> def.paramClauses.map { clause -> clause.map { it.name.toString() } } }
        shapes shouldContainExactlyInAnyOrder [
            [["head", "count", "tag", "rest"]],
            [["head", "count", "rest"]],
            [["head", "tag"], ["rest"]],
            [["head", "tag"]],
            [["head"], ["rest"]],
            [["head"]],
        ]
    }
}
