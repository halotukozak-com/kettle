package kettle.sample

interface Producer<T> {
    fun produce(): T
}

class FailingProducer : Producer<Result<Int>> {
    override fun produce(): Result<Int> = Result.failure(IllegalStateException("generic boom"))
}

fun failures(): List<Result<Int>> = listOf(Result.failure(IllegalStateException("listed")), Result.success(1))

fun supplier(): () -> Result<Int> = { Result.failure(IllegalStateException("lambda")) }

fun pair(): Pair<Result<Int>, Int> = Result.failure<Int>(IllegalStateException("paired")) to 1

class Holder<T>(val value: T)

fun holder(): Holder<Result<Int>> = Holder(Result.failure(IllegalStateException("held")))

fun handle(block: (Result<Int>) -> String): String = block(Result.failure(IllegalStateException("handled")))

fun recovered(): Int = failing().recover { -1 }.getOrThrow()

fun failing(): Result<Int> = Result.failure(IllegalStateException("x"))

inline fun <T> attempt(block: () -> T): Result<T> = runCatching(block)

fun Result<Int>.describe(): String = exceptionOrNull()?.message ?: "ok $this"

fun nested(): Result<Result<Int>> = Result.success(Result.failure(IllegalStateException("inner")))

fun mapped(): Result<String> = failing().map { it.toString() }

fun folded(): String = failing().fold({ "s" }, { "f:${it.message}" })

fun onFail(): String { var seen = ""; failing().onFailure { seen = it.message ?: "" }; return seen }
