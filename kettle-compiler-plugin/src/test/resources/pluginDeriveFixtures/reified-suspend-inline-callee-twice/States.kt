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

@Volatile
private var recording: Continuation<Unit>? = null

suspend fun record(node: Node) {
    node.visits += "recorded"
    if (node.name == "b") suspendCoroutine { continuation -> recording = continuation }
}

fun releaseRecord() {
    recording?.let {
        recording = null
        it.resume(Unit)
    }
}

suspend inline fun <S : Node> Node.addInitial(state: S, init: Block<S>): S {
    record(state)
    addChild(state, init)
    initial = state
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

fun <T> outcomeOf(block: suspend () -> T, render: (T) -> String): String {
    val outcome = startOutcome(block, render)
    releaseRecord()
    return outcome.get()
}

private fun <T> startOutcome(block: suspend () -> T, render: (T) -> String): CompletableFuture<String> {
    val outcome = CompletableFuture<String>()
    block.startCoroutine(
        Continuation(EmptyCoroutineContext) { result ->
            outcome.complete(result.fold(render, { "ex:${it.javaClass.simpleName}" }))
        },
    )
    return outcome
}

fun expectedData(kind: String): String {
    val root = Node("root")
    return outcomeOf({ root.dataNode<String>("a", "text", blockFor(kind)) }) { describe(root, it) }
}

fun expectedInitial(kind: String, name: String): String {
    val root = Node("root")
    return outcomeOf({ root.initialDataNode<String>(name, 1, blockFor(kind)) }) { describe(root, it) }
}
