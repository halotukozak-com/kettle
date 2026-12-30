@file:JvmName("CloneHosts")

package halotukozak.kettle.emitter.reified

import java.util.concurrent.CountDownLatch
import java.util.function.Supplier
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

// Real kotlinc output for `inline fun <reified T>` hosts that build a suspend lambda or a chain of anonymous
// classes: the fallback bodies of these functions instantiate marker-bearing classes, which is what the cloner
// copies. The tests read this file's own class bytes.

/** Suspends for real: the value is delivered from another thread, so the caller's state machine must resume. */
suspend fun <T> onAnotherThread(value: T): T = suspendCoroutine { continuation ->
    Thread { continuation.resume(value) }.start()
}

/** Runs [block] to completion on the calling thread's behalf and returns its result or rethrows its failure. */
fun <T> runSuspending(block: suspend () -> T): T {
    val done = CountDownLatch(1)
    var outcome: Result<T>? = null
    block.startCoroutine(
        Continuation(EmptyCoroutineContext) {
            outcome = it
            done.countDown()
        },
    )
    done.await()
    return checkNotNull(outcome).getOrThrow()
}

/** A suspend lambda that suspends twice and holds an as-cast, an is-check, a class literal and a `typeOf`. */
inline fun <reified T> route(crossinline body: suspend (T) -> String): suspend (Any?) -> String = { x ->
    val first = onAnotherThread("first:" + (x is T))
    val second = onAnotherThread(T::class.java.simpleName + "/" + typeOf<T>())
    body(x as T) + "|" + first + "|" + second
}

/** A suspend lambda that holds an is-check and a class literal only (marker kinds 3 and 4). */
inline fun <reified T> routeClass(): suspend (Any?) -> String = { x ->
    onAnotherThread((x is T).toString() + ":" + T::class.java.simpleName)
}

/** A suspend lambda holding a safe cast. */
inline fun <reified T> routeSafe(): suspend (Any?) -> Any? = { x -> onAnotherThread(x as? T) }

/** An anonymous class whose method holds a safe cast to the reified parameter. */
inline fun <reified T> safeMatcher(): Probe = object : Probe {
    override fun probe(x: Any?): Any? = (x as? T)?.let { "hit:$it" } ?: "miss"
}

/** A suspend lambda holding a nullable is-check (`x is T?`) and its negation. */
inline fun <reified T> routeNullableIs(): suspend (Any?) -> String = { x ->
    onAnotherThread((x is T?).toString() + ":" + (x !is T?))
}

/** An anonymous class whose method holds a nullable is-check inside a `when`. */
inline fun <reified T> nullableIsMatcher(): Probe = object : Probe {
    override fun probe(x: Any?): Any? = when (x) {
        is T? -> "in"
        else -> "out"
    }
}

interface Probe {
    fun probe(x: Any?): Any?
}

/** A suspend lambda whose `typeOf` is nullable. */
inline fun <reified T> routeNullable(): suspend () -> KType = { onAnotherThread(typeOf<T?>()) }

/** A suspend lambda with two reified parameters, one parameter reaching a nested `typeOf`. */
inline fun <reified A, reified B> routePair(): suspend (Any?) -> String = { x ->
    onAnotherThread(typeOf<A>().toString() + "/" + (x is B) + "/" + typeOf<Map<A, B>>())
}

/** Three anonymous classes in a chain, the innermost one holding the `typeOf`. */
inline fun <reified T> chain(): Supplier<Any> = object : Supplier<Any> {
    override fun get(): Any = object : Supplier<Any> {
        override fun get(): Any = object : Supplier<Any> {
            override fun get(): Any = typeOf<T>()
        }
    }
}

/** A suspend lambda inside an anonymous object: the suspend lambda is reached through a plain clone. */
inline fun <reified T> objectOverRoute(): Supplier<suspend () -> String> = object : Supplier<suspend () -> String> {
    override fun get(): suspend () -> String = { onAnotherThread(typeOf<T>().toString()) }
}

interface CloneSink {
    suspend fun emit(value: Any?)
}

interface CloneSource {
    suspend fun collect(sink: CloneSink)
}

