package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")

/**
 * Coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked. Structured exactly like
 * [ContextParameterMappingTest]: build a [KModule]/[KFileDecl] by hand, run the mapper, assert on the
 * resulting [dev.kettle.model.scala3.Scala3SourceUnit] and on `result.unsupported`.
 */
class OperatorAliasMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `an operator plus function gets an extra plus alias forwarding to the real method`() {
        val plus = KFunctionDecl(
            "plus",
            INT_REF,
            valueParameters = listOf(KValueParam("other", INT_REF)),
            isOperator = true,
        )
        val holder = KClassDecl(packageName = PKG, simpleName = "Vec", shape = KPlainClass(), functions = listOf(plus))
        val file = KFileDecl(PKG, Name("Vec.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("plus", "+"), methods.map { it.name })
        val alias = methods.single { it.name == "+" }
        assertEquals(Name("plus"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
        assertEquals(listOf("other"), alias.params.map { it.name })
        assertEquals(methods.single { it.name == "plus" }.returnType, alias.returnType)
        assertTrue(alias.hasParamClause, "a binary/infix alias keeps its ordinary () parameter clause")
    }

    @Test
    fun `an operator unaryMinus function's alias is declared with NO parameter clause -- Scala's prefix-unary convention`() {
        // Ground-truth measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary
        // `unary_-` rejects bare prefix syntax (`-v`), forcing an explicit `v.unary_-()` call instead --
        // Scala 3's prefix-unary convention requires NO parameter clause at all, unlike every other alias.
        val unaryMinus = KFunctionDecl("unaryMinus", INT_REF, isOperator = true)
        val holder =
            KClassDecl(packageName = PKG, simpleName = "Vec", shape = KPlainClass(), functions = listOf(unaryMinus))
        val file = KFileDecl(PKG, Name("Vec.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("unaryMinus", "unary_-"), methods.map { it.name })
        val alias = methods.single { it.name == "unary_-" }
        assertTrue(!alias.hasParamClause, "a prefix-unary alias must carry NO parameter clause at all")
        val primaryMethod = methods.single { it.name == "unaryMinus" }
        assertTrue(
            primaryMethod.hasParamClause,
            "the ordinary, plain-named Kotlin method is unaffected -- still callable as unaryMinus()",
        )
    }

    @Test
    fun `get and invoke each alias to apply on their own owner`() {
        val get = KFunctionDecl("get", INT_REF, valueParameters = listOf(KValueParam("i", INT_REF)), isOperator = true)
        val boxHolder =
            KClassDecl(packageName = PKG, simpleName = "Box", shape = KPlainClass(), functions = listOf(get))
        val invoke =
            KFunctionDecl("invoke", INT_REF, valueParameters = listOf(KValueParam("x", INT_REF)), isOperator = true)
        val fnHolder =
            KClassDecl(packageName = PKG, simpleName = "Fn", shape = KPlainClass(), functions = listOf(invoke))
        val file = KFileDecl(PKG, Name("Ops.kt"), classes = listOf(boxHolder, fnHolder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val units = result.units.associateBy { it.unit.rootName }
        assertEquals(
            listOf("get", "apply"),
            units
                .getValue("Box")
                .unit.classDef!!
                .methods
                .map { it.name },
        )
        assertEquals(
            listOf("invoke", "apply"),
            units
                .getValue("Fn")
                .unit.classDef!!
                .methods
                .map { it.name },
        )
    }

    @Test
    fun `a non-operator function coincidentally named get gets no apply alias`() {
        val get = KFunctionDecl("get", INT_REF, valueParameters = listOf(KValueParam("i", INT_REF)), isOperator = false)
        val holder = KClassDecl(packageName = PKG, simpleName = "Box", shape = KPlainClass(), functions = listOf(get))
        val file = KFileDecl(PKG, Name("Box.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.classDef!!
            .methods
        assertEquals(listOf("get"), methods.map { it.name })
    }

    @Test
    fun `get and invoke on the SAME owner with the same param type collide -- the later alias is dropped as MEMBER_NAME_COLLISION, the earlier kept, module still maps every other declaration`() {
        val get = KFunctionDecl("get", INT_REF, valueParameters = listOf(KValueParam("i", INT_REF)), isOperator = true)
        val invoke =
            KFunctionDecl("invoke", INT_REF, valueParameters = listOf(KValueParam("i", INT_REF)), isOperator = true)
        val plain = KFunctionDecl("plain", INT_REF)
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = "Box",
                shape = KPlainClass(),
                functions = listOf(get, invoke, plain),
            )
        val file = KFileDecl(PKG, Name("Box.kt"), classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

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
        assertEquals(listOf("get", "apply", "invoke", "plain"), methods.map { it.name })
        val alias = methods.single { it.name == "apply" }
        assertEquals(
            Name("get"),
            (alias.synthesis as Scala3OperatorAlias).realMethodName,
            "the EARLIER (get's) alias must survive, not invoke's",
        )
    }
}
