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

class DataNode(name: String, val accepts: Boolean) : Node(name)

typealias Block<S> = suspend S.() -> Unit

suspend inline fun <S : Node> Node.addChild(state: S, init: Block<S>): S {
    add(state)
    state.init()
    return state
}

suspend inline fun <S : Node> Node.addInitial(state: S, init: Block<S>): S {
    try {
        addChild(state, init)
    } finally {
        initial = state
    }
    return state
}

suspend inline fun <reified D : Any> Node.dataNode(name: String, sample: Any?, init: Block<DataNode>): DataNode =
    addChild(DataNode(name, sample is D), init)

suspend inline fun <reified D : Any> Node.initialDataNode(name: String, sample: Any?, init: Block<DataNode>): DataNode =
    addInitial(DataNode(name, sample is D), init)

fun blockFor(kind: String): Block<DataNode> = {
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

fun describe(root: Node, node: DataNode?): String =
    "${node?.name}:${root.initial === node}:${root.children.size}:${root.children.firstOrNull()?.visits}:" +
        "${node?.accepts}"

fun stateOf(root: Node): String =
    "${root.initial?.name}:${root.children.size}:${root.children.firstOrNull()?.visits}"

fun <T> outcomeOf(block: suspend () -> T, render: (T) -> String, failure: (Throwable) -> String): String {
    val outcome = CompletableFuture<String>()
    block.startCoroutine(
        Continuation(EmptyCoroutineContext) { result ->
            outcome.complete(result.fold(render, failure))
        },
    )
    return outcome.get()
}

fun expectedData(kind: String): String {
    val root = Node("root")
    return outcomeOf({ root.dataNode<String>("a", "text", blockFor(kind)) }, { describe(root, it) }, { "ex:${it.javaClass.simpleName}:${stateOf(root)}" })
}

fun expectedInitial(kind: String): String {
    val root = Node("root")
    return outcomeOf({ root.initialDataNode<String>("b", 1, blockFor(kind)) }, { describe(root, it) }, { "ex:${it.javaClass.simpleName}:${stateOf(root)}" })
}
