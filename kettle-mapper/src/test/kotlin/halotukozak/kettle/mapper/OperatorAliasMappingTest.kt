package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

/**
 * Coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked. Structured exactly like
 * [ContextParameterMappingTest]: build a [KModule]/[KFileDecl] by hand, run the mapper, assert on the
 * resulting [halotukozak.kettle.model.scala3.Scala3SourceUnit] and on `result.unsupported`.
 */
class OperatorAliasMappingTest {
    @Test
    fun `an operator plus function gets an extra plus alias forwarding to the real method`() {
        val plus = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT)],
            isOperator = true,
        )
        val holder = KClassDecl(packageName = PKG, simpleName = NES("Vec"), shape = KPlainClass(), functions = [plus])
        val file = KFileDecl(PKG, NES("Vec.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldBe listOf("plus", "+")
        val alias = methods.single { it.name == NES("+") }
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldBe NES("plus")
        alias.params.map { it.name.toString() } shouldBe listOf("other")
        alias.returnType shouldBe methods.single { it.name == NES("plus") }.returnType
        alias.hasParamClause.shouldBeTrue()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `an operator unaryMinus function's alias is declared with NO parameter clause -- Scala's prefix-unary convention`() {
        // Ground-truth measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary
        // `unary_-` rejects bare prefix syntax (`-v`), forcing an explicit `v.unary_-()` call instead --
        // Scala 3's prefix-unary convention requires NO parameter clause at all, unlike every other alias.
        val unaryMinus = KFunctionDecl(NES("unaryMinus"), KTypeRef.INT, isOperator = true)
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Vec"),
            shape = KPlainClass(),
            functions = [unaryMinus],
        )
        val file = KFileDecl(PKG, NES("Vec.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldBe listOf("unaryMinus", "unary_-")
        val alias = methods.single { it.name == NES("unary_-") }
        alias.hasParamClause.shouldBeFalse()
        val primaryMethod = methods.single { it.name == NES("unaryMinus") }
        primaryMethod.hasParamClause.shouldBeTrue()
    }

    @Test
    fun `get and invoke each alias to apply on their own owner`() {
        val get = KFunctionDecl(
            NES("get"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("i"), KTypeRef.INT)],
            isOperator = true,
        )
        val boxHolder = KClassDecl(packageName = PKG, simpleName = NES("Box"), shape = KPlainClass(), functions = [get])
        val invoke = KFunctionDecl(
            NES("invoke"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            isOperator = true,
        )
        val fnHolder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Fn"),
            shape = KPlainClass(),
            functions = [invoke],
        )
        val file = KFileDecl(PKG, NES("Ops.kt"), classes = [boxHolder, fnHolder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val units = result.units.associateBy { it.unit.rootName }
        units
            .getValue(NES("Box"))
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldBe listOf("get", "apply")
        units
            .getValue(NES("Fn"))
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldBe listOf("invoke", "apply")
    }

    @Test
    fun `a non-operator function coincidentally named get gets no apply alias`() {
        val get = KFunctionDecl(
            NES("get"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("i"), KTypeRef.INT)],
            isOperator = false,
        )
        val holder = KClassDecl(packageName = PKG, simpleName = NES("Box"), shape = KPlainClass(), functions = [get])
        val file = KFileDecl(PKG, NES("Box.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldBe listOf("get")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `get and invoke on the SAME owner with the same param type collide -- the later alias is dropped as MEMBER_NAME_COLLISION, the earlier kept, module still maps every other declaration`() {
        val get = KFunctionDecl(
            NES("get"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("i"), KTypeRef.INT)],
            isOperator = true,
        )
        val invoke = KFunctionDecl(
            NES("invoke"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("i"), KTypeRef.INT)],
            isOperator = true,
        )
        val plain = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            functions = [get, invoke, plain],
        )
        val file = KFileDecl(PKG, NES("Box.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        val unsupported = result.unsupported.single()
        unsupported.construct shouldBe UnsupportedConstruct.MEMBER_NAME_COLLISION
        unsupported.render() shouldContain "apply"

        // The module still maps EVERY other declaration -- never aborts -- including both real, plain-named
        // methods (get/invoke themselves are unaffected) and the unrelated `plain` method; only the LATER
        // (invoke's) alias is dropped. mapFunction emits [primary, alias?] per Kotlin function in
        // declaration order, so "apply" (get's own alias) lands right after "get", ahead of "invoke".
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldBe listOf("get", "apply", "invoke", "plain")
        val alias = methods.single { it.name == NES("apply") }
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldBe NES("get")
    }
}