/** The shape of kotlinx.coroutines `Flow.filter`: an anonymous source whose suspend `collect` wraps an anonymous sink. */
inline fun CloneSource.keepIf(crossinline predicate: suspend (Any?) -> Boolean): CloneSource {
    val upstream = this
    return object : CloneSource {
        override suspend fun collect(sink: CloneSink) {
            upstream.collect(
                object : CloneSink {
                    override suspend fun emit(value: Any?) {
                        if (predicate(value)) sink.emit(value)
                    }
                },
            )
        }
    }
}

/** The shape of `Flow.filterIsInstance`: the reified lambda sits in nested classes with continuation state machines. */
inline fun <reified R> CloneSource.keepInstances(): CloneSource = keepIf { it is R }

interface TypedSink<in T> {
    suspend fun emit(value: T)
}

interface TypedSource<out T> {
    suspend fun collect(sink: TypedSink<T>)
}

suspend fun <T : Any, R> combineLatest(
    sink: TypedSink<R>,
    sources: Array<TypedSource<T>>,
    arrayFactory: () -> Array<T?>,
    transform: suspend TypedSink<R>.(Array<T>) -> Unit,
) {
    val latest = arrayFactory()
    for ((index, source) in sources.withIndex()) {
        source.collect(
            object : TypedSink<T> {
                override suspend fun emit(value: T) {
                    latest[index] = value
                }
            },
        )
    }
    sink.transform(latest.requireNoNulls())
}

/** The shape of `combine(Iterable<Flow<T>>)`: a reified array factory and a transform inside an anonymous source. */
inline fun <reified T : Any, R> combineAll(
    sources: List<TypedSource<T>>,
    crossinline transform: suspend (Array<T>) -> R,
): TypedSource<R> {
    val sourceArray = sources.toTypedArray()
    return object : TypedSource<R> {
        override suspend fun collect(sink: TypedSink<R>) {
            combineLatest(sink, sourceArray, { arrayOfNulls<T>(sourceArray.size) }, { emit(transform(it)) })
        }
    }
}

fun arrayDescriber(): suspend (Array<String>) -> String = { values ->
    values::class.java.simpleName + values.joinToString("+")
}

fun <T> typedSourceOf(vararg values: T): TypedSource<T> = object : TypedSource<T> {
    override suspend fun collect(sink: TypedSink<T>) {
        for (value in values) sink.emit(value)
    }
}

fun <T> collectTyped(source: TypedSource<T>): List<T> = runSuspending {
    val seen = mutableListOf<T>()
    source.collect(
        object : TypedSink<T> {
            override suspend fun emit(value: T) {
                seen += value
            }
        },
    )
    seen
}

fun sourceOf(vararg values: Any?): CloneSource = object : CloneSource {
    override suspend fun collect(sink: CloneSink) {
        for (value in values) {
            sink.emit(onAnotherThread(value))
        }
    }
}

fun collectAll(source: CloneSource): List<Any?> = runSuspending {
    val seen = mutableListOf<Any?>()
    source.collect(
        object : CloneSink {
            override suspend fun emit(value: Any?) {
                seen += value
            }
        },
    )
    seen
}

class CloneUser

fun stringType(): KType = kotlin.jvm.internal.Reflection
    .typeOf(String::class.java)

fun listOfUserType(): KType = typeOf<List<CloneUser>>()

fun nullableStringType(): KType = typeOf<String?>()

fun nullableListOfUserType(): KType = typeOf<List<CloneUser>?>()

/**
 * Drives a suspend lambda held as an `Any` by calling its erased `invoke(arguments..., Continuation)`, so the call
 * runs in code loaded by the same class loader as the lambda.
 */
fun driveSuspend(lambda: Any, vararg arguments: Any?): Any? = runSuspending {
    val invoke = lambda.javaClass.methods.first { method ->
        method.name == "invoke" && method.parameterCount == arguments.size + 1 &&
            method.parameterTypes.all { it == Any::class.java || it == Continuation::class.java }
    }
    suspendCoroutineUninterceptedOrReturn { continuation -> invoke.invoke(lambda, *arguments, continuation) }
}
