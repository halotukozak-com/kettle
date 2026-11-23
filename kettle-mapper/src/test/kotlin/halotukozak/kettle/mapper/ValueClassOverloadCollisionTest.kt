package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.testing.shouldHaveRefusals
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

private val PKG = NES("kettle.sample")
private val DURATION =
    KTypeRef(NES("kotlin.time"), NES("Duration"), isValueClass = true, valueClassUnderlying = KTypeRef.LONG)
private val FLOW = KTypeRef(NES("kotlinx.coroutines.flow"), NES("Flow"))
private val BLOCK = KTypeRef(NES("kotlin"), NES("Function0"), typeArguments = [KTypeRef.UNIT])

private enum class Owner { TOP_LEVEL, CLASS_MEMBER, INTERFACE_MEMBER }

/** One real Long/Duration overload pair: its name, owner kind, receiver, and the shape that decides the synthesized family. */
private data class OverloadPair(
    val label: String,
    val name: String,
    val owner: Owner = Owner.TOP_LEVEL,
    val receiver: KTypeRef? = null,
    val leading: List<KTypeRef> = [],
    val trailing: List<KTypeRef> = [],
    val defaulted: Set<Int> = emptySet(),
    val suspend: Boolean = false,
    val operator: Boolean = false,
    val returnType: KTypeRef = KTypeRef.UNIT,
) {
    fun decl(time: KTypeRef): KFunctionDecl {
        val types = leading + time + trailing
        return KFunctionDecl(
            NES(name),
            returnType,
            valueParameters = types.mapIndexed { i, t -> KValueParam(NES("p$i"), t, hasDefault = i in defaulted) },
            extensionReceiver = receiver?.let { KValueParam(NES("receiver"), it) },
            isSuspend = suspend,
            isOperator = operator,
        )
    }

    fun module(vararg functions: KFunctionDecl): KModule = when (owner) {
        Owner.TOP_LEVEL -> KFileDecl(PKG, NES("Pair.kt"), topLevelFunctions = functions.toList())

        Owner.CLASS_MEMBER ->
            KFileDecl(
                PKG,
                NES("Pair.kt"),
                classes = [KClassDecl(PKG, NES("Holder"), KPlainClass(), functions = functions.toList())],
            )

        Owner.INTERFACE_MEMBER ->
            KFileDecl(
                PKG,
                NES("Pair.kt"),
                classes = [KClassDecl(PKG, NES("Holder"), KInterface(), functions = functions.toList())],
            )
    }.let { KModule([it]) }
}

private val KNOWN_PAIRS = listOf(
    OverloadPair("arrow metered", "metered", receiver = FLOW, returnType = FLOW),
    OverloadPair(
        "arrow fixedRate",
        "fixedRate",
        trailing = [KTypeRef.BOOLEAN, BLOCK],
        defaulted = setOf(1, 2),
        returnType = FLOW,
    ),
    OverloadPair("coroutines delay", "delay", suspend = true),
    OverloadPair("coroutines withTimeout", "withTimeout", trailing = [BLOCK], suspend = true),
    OverloadPair("coroutines withTimeoutOrNull", "withTimeoutOrNull", trailing = [BLOCK], suspend = true),
    OverloadPair("coroutines debounce", "debounce", receiver = FLOW, returnType = FLOW),
    OverloadPair("coroutines sample", "sample", receiver = FLOW, returnType = FLOW),
    OverloadPair("coroutines onTimeout", "onTimeout", Owner.INTERFACE_MEMBER, trailing = [BLOCK]),
    OverloadPair("kotest eventually", "eventually", trailing = [BLOCK], suspend = true),
    OverloadPair("kotest continually", "continually", trailing = [BLOCK], suspend = true),
    OverloadPair("kotest until", "until", trailing = [BLOCK], suspend = true),
    OverloadPair(
        "coroutines-test runTest on a context",
        "runTest",
        leading = [BLOCK],
        trailing = [BLOCK],
        defaulted = setOf(0, 1),
    ),
    OverloadPair(
        "coroutines-test runTest on a scope",
        "runTest",
        receiver = FLOW,
        trailing = [BLOCK],
        defaulted = setOf(0),
    ),
    OverloadPair("coroutines-test advanceTimeBy extension", "advanceTimeBy", receiver = FLOW),
    OverloadPair("coroutines-test advanceTimeBy member", "advanceTimeBy", Owner.CLASS_MEMBER),
    OverloadPair("ktor GMTDate.plus", "plus", receiver = FLOW, operator = true, returnType = FLOW),
    OverloadPair("ktor GMTDate.minus", "minus", receiver = FLOW, operator = true, returnType = FLOW),
)

class ValueClassOverloadCollisionTest {
    private fun MappedModule.methods(owner: Owner): List<Scala3DefDef> = when (owner) {
        Owner.TOP_LEVEL ->
            units
                .single()
                .unit.objectDef
                .shouldNotBeNull()
                .methods

        else ->
            units
                .single()
                .unit.classDef
                .shouldNotBeNull()
                .methods
    }

    private fun Scala3DefDef.shape() = listOf(
        name,
        params.map { it.type },
        suspendClause != null,
        valueClassMangledHost,
        (synthesis as? Scala3DefaultForward)?.mask,
    )

    @TestFactory
    fun `every known Long and Duration pair keeps only the Long overload and reports one collision`() =
        KNOWN_PAIRS.map { pair ->
            DynamicTest.dynamicTest(pair.label) {
                val long = pair.decl(KTypeRef.LONG)
                val both = pair.module(long, pair.decl(DURATION)).mapped()
                val longOnly = pair.module(long).mapped()

                val kept = both.methods(pair.owner).filter { it.name == NES(pair.name) }
                kept.shouldNotBeEmpty()
                kept.map { it.shape() } shouldEqual
                    longOnly.methods(pair.owner).filter { it.name == NES(pair.name) }.map { it.shape() }

                val refusal = both.unsupported shouldHaveSingleRefusal UnsupportedConstruct.MEMBER_NAME_COLLISION
                refusal.declarationName.toString() shouldContain pair.name
                both.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
            }
        }

    @Test
    fun `a Duration overload with a distinct Scala signature is kept`() {
        val pair = OverloadPair("distinct", "wait", trailing = [KTypeRef.INT])
        val result = pair.module(pair.decl(KTypeRef.LONG), pair.decl(DURATION).copy(valueParameters = [])).mapped()

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 0)
        result.methods(Owner.TOP_LEVEL).filter { it.name == NES("wait") }.size shouldEqual 2
    }

    @Test
    fun `a Duration function without a Long twin is untouched`() {
        val pair = OverloadPair("alone", "alone", trailing = [KTypeRef.BOOLEAN], defaulted = setOf(1))
        val result = pair.module(pair.decl(DURATION)).mapped()

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 0)
        result.methods(Owner.TOP_LEVEL).filter { it.name == NES("alone") }.size shouldEqual 2
    }
}
