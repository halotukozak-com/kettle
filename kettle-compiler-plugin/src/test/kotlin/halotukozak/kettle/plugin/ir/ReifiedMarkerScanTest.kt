package halotukozak.kettle.plugin.ir

import halotukozak.kettle.metadata.InlineCalleeReader
import halotukozak.kettle.plugin.support.KettleCompilation
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.junit.jupiter.api.Test
import java.nio.file.Path

class ReifiedMarkerScanTest {
    private data class Verdict(val holdsMarker: Boolean?, val simple: Boolean)

    /** The verdicts are read inside the IR callback: lowering rewrites the bodies once generation returns. */
    private fun verdicts(source: String, callees: InlineCalleeReader? = null): Map<String, Verdict> {
        var captured: Map<String, Verdict>? = null
        val _ = KettleCompilation.compile(
            "Reified.kt" to source.trimIndent(),
            onIrModule = { module -> captured = module.reifiedFunctions(callees) },
        )
        return withClue("onIrModule never fired") { captured.shouldNotBeNull() }
    }

    private data class TypeOfVerdict(val simple: Boolean, val typeOfNames: List<String>)

    private fun typeOfNames(source: String): Map<String, TypeOfVerdict> {
        var captured: Map<String, TypeOfVerdict>? = null
        val _ = KettleCompilation.compile(
            "Reified.kt" to source.trimIndent(),
            onIrModule = { module ->
                captured = module.reifiedFunctionDecls().associate { function ->
                    function.name.asString() to TypeOfVerdict(
                        function.reifiedMarkersAreSimple(null),
                        function.reifiedTypeOfParameterNames(null).map { it.toString() },
                    )
                }
            },
        )
        return withClue("onIrModule never fired") { captured.shouldNotBeNull() }
    }

    private fun IrModuleFragment.reifiedFunctions(callees: InlineCalleeReader?): Map<String, Verdict> =
        reifiedFunctionDecls().associate {
            it.name.asString() to Verdict(it.hostHoldsReifiedMarker(callees), it.reifiedMarkersAreSimple(callees))
        }

    private val stdlibCallees = InlineCalleeReader(
        listOf(
            Path.of(
                Unit::class.java.protectionDomain.codeSource.location
                    .toURI(),
            ),
        ),
    )

    private fun IrModuleFragment.reifiedFunctionDecls(): List<IrSimpleFunction> = files
        .flatMap { file -> file.declarations.flatMap { it.withNestedFunctions() } }
        .filter { function -> function.typeParameters.any { it.isReified } }

    private fun IrDeclaration.withNestedFunctions(): List<IrSimpleFunction> = when (this) {
        is IrSimpleFunction -> [this]
        is IrClass -> declarations.flatMap { it.withNestedFunctions() }
        else -> []
    }

    @Test
    fun `a cast or class reference mentioning the type parameter only in a type argument leaves no marker`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> safeList(x: Any?): List<T>? = x as? List<T>

            inline fun <reified T> castArray(x: Any?): Array<T> = x as Array<T>

            inline fun <reified T> arrayClass(): Any = Array<T>::class

            inline fun <reified T> safeBare(x: Any?): T? = x as? T

