package kettle.sample

fun failing(): Result<Int> = runCatching { error("top-level boom") }

fun succeeding(): Result<Int> = runCatching { 7 }

fun failedWith(message: String): Result<String> = Result.failure(IllegalArgumentException(message))

fun describe(result: Result<Int>): String = result.fold({ "ok $it" }, { "failed ${it.message}" })

class Service(private val base: Int) {
    fun load(fail: Boolean): Result<Int> = runCatching { if (fail) error("member boom") else base }

    fun consume(result: Result<Int>): String = result.exceptionOrNull()?.message ?: "value ${result.getOrThrow() + base}"
}
