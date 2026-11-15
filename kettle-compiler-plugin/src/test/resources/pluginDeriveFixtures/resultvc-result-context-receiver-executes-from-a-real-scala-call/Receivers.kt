package kettle.sample.ctxreceiver

class Tag(val label: String)

fun ok(x: Int): Result<Int> = Result.success(x)
context(tag: Tag) fun Result<Int>.tagged(): String = tag.label + ":" + getOrNull()