            inline fun <reified T> listAndBare(x: Any?): Pair<List<T>?, T?> = (x as? List<T>) to (x as? T)
            """,
        )
        verdicts["safeList"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["castArray"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["arrayClass"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["safeBare"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["listAndBare"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `delegation to a same-module reified function with a simple body is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> isInstance(x: Any?): Boolean = x is T

            inline fun <reified T> viaIsInstance(x: Any?): Boolean = isInstance<T>(x)

            inline fun <reified T> twoLevels(x: Any?): Boolean = viaIsInstance<T>(x)
            """,
        )
        verdicts["viaIsInstance"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["twoLevels"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `a catchOrThrow-shaped companion member delegating with a lambda and constructor references is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            open class Outcome<out E, out A> {
                companion object {
                    @JvmStatic
                    inline fun <reified T : Throwable, R> catchOrThrow(f: () -> R): Outcome<T, R> =
                        catching<T, R, Outcome<T, R>>(f, ::Done, ::Failed)
                }
            }

            class Done<out A>(val value: A) : Outcome<Nothing, A>()

            class Failed<out E>(val error: E) : Outcome<E, Nothing>()

            inline fun <A, B> catchAll(block: () -> A, transform: (A) -> B, catch: (Throwable) -> B): B =
                try { transform(block()) } catch (e: Throwable) { catch(e) }

            inline fun <reified T : Throwable, A, B> catching(block: () -> A, transform: (A) -> B, catch: (T) -> B): B =
                catchAll(block, transform) { t: Throwable -> if (t is T) catch(t) else throw t }
            """,
        )
        verdicts["catchOrThrow"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `delegation the scan cannot follow stays unclassifiable, a lambda class of the followed callee is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> isInstance(x: Any?): Boolean = x is T

            inline fun <reified T> viaNestedArgument(x: Any?): Boolean = isInstance<List<T>>(x)

            inline fun <reified T> viaOtherModule(xs: List<Any?>): List<T> = xs.filterIsInstance<T>()

            fun <R> plainRun(f: () -> R): R = f()

            inline fun <reified T> checkedLater(x: Any?): Boolean = plainRun { x is T }

            inline fun <reified T> viaRegeneratedLambda(x: Any?): Boolean = checkedLater<T>(x)
            """,
        )
        verdicts["viaNestedArgument"] shouldEqual Verdict(holdsMarker = true, simple = false)
        verdicts["viaOtherModule"] shouldEqual Verdict(holdsMarker = true, simple = false)
        verdicts["viaRegeneratedLambda"]?.simple shouldEqual true
    }

    @Test
    fun `typeOf reached through a same-module reified function is simple and names the caller's parameters`() {
        val names = typeOfNames(
            """
            package kettle.sample

            import kotlin.reflect.typeOf

            inline fun <reified U> typeName(): String = typeOf<U>().toString()

            inline fun <reified K, reified V> pairName(): String = typeOf<Map<K, V?>>().toString()

            inline fun <reified T> viaTypeOf(): String = typeName<T>()

            inline fun <reified T> viaListArgument(): String = typeName<List<T>>()

            inline fun <reified T> twoLevels(): String = viaListArgument<T?>()

            inline fun <reified A, reified B> swapped(x: Any?): String = if (x is A) pairName<B, List<A>>() else ""
            """,
        )
        names["viaTypeOf"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["T"])
        names["viaListArgument"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["T"])
        names["twoLevels"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["T"])
        names["swapped"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["B", "A"])
    }

    @Test
    fun `an object expression with interface supertypes and simple operators is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            interface Matcher<A> {
                fun matches(value: Any?): Boolean

                fun cast(value: Any?): A
            }

            inline fun <reified T> matcher(): Matcher<T> = object : Matcher<T> {
                override fun matches(value: Any?): Boolean = value is T && value !is Unit

                override fun cast(value: Any?): T = (value as? T) ?: value as T
            }

            inline fun <reified T : Any> named(): Any = object {
                val label = T::class.simpleName

                override fun toString(): String = label ?: "?"
            }

            inline fun <reified T> switchInside(): Matcher<Int> = object : Matcher<Int> {
                override fun matches(value: Any?): Boolean = when (value as? Int) {
                    1 -> value is T
                    2 -> true
                    3 -> false
                    else -> false
                }

                override fun cast(value: Any?): Int = value as Int
            }

            enum class Color { RED, GREEN, BLUE }

            inline fun <reified T> enumSwitchInside(color: Color): Matcher<Int> = object : Matcher<Int> {
                override fun matches(value: Any?): Boolean = when (color) {
                    Color.RED -> value is T
                    Color.GREEN -> true
                    Color.BLUE -> false
                }

                override fun cast(value: Any?): Int = value as Int
            }

            inline fun <reified T> memberCall(x: Any?): Boolean = object { fun test(): Boolean = x is T }.test()
            """,
        )
        verdicts["matcher"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["named"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["switchInside"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["enumSwitchInside"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["memberCall"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `an object expression the post-compile clone cannot rebuild stays unclassifiable`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            import kotlin.reflect.typeOf

            interface Check {
                fun test(value: Any?): Boolean
            }

            abstract class TypeRef<A> : Check

            open class Base : Check {
                override fun test(value: Any?): Boolean = false
            }

            private fun hidden(value: Any?): Boolean = value != null

            fun <R> plainRun(f: () -> R): R = f()

            inline fun <reified T> keptInVariable(): Check {
                val check = object : Check {
                    override fun test(value: Any?): Boolean = value is T
                }
                return check
            }

            inline fun <reified T> genericSuper(): Check = object : TypeRef<T>() {
                override fun test(value: Any?): Boolean = value is T
            }

            inline fun <reified T> plainSuper(): Check = object : Base() {
                override fun test(value: Any?): Boolean = value is T
            }

            private inline fun <reified T> privateCall(): Check = object : Check {
                override fun test(value: Any?): Boolean = value is T && hidden(value)
            }

            inline fun <reified T> typeOfInside(): Check = object : Check {
                override fun test(value: Any?): Boolean = value is T && typeOf<T>().isMarkedNullable
            }

            inline fun <reified T> lambdaInside(): Check = object : Check {
                override fun test(value: Any?): Boolean = plainRun { value is T }
            }

            inline fun <reified T> nestedObject(): Check = object : Check {
                override fun test(value: Any?): Boolean = object : Check {
                    override fun test(value: Any?): Boolean = value is T
                }.test(value)
            }

            inline fun <reified T> defaultInside(): Check = object : Check {
                fun probe(value: Any?, strict: Boolean = value is T): Boolean = strict

                override fun test(value: Any?): Boolean = probe(value)
            }
            """,
        )
        val refused = listOf(
            "keptInVariable",
            "genericSuper",
            "plainSuper",
            "privateCall",
            "typeOfInside",
            "nestedObject",
            "defaultInside",
        )
        for (name in refused) {
            withClue(name) { verdicts[name]?.simple shouldEqual false }
        }
    }

    @Test
    fun `array creation and enum lookup of the type parameter are simple, of any other type they leave no marker`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> nulls(size: Int): Array<T?> = arrayOfNulls<T>(size)

            inline fun <reified T> pair(a: T, b: T): Array<T> = arrayOf(a, b)

            inline fun <reified T : Enum<T>> names(): List<String> = enumValues<T>().map { it.name }

            inline fun <reified T : Enum<T>> parse(name: String): T = enumValueOf<T>(name)

            inline fun <reified T> unrelated(size: Int): Int = arrayOfNulls<String>(size).size
            """,
        )
        for (name in listOf("nulls", "pair", "names", "parse")) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = true) }
        }
        verdicts["unrelated"] shouldEqual Verdict(holdsMarker = false, simple = false)
    }

    @Test
    fun `the class literal of an array of the type parameter is simple through a same-module callee`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified U : Any> classOf(): Any = U::class

            inline fun <reified U> isInstance(x: Any?): Boolean = x is U

            inline fun <reified T> viaCallee(): Any = classOf<Array<T>>()

            inline fun <reified T> nestedViaCallee(): Any = classOf<Array<Array<T>>>()

            inline fun <reified T> arrayIsCheck(x: Any?): Boolean = isInstance<Array<T>>(x)

            inline fun <reified T> nullableElement(): Any = classOf<Array<T?>>()

            inline fun <reified T> listClass(): Any = classOf<List<T>>()
            """,
        )
        for (name in listOf("viaCallee", "nestedViaCallee", "nullableElement")) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = true) }
        }
        for (name in listOf("arrayIsCheck", "listClass")) {
            withClue(name) { verdicts[name]?.simple shouldEqual false }
        }
    }

    @Test
    fun `a nullable spelling of the type parameter reaches the callee's operators like the parameter itself`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified U> isInstance(x: Any?): Boolean = x is U

            inline fun <reified U> cast(x: Any?): U = x as U

            inline fun <reified U> classOf(): Any = U::class

            inline fun <reified T> isNullable(x: Any?): Boolean = isInstance<T?>(x)

            inline fun <reified T> castNullable(x: Any?): T? = cast<T?>(x)

            inline fun <reified T> classOfNullable(): Any = classOf<T?>()

            inline fun <reified T> inList(x: Any?): Boolean = isInstance<List<T?>>(x)
            """,
        )
        for (name in listOf("isNullable", "castNullable", "classOfNullable")) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = true) }
        }
        withClue("inList") { verdicts["inList"]?.simple shouldEqual false }
    }

    @Test
    fun `a lambda inside an object expression follows the rules of the object expression`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            interface Check {
                fun test(value: Any?): Boolean
            }

            fun <R> plainRun(f: () -> R): R = f()

            inline fun <reified T> markerFree(): Check = object : Check {
                override fun test(value: Any?): Boolean = value is T && plainRun { value != null }
            }

            inline fun <reified T> markerInside(): Check = object : Check {
                override fun test(value: Any?): Boolean = plainRun { value is T }
            }
            """,
        )
        verdicts["markerFree"]?.simple shouldEqual true
        verdicts["markerInside"]?.simple shouldEqual true
    }

    @Test
    fun `a suspend member of an object expression is simple only while it makes no suspend call`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            interface Matcher {
                suspend fun match(value: Any?): Boolean
            }

            suspend fun pause(): Boolean = true

            inline fun <reified T> plainSuspend(): Matcher = object : Matcher {
                override suspend fun match(value: Any?): Boolean = value is T
            }

            inline fun <reified T> suspending(): Matcher = object : Matcher {
                override suspend fun match(value: Any?): Boolean = value is T && pause()
            }
            """,
        )
        verdicts["plainSuspend"]?.simple shouldEqual true
        verdicts["suspending"]?.simple shouldEqual false
    }

    @Test
    fun `a combine over an array factory and a suspend transform behind a crossinline source builder is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            interface Sink<in T> {
                suspend fun emit(value: T)
            }

            interface Source<out T> {
                suspend fun collect(sink: Sink<T>)
            }

            inline fun <T> sourceOf(crossinline block: suspend Sink<T>.() -> Unit): Source<T> = object : Source<T> {
                override suspend fun collect(sink: Sink<T>) {
                    sink.block()
                }
            }

            suspend fun <T : Any, R> combineLatest(
                sink: Sink<R>,
                sources: Array<Source<T>>,
                arrayFactory: () -> Array<T?>,
                transform: suspend Sink<R>.(Array<T>) -> Unit,
            ) {}

            inline fun <reified T : Any, R> combineAll(
                sources: List<Source<T>>,
                crossinline transform: suspend (Array<T>) -> R,
            ): Source<R> {
                val sourceArray = sources.toTypedArray()
                return sourceOf {
                    combineLatest(this, sourceArray, { arrayOfNulls<T>(sourceArray.size) }, { emit(transform(it)) })
                }
            }
            """,
            stdlibCallees,
        )
        verdicts["combineAll"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `an array creation over a class type mentioning the parameter leaves no marker but one over an array of it does`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> ofLists(values: List<List<T>>): Array<List<T>> = values.toTypedArray()

            inline fun <reified T> ofArrays(values: List<Array<T>>): Array<Array<T>> = values.toTypedArray()
            """,
            stdlibCallees,
        )
        verdicts["ofLists"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["ofArrays"] shouldEqual Verdict(holdsMarker = true, simple = false)
    }

    @Test
    fun `a lambda compiled into a class of the host's own is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            fun <R> plainRun(f: () -> R): () -> R = f

            inline fun <R> keep(noinline f: () -> R): () -> R = f

            inline fun <reified T> isInstance(x: Any?): Boolean = x is T

            inline fun <reified T> viaPlain(x: Any?): () -> Boolean = plainRun { x is T }

            inline fun <reified T> viaNoinline(x: Any?): () -> Boolean = keep { isInstance<T>(x) }

            inline fun <reified T : Throwable, A> (() -> A).catching(crossinline recover: (T) -> A): () -> A =
                { try { this() } catch (t: Throwable) { if (t is T) recover(t) else throw t } }
            """,
        )
        verdicts["viaPlain"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["viaNoinline"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["catching"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `a crossinline lambda and a SAM lambda are simple, a lambda nested in an inlined lambda is not`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            import kotlin.reflect.typeOf

            fun <R> plainRun(f: () -> R): () -> R = f

            inline fun <R> inlineRun(f: () -> R): R = f()

            inline fun <R> splitRun(crossinline f: () -> R): R = Runnable { f() }.let { f() }

            inline fun <reified T> viaCrossinline(x: Any?): Boolean = splitRun { x is T }

            inline fun <reified T> viaSam(x: Any?): Runnable = Runnable { check(x is T) }

            inline fun <reified T> nestedInInlined(x: Any?): () -> Boolean = inlineRun { plainRun { x is T } }

            inline fun <reified T> nestedLambda(x: Any?): () -> () -> Boolean = plainRun { plainRun { x is T } }

            inline fun <reified T> typeOfInside(): () -> String = plainRun { typeOf<T>().toString() }

            inline fun <reified U> typeName(): String = typeOf<U>().toString()

            inline fun <reified T> typeOfThroughCallee(): () -> String = plainRun { typeName<List<T>>() }
            """,
        )
        val refused = listOf(
            "nestedInInlined",
            "typeOfInside",
            "typeOfThroughCallee",
        )
        for (name in refused) {
            withClue(name) { verdicts[name]?.simple shouldEqual false }
        }
        withClue("viaCrossinline") { verdicts["viaCrossinline"]?.simple shouldEqual true }
        withClue("viaSam") { verdicts["viaSam"]?.simple shouldEqual true }
        withClue("nestedLambda") { verdicts["nestedLambda"]?.simple shouldEqual true }
    }

    @Test
    fun `a suspend lambda of the host is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            fun <R> suspendRun(f: suspend () -> R): suspend () -> R = f

            suspend fun respond(v: String): String = v

            inline fun <reified T> viaSuspend(x: Any?): suspend () -> Boolean = suspendRun { x is T }

            inline fun <reified T> suspendCallInside(x: Any?): suspend () -> String = suspendRun { respond((x is T).toString()) }

            """,
        )
        verdicts["viaSuspend"]?.simple shouldEqual true
        verdicts["suspendCallInside"]?.simple shouldEqual true
    }

    @Test
    fun `a suspend host that returns the value it held across a suspending lambda call is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            class Node

            suspend inline fun <S : Node> addChild(state: S, init: suspend S.() -> Unit): S {
                state.init()
                return state
            }

            suspend inline fun <S : Node> addLast(state: S, init: suspend S.() -> Unit): S = addChild(state, init)

            suspend fun record(node: Node) {}

            suspend inline fun <S : Node> addTwice(state: S, init: suspend S.() -> Unit): S {
                record(state)
                state.init()
                return state
            }

            suspend inline fun <reified T> held(x: Any?, init: suspend Node.() -> Unit): Node =
                addChild(if (x is T) Node() else Node(), init)

            suspend inline fun <reified T> heldTwoLevels(x: Any?, init: suspend Node.() -> Unit): Node =
                addLast(if (x is T) Node() else Node(), init)

            suspend inline fun <reified T> notHeld(x: Any?, init: suspend Node.() -> Unit): Node =
                addTwice(if (x is T) Node() else Node(), init)
            """,
        )
        verdicts["held"]?.simple shouldEqual true
        verdicts["heldTwoLevels"]?.simple shouldEqual true
        verdicts["notHeld"]?.simple shouldEqual false
    }

    @Test
    fun `a suspend host calling an inline suspend callee that runs code after its one suspend call is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            open class Node {
                var initial: Node? = null
            }

            suspend inline fun <S : Node> Node.addChild(state: S, init: suspend S.() -> Unit): S {
                state.init()
                return state
            }

            suspend inline fun <S : Node> Node.addInitial(state: S, init: suspend S.() -> Unit): S {
                addChild(state, init)
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.addNested(state: S, init: suspend S.() -> Unit): S {
                val added = addInitial(state, init)
                initial = added
                return added
            }

            fun interface Probe {
                fun accepts(value: Any?): Boolean
            }

            inline fun <reified D : Any> probe(): Probe = object : Probe {
                override fun accepts(value: Any?): Boolean = value is D
            }

            class Holder(val probe: Probe) : Node()

            suspend inline fun <reified T : Any> initialNode(init: suspend Node.() -> Unit): Node =
                Node().addInitial(Holder(probe<T>()), init)

            suspend inline fun <reified T> initialChecked(x: Any?, init: suspend Node.() -> Unit): Node =
                Node().addInitial(if (x is T) Node() else Node(), init)

            suspend inline fun <reified T> nestedNode(x: Any?, init: suspend Node.() -> Unit): Node =
                Node().addNested(if (x is T) Node() else Node(), init)
            """,
        )
        verdicts["initialNode"]?.simple shouldEqual true
        verdicts["initialChecked"]?.simple shouldEqual true
        verdicts["nestedNode"]?.simple shouldEqual true
    }

    @Test
    fun `an inline suspend callee that suspends twice, inside try, with a lambda expression or nested too deep stays unclassifiable`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            class Node {
                var initial: Node? = null
            }

            suspend fun record(node: Node) {}

            suspend inline fun <S : Node> Node.addTwice(state: S, init: suspend S.() -> Unit): S {
                record(state)
                state.init()
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.addGuarded(state: S, init: suspend S.() -> Unit): S {
                try {
                    state.init()
                } finally {
                    initial = state
                }
                return state
            }

            suspend inline fun <S : Node> Node.addWithLambda(state: S, init: suspend S.() -> Unit): S {
                state.init()
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.hop1(state: S, init: suspend S.() -> Unit): S {
                hop2(state, init)
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.hop2(state: S, init: suspend S.() -> Unit): S {
                hop3(state, init)
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.hop3(state: S, init: suspend S.() -> Unit): S {
                hop4(state, init)
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.hop4(state: S, init: suspend S.() -> Unit): S {
                hop5(state, init)
                initial = state
                return state
            }

            suspend inline fun <S : Node> Node.hop5(state: S, init: suspend S.() -> Unit): S {
                state.init()
                initial = state
                return state
            }

            suspend inline fun <reified T> twice(x: Any?, init: suspend Node.() -> Unit): Node =
                Node().addTwice(if (x is T) Node() else Node(), init)

            suspend inline fun <reified T> guarded(x: Any?, init: suspend Node.() -> Unit): Node =
                Node().addGuarded(if (x is T) Node() else Node(), init)

            suspend inline fun <reified T> withLambda(x: Any?): Node =
                Node().addWithLambda(if (x is T) Node() else Node(), { record(this) })

            suspend inline fun <reified T> tooDeep(x: Any?, init: suspend Node.() -> Unit): Node =
                Node().hop1(if (x is T) Node() else Node(), init)

            suspend inline fun <reified T> callerGuarded(x: Any?, init: suspend Node.() -> Unit): Node {
                val node = Node()
                try {
                    node.hop5(if (x is T) Node() else Node(), init)
                } finally {
                    node.initial = node
                }
                return node
            }
            """,
        )
        verdicts["twice"]?.simple shouldEqual false
        verdicts["guarded"]?.simple shouldEqual false
        verdicts["withLambda"]?.simple shouldEqual false
        verdicts["tooDeep"]?.simple shouldEqual false
        verdicts["callerGuarded"]?.simple shouldEqual false
    }

    @Test
    fun `a suspend lambda of the host may hold typeOf and suspend calls that are not tail calls`() {
        val names = typeOfNames(
            """
            package kettle.sample

            import kotlin.reflect.typeOf

            fun <R> suspendRun(f: suspend () -> R): suspend () -> R = f

            suspend fun respond(v: String): String = v

            inline fun <reified U> typeName(): String = typeOf<U>().toString()

            suspend inline fun <reified U> typeNameLater(): String = respond(typeName<U>())

            inline fun <reified T> typeOfInSuspend(): suspend () -> String = suspendRun { typeOf<T>().toString() }

            inline fun <reified T> calleeInSuspend(): suspend () -> String = suspendRun { respond(typeName<List<T>>()) }

            inline fun <reified T> suspendCalleeInSuspend(): suspend () -> String =
                suspendRun { respond(typeNameLater<T>()) }

            inline fun <reified T> typeOfInObject(): () -> String = object : () -> String {
                override fun invoke(): String = typeOf<T>().toString()
            }
            """,
        )
        names["typeOfInSuspend"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["T"])
        names["calleeInSuspend"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["T"])
        names["suspendCalleeInSuspend"] shouldEqual TypeOfVerdict(simple = true, typeOfNames = ["T"])
        names["typeOfInObject"]?.simple shouldEqual false
    }

    @Test
    fun `a suspend host is simple when every suspend call is a tail call that kotlinc returns unchanged`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            class Service {
                suspend fun fetch(v: String): String = v
            }

            suspend fun respond(v: String): String = v

            suspend fun <R> echo(v: R): R = v

            suspend fun length(v: String): Int = v.length

            suspend fun present(v: Any?): Boolean = v != null

            inline fun <R> inlineRun(f: () -> R): R = f()

            suspend fun record(v: String) {}

            suspend inline fun <reified T> unitResult(x: Any?) = record((x is T).toString())

            suspend inline fun <reified T> ifElse(x: Any?): String = if (x is T) respond("a") else respond("b")

            suspend inline fun <reified T> earlyReturn(x: Any?): String {
                if (x is T) return respond("a")
                return respond("b")
            }

            suspend inline fun <reified T> whenBranches(x: Any?, n: Int): String = when {
                x is T -> respond("a")
                n > 0 -> echo("b")
                else -> respond("c")
            }

            suspend inline fun <reified T> blockBranch(x: Any?): String = if (x is T) {
                val label = x.toString()
                respond(label)
            } else {
                respond("b")
            }

            suspend inline fun <reified T> logical(x: Any?): Boolean = x is T && present(x)

            suspend inline fun <reified T> member(x: Any?, service: Service): String = service.fetch((x is T).toString())

            suspend inline fun <reified T> boxed(x: Any?): Int = length((x is T).toString())

            suspend inline fun <reified T> lambdaCall(x: Any?, block: suspend (Boolean) -> String): String = block(x is T)

            suspend inline fun <reified T> defaulted(x: Any?, label: String = "l"): String =
                if (x is T) respond(label) else respond("b")

            suspend inline fun <reified T> blockUnit(x: Any?) {
                record((x is T).toString())
            }

            suspend inline fun <reified T> blockUnitBranches(x: Any?) {
                if (x is T) record("a") else record("b")
            }

            suspend inline fun <reified T> inner(x: Any?): String = respond((x is T).toString())

            suspend inline fun <reified T> innerUnit(x: Any?) {
                record((x is T).toString())
            }

            suspend inline fun <reified T> delegating(x: Any?): String? = inner<T>(x)
            """,
        )
        val simple = listOf(
            "ifElse",
            "earlyReturn",
            "whenBranches",
            "blockBranch",
            "logical",
            "member",
            "boxed",
            "lambdaCall",
            "defaulted",
            "unitResult",
            "blockUnit",
            "blockUnitBranches",
            "delegating",
        )
        for (name in simple) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = true) }
        }
    }

    @Test
    fun `a suspend call kotlinc does not return unchanged with the host's continuation stays unclassifiable`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            @JvmInline
            value class Tag(val value: String)

            suspend fun respond(v: String): String = v

            suspend fun fail(v: String): Nothing = error(v)

            suspend fun tag(v: String): Tag = Tag(v)

            suspend fun padded(v: String, pad: String = " "): String = v + pad

            suspend fun present(v: Any?): Boolean = v != null

            suspend inline fun inlined(v: String): String = respond(v)

            inline fun <R> inlineRun(f: () -> R): R = f()

            suspend inline fun <reified T> nothingResult(x: Any?): String = fail((x is T).toString())

            suspend inline fun <reified T> valueClassResult(x: Any?): Tag = tag((x is T).toString())

            suspend inline fun <reified T> omittedDefault(x: Any?): String = padded((x is T).toString())

            suspend inline fun <reified T> inlineCallee(x: Any?): String = inlined((x is T).toString())

            suspend inline fun <reified T> usedResult(x: Any?): String = respond(respond((x is T).toString()))

            suspend inline fun <reified T> storedResult(x: Any?): String {
                val result = respond((x is T).toString())
                return result
            }

            suspend inline fun <reified T> storedParameter(x: Any?, n: String): String {
                val result = respond(n)
                return result + (x is T)
            }

            suspend inline fun <reified T> inCondition(x: Any?): String = if (present(x) && x is T) respond("a") else "b"

            suspend inline fun <reified T> inTry(x: Any?): String = try {
                respond((x is T).toString())
            } catch (e: IllegalStateException) {
                "failed"
            }

            suspend inline fun <reified T> elvis(x: Any?): String = (x as? T)?.let { respond(it.toString()) } ?: respond("n")

            suspend inline fun <reified T> inInlinedLambda(x: Any?): String = inlineRun { respond((x is T).toString()) }

            suspend inline fun <reified T> inLambda(x: Any?): String {
                inlineRun { if (x is T) return respond("a") }
                return respond("b")
            }

            suspend fun record(v: String) {}

            suspend inline fun <reified T> unitInInlinedLambda(x: Any?) {
                inlineRun { record((x is T).toString()) }
            }

            suspend inline fun <reified T> respondUnit(x: Any?) { record((x is T).toString()) }

            suspend inline fun <reified T> statusThenRespond(x: Any?) {
                record("status")
                respondUnit<T>(x)
            }

            inline fun <reified T> typeInfoOf(): String {
                val kind = try { T::class.toString() } catch (e: Throwable) { null }
                return kind ?: "none"
            }

            suspend fun respondTyped(message: Any?, info: String) {}

            suspend inline fun <reified T> respondInline(message: T) { respondTyped(message, typeInfoOf<T>()) }

            suspend inline fun <reified T> respondAfterStatus(status: String, message: T) {
                record(status)
                respondInline(message)
            }

            suspend inline fun <reified T> blockUnitNotLast(x: Any?) {
                record((x is T).toString())
                record("after")
            }

            suspend inline fun <reified T> inner(x: Any?): String = respond((x is T).toString())

            suspend inline fun <reified T> delegatingResultUsed(x: Any?): String = inner<T>(x) + "!"

            suspend inline fun <reified T> delegatingStored(x: Any?): String {
                val result = inner<T>(x)
                return result
            }

            suspend inline fun <reified T> delegatingInTry(x: Any?): String = try {
                inner<T>(x)
            } catch (e: IllegalStateException) {
                "failed"
            }
            """,
        )
        val refused = listOf(
            "nothingResult",
            "valueClassResult",
            "omittedDefault",
            "inlineCallee",
            "inLambda",
            "unitInInlinedLambda",
            "statusThenRespond",
            "respondAfterStatus",
        )
        for (name in refused) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = false) }
        }
        for (name in listOf("delegatingResultUsed", "delegatingStored", "delegatingInTry")) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = true) }
        }
        for (name in listOf("elvis", "inInlinedLambda")) {
            withClue(name) { verdicts[name] shouldEqual Verdict(holdsMarker = true, simple = true) }
        }
        verdicts["inCondition"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["blockUnitNotLast"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["usedResult"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["storedParameter"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["storedResult"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["usedResult"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["blockUnitNotLast"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["inCondition"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["inTry"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `a when inside an inlined lambda stays simple whatever switch kotlinc compiles it to`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            enum class Color { RED, GREEN, BLUE }

            inline fun <R> inlineRun(f: () -> R): R = f()

            inline fun <reified T> intSwitch(x: Any?, n: Int): String = inlineRun {
                if (x is T) when (n) { 1 -> "one"; 2 -> "two"; 3 -> "three"; else -> "many" } else "no"
            }

            inline fun <reified T> stringSwitch(x: Any?, s: String): Int = inlineRun {
                if (x is T) when (s) { "a" -> 1; "b" -> 2; "c" -> 3; else -> 0 } else -1
            }

            inline fun <reified T> multiConstantSwitch(x: Any?, n: Int): Int = inlineRun {
                if (x is T) when (n) { 1, 2 -> 1; 3 -> 2; 4 -> 3; else -> 0 } else -1
            }

            inline fun <reified T> enumSwitch(x: Any?, c: Color): Int = inlineRun {
                if (x is T) when (c) { Color.RED -> 1; Color.GREEN -> 2; Color.BLUE -> 3 } else -1
            }

            inline fun <reified T> shortSwitch(x: Any?, n: Int): Int = inlineRun {
                if (x is T) when (n) { 1 -> 1; else -> 0 } else -1
            }

            inline fun <reified T> conditionChain(x: Any?, n: Int): String = inlineRun {
                if (x is T) when { n < 0 -> "neg"; n == 0 -> "zero"; n < 10 -> "small"; else -> "big" } else "no"
            }

            inline fun <reified T> typeChain(x: Any?, y: Any?): String = inlineRun {
                if (x is T) when (y) { is String -> "s"; is Int -> "i"; is Long -> "l"; else -> "o" } else "no"
            }
            """,
        )
        verdicts["intSwitch"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["stringSwitch"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["multiConstantSwitch"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["enumSwitch"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["shortSwitch"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["conditionChain"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["typeChain"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `a suspend host that hands a lambda holding a reified call to a non-inline suspend function inside try and finally is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            class Response(val payload: String)

            suspend fun load(payload: String): String = payload

            suspend inline fun <reified T> Response.read(): T = load(payload) as T

            suspend fun <R> runIn(context: String, block: suspend () -> R): R = block()

            class Statement(@PublishedApi internal val flag: Boolean) {
                @PublishedApi
                internal fun complete() {}

                suspend fun fetch(): Response = Response("r")

                suspend inline fun <reified T> body(noinline block: suspend (T) -> String): String {
                    val response = fetch()
                    try {
                        val result = if (flag) {
                            runIn("engine") {
                                val value = response.read<T>()
                                block(value)
                            }
                        } else {
                            val value = response.read<T>()
                            block(value)
                        }
                        return result
                    } finally {
                        complete()
                    }
                }

                suspend inline fun <reified T> lambdaOnly(noinline block: suspend (T) -> String): String {
                    val response = fetch()
                    return runIn("engine") {
                        val value = response.read<T>()
                        block(value)
                    }
                }

                suspend inline fun <reified T> directOnly(noinline block: suspend (T) -> String): String {
                    val response = fetch()
                    val value = response.read<T>()
                    return block(value)
                }
            }
            """,
        )
        verdicts.filterValues { !it.simple }.keys shouldEqual emptySet()
    }
}
