package kettle.sample.receiver

class Tag(val label: String)
class Peeker { fun Result<Int>.peek(): String = "peek:" + getOrNull() }

fun ok(x: Int): Result<Int> = Result.success(x)
fun <A, B> Result<A>.flatMapR(transform: (A) -> Result<B>): Result<B> = fold({ transform(it) }, { Result.failure(it) })
fun Result<Int>.describe(): String = "seen:" + getOrNull()
fun ((Int) -> Int).asResult(seed: Int): Result<Int> = Result.success(this(seed))
context(tag: Tag) fun Result<Int>.tagged(): String = tag.label + ":" + getOrNull()
