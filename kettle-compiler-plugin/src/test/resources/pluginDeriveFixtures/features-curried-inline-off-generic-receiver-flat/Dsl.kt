package kettle.sample

interface Tag {
    val label: String
}

class Div : Tag {
    override val label: String = "div"
}

class Span : Tag {
    override val label: String = "span"
}

class Consumer<R>(val result: R)

fun <T : Tag> T.wrap(classes: String, block: T.() -> Unit): String {
    block()
    return classes + ":" + label
}

fun <T : Tag> T.tagged(classes: String = "t", count: Int = 1, block: T.() -> Unit): String {
    block()
    return classes + count + ":" + label
}

fun <R, C : Consumer<R>> C.finish(classes: String, block: C.() -> Unit): R {
    block()
    return result
}

fun <A> A.echo(prefix: String, block: A.() -> Unit): String {
    block()
    return prefix + this
}
