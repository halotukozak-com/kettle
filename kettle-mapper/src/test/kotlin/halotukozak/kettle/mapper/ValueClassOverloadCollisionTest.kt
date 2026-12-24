package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3In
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
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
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
    val isAbstract: Boolean = false,
) {
    /** Whether a Duration parameter of this shape keeps its own Scala type: all but an abstract suspend one. */
    val bridgeable: Boolean get() = !isAbstract || !suspend

    fun decl(time: KTypeRef): KFunctionDecl {
        val types = leading + time + trailing
        return KFunctionDecl(
            NES(name),
            returnType,
            valueParameters = types.mapIndexed { i, t -> KValueParam(NES("p$i"), t, hasDefault = i in defaulted) },
            extensionReceiver = receiver?.let { KValueParam(NES("receiver"), it) },
            isSuspend = suspend,
            isOperator = operator,
            isAbstract = isAbstract,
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
    OverloadPair("coroutines onTimeout", "onTimeout", Owner.INTERFACE_MEMBER, trailing = [BLOCK], isAbstract = true),
    OverloadPair(
        "abstract member with a defaulted parameter",
        "onTimeout",
        Owner.INTERFACE_MEMBER,
        trailing = [BLOCK],
        defaulted = setOf(1),
        isAbstract = true,
    ),
    OverloadPair(
        "abstract suspend member",
        "onTimeout",
        Owner.INTERFACE_MEMBER,
        trailing = [BLOCK],
        suspend = true,
        isAbstract = true,
    ),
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
    fun `every known Long and Duration pair that cannot be bridged keeps only the Long overload and reports one collision`() =
        KNOWN_PAIRS.filterNot { it.bridgeable }.map { pair ->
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

    @TestFactory
    fun `every known Long and Duration pair that can be bridged keeps both overloads with distinct Scala types`() =
        KNOWN_PAIRS.filter { it.bridgeable }.map { pair ->
            DynamicTest.dynamicTest(pair.label) {
                val result = pair.module(pair.decl(KTypeRef.LONG), pair.decl(DURATION)).mapped()

                result.unsupported.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 0)
                val overloads = result.methods(pair.owner).filter { it.name == NES(pair.name) && it.synthesis == null }
                overloads.size shouldEqual 2
                val index = pair.leading.size
                val duration = overloads.single { it.valueClassMangledHost }
                duration.params[index].type shouldEqual DURATION.toScala3In([])
                duration.directBridgeParamIndices shouldEqual setOf(index)
                val long = overloads.single { !it.valueClassMangledHost }
                long.params[index].type shouldEqual KTypeRef.LONG.toScala3In([])
                long.directBridgeParamIndices shouldEqual emptySet()
            }
        }

    @Test
    fun `a Duration overload with a distinct arity is kept`() {
        val pair = OverloadPair("distinct", "wait", trailing = [KTypeRef.INT])
        val result = pair.module(pair.decl(KTypeRef.LONG), pair.decl(DURATION).copy(valueParameters = [])).mapped()

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 0)
        result.methods(Owner.TOP_LEVEL).filter { it.name == NES("wait") }.size shouldEqual 2
    }

    @Test
    fun `arrow fixedRate keeps the whole Duration family beside the Long family`() {
        val pair = KNOWN_PAIRS.single { it.name == "fixedRate" }
        val durationFamily = pair
            .module(pair.decl(KTypeRef.LONG), pair.decl(DURATION))
            .mapped()
            .methods(Owner.TOP_LEVEL)
            .filter { it.name == NES("fixedRate") && it.valueClassMangledHost }

        val duration = DURATION.toScala3In([])
        val flag = KTypeRef.BOOLEAN.toScala3In([])
        val block = BLOCK.toScala3In([])
        durationFamily.map {
            it.params.map { p ->
                p.type
            } to (it.synthesis as? Scala3DefaultForward)?.mask
        } shouldEqual
            listOf(
                listOf(duration, flag, block) to null,
                listOf(duration, flag) to 4,
                listOf(duration) to 6,
                listOf(duration, block) to 2,
            )
    }

    @Test
    fun `a Duration function with a defaulted parameter keeps Duration in every overload`() {
        val pair = OverloadPair("alone", "alone", trailing = [KTypeRef.BOOLEAN], defaulted = setOf(1))
        val defs = pair
            .module(pair.decl(DURATION))
            .mapped()
            .methods(Owner.TOP_LEVEL)
            .filter { it.name == NES("alone") }

        defs.size shouldEqual 2
        defs.forEach { def ->
            def.params[0].type shouldEqual DURATION.toScala3In([])
            def.directBridgeParamIndices shouldEqual setOf(0)
        }
    }

    @Test
    fun `a bridgeable Duration return and receiver keep the Duration type`() {
        val twice = KFunctionDecl(
            NES("twice"),
            DURATION,
            valueParameters = [KValueParam(NES("d"), DURATION)],
            extensionReceiver = KValueParam(NES("receiver"), DURATION),
        )
        val def = KModule([KFileDecl(PKG, NES("Pair.kt"), topLevelFunctions = [twice])])
            .mapped()
            .methods(Owner.TOP_LEVEL)
            .single { it.name == NES("twice") }

        def.returnType shouldEqual DURATION.toScala3In([])
        def.receiverParam?.type shouldEqual DURATION.toScala3In([])
        def.params.single().type shouldEqual DURATION.toScala3In([])
        def.directBridgeReturn.shouldBeTrue()
        def.directBridgeReceiver.shouldBeTrue()
        def.directBridgeParamIndices shouldEqual setOf(0)
        def.directBridgeUnderlying[0] shouldEqual KTypeRef.LONG.toScala3In([])
    }

    @Test
    fun `an operator returning a bridged Duration keeps both the plain name and the symbolic alias`() {
        val minus = KFunctionDecl(
            NES("minus"),
            DURATION,
            valueParameters = [KValueParam(NES("other"), FLOW)],
            extensionReceiver = KValueParam(NES("receiver"), FLOW),
            isOperator = true,
        )
        val result = KModule([KFileDecl(PKG, NES("Pair.kt"), topLevelFunctions = [minus])]).mapped()

        val defs = result.methods(Owner.TOP_LEVEL).filter { it.name == NES("minus") || it.name == NES("-") }
        defs.map { it.name } shouldEqual [NES("minus"), NES("-")]
        defs.forAll { it.directBridgeReturn.shouldBeTrue() }
        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 0)
    }

    @Test
    fun `a Duration function without a Long twin is untouched`() {
        val pair = OverloadPair("alone", "alone", trailing = [KTypeRef.BOOLEAN], defaulted = setOf(1))
        val result = pair.module(pair.decl(DURATION)).mapped()

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 0)
        result.methods(Owner.TOP_LEVEL).filter { it.name == NES("alone") }.size shouldEqual 2
    }
}
