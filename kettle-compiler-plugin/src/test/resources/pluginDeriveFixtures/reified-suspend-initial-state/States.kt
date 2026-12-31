package kettle.sample.states

import java.util.concurrent.CompletableFuture
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

open class Node(val name: String) {
    val children = mutableListOf<Node>()
    val visits = mutableListOf<String>()

    var initial: Node? = null

    fun <S : Node> add(child: S): S {
        children += child
        return child
    }
}

fun interface Extractor<D> {
    fun accepts(value: Any?): Boolean
}

class DataNode<D>(name: String, val extractor: Extractor<D>) : Node(name)

inline fun <reified D : Any> defaultExtractor(): Extractor<D> = object : Extractor<D> {
    override fun accepts(value: Any?): Boolean = value is D
}

typealias Block<S> = suspend S.() -> Unit

suspend inline fun <S : Node> Node.addChild(state: S, init: Block<S>): S {
    add(state)
    state.init()
    return state
}

suspend inline fun <S : Node> Node.addInitial(state: S, init: Block<S>): S {
    addChild(state, init)
    initial = state
    return state
}

suspend inline fun <reified D : Any> Node.dataNode(
    name: String = "data",
    extractor: Extractor<D> = defaultExtractor(),
    init: Block<DataNode<D>>,
): DataNode<D> = addChild(DataNode(name, extractor), init)

suspend inline fun <reified D : Any> Node.initialDataNode(
    name: String = "initial",
    extractor: Extractor<D> = defaultExtractor(),
    init: Block<DataNode<D>>,
): DataNode<D> = addInitial(DataNode(name, extractor), init)

fun blockFor(kind: String): Block<DataNode<String>> = {
    visits += kind
    when (kind) {
        "async" -> suspendCoroutine { continuation -> Thread { continuation.resume(Unit) }.start() }
        "throw" -> throw IllegalStateException("boom")
        "asyncThrow" ->
            suspendCoroutine { continuation ->
                Thread { continuation.resumeWithException(IllegalStateException("boom")) }.start()
            }
        else -> Unit
    }
}

fun describe(root: Node, node: DataNode<*>?): String =
    "${node?.name}:${root.initial === node}:${root.children.size}:${root.children.firstOrNull()?.visits}:" +
        "${node?.extractor?.accepts("text")}:${node?.extractor?.accepts(1)}"

fun <T> outcomeOf(block: suspend () -> T, render: (T) -> String): String {
    val outcome = CompletableFuture<String>()
    block.startCoroutine(
        Continuation(EmptyCoroutineContext) { result ->
            outcome.complete(result.fold(render, { "ex:${it.javaClass.simpleName}" }))
        },
    )
    return outcome.get()
}

fun expectedData(kind: String): String {
    val root = Node("root")
    return outcomeOf({ root.dataNode<String>("a", defaultExtractor<String>(), blockFor(kind)) }) { describe(root, it) }
}

fun expectedInitial(kind: String): String {
    val root = Node("root")
    return outcomeOf({ root.initialDataNode<String>("b", defaultExtractor<String>(), blockFor(kind)) }) { describe(root, it) }
}

fun expectedInitialOmitted(kind: String): String {
    val root = Node("root")
    return outcomeOf({ root.initialDataNode<String>(init = blockFor(kind)) }) { describe(root, it) }
}
