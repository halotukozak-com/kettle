package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

/**
 * Coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked. Structured exactly like
 * [ContextParameterMappingTest]: build a [KModule]/[KFileDecl] by hand, run the mapper, assert on the
 * resulting [dev.kettle.model.scala3.Scala3SourceUnit] and on `result.unsupported`.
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
        val holder =
            KClassDecl(packageName = PKG, simpleName = NES("Vec"), shape = KPlainClass(), functions = [plus])
        val file = KFileDecl(PKG, NES("Vec.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("plus", "+"), methods.map { it.name.toString() })
        val alias = methods.single { it.name == NES("+") }
        assertEquals(NES("plus"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
        assertEquals(listOf("other"), alias.params.map { it.name.toString() })
        assertEquals(methods.single { it.name == NES("plus") }.returnType, alias.returnType)
        assertTrue(alias.hasParamClause, "a binary/infix alias keeps its ordinary () parameter clause")
    }

    @Test
    fun `an operator unaryMinus function's alias is declared with NO parameter clause -- Scala's prefix-unary convention`() {
        // Ground-truth measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary
        // `unary_-` rejects bare prefix syntax (`-v`), forcing an explicit `v.unary_-()` call instead --
        // Scala 3's prefix-unary convention requires NO parameter clause at all, unlike every other alias.
        val unaryMinus = KFunctionDecl(NES("unaryMinus"), KTypeRef.INT, isOperator = true)
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Vec"),
                shape = KPlainClass(),
                functions = [unaryMinus],
            )
        val file = KFileDecl(PKG, NES("Vec.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("unaryMinus", "unary_-"), methods.map { it.name.toString() })
        val alias = methods.single { it.name == NES("unary_-") }
        assertTrue(!alias.hasParamClause, "a prefix-unary alias must carry NO parameter clause at all")
        val primaryMethod = methods.single { it.name == NES("unaryMinus") }
        assertTrue(
            primaryMethod.hasParamClause,
            "the ordinary, plain-named Kotlin method is unaffected -- still callable as unaryMinus()",
        )
    }

    @Test
    fun `get and invoke each alias to apply on their own owner`() {
        val get =
            KFunctionDecl(
                NES("get"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("i"), KTypeRef.INT)],
                isOperator = true,
            )
        val boxHolder =
            KClassDecl(packageName = PKG, simpleName = NES("Box"), shape = KPlainClass(), functions = [get])
        val invoke = KFunctionDecl(
            NES("invoke"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            isOperator = true,
        )
        val fnHolder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Fn"),
                shape = KPlainClass(),
                functions = [invoke],
            )
        val file = KFileDecl(PKG, NES("Ops.kt"), classes = [boxHolder, fnHolder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val units = result.units.associateBy { it.unit.rootName }
        assertEquals(
            listOf("get", "apply"),
            units
                .getValue(NES("Box"))
                .unit.classDef!!
                .methods
                .map { it.name.toString() },
        )
        assertEquals(
            listOf("invoke", "apply"),
            units
                .getValue(NES("Fn"))
                .unit.classDef!!
                .methods
                .map { it.name.toString() },
        )
    }

    @Test
    fun `a non-operator function coincidentally named get gets no apply alias`() {
        val get =
            KFunctionDecl(
                NES("get"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("i"), KTypeRef.INT)],
                isOperator = false,
            )
        val holder =
            KClassDecl(packageName = PKG, simpleName = NES("Box"), shape = KPlainClass(), functions = [get])
        val file = KFileDecl(PKG, NES("Box.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("get"), methods.map { it.name.toString() })
    }

    @Test
    fun `get and invoke on the SAME owner with the same param type collide -- the later alias is dropped as MEMBER_NAME_COLLISION, the earlier kept, module still maps every other declaration`() {
        val get =
            KFunctionDecl(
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
        assertEquals(UnsupportedConstruct.MEMBER_NAME_COLLISION, unsupported.construct)
        assertTrue(unsupported.render().contains("apply"))

        // The module still maps EVERY other declaration -- never aborts -- including both real, plain-named
        // methods (get/invoke themselves are unaffected) and the unrelated `plain` method; only the LATER
        // (invoke's) alias is dropped. mapFunction emits [primary, alias?] per Kotlin function in
        // declaration order, so "apply" (get's own alias) lands right after "get", ahead of "invoke".
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("get", "apply", "invoke", "plain"), methods.map { it.name.toString() })
        val alias = methods.single { it.name == NES("apply") }
        assertEquals(
            NES("get"),
            (alias.synthesis as Scala3OperatorAlias).realMethodName,
            "the EARLIER (get's) alias must survive, not invoke's",
        )
    }
}
