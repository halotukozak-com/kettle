package kettle.sample

fun Result<Int>.plain(add: Int = 100): Int = getOrElse { -1 } + add

@JvmName("describedAs")
inline fun <reified T : Throwable> Result<*>.failureAs(block: (T) -> Unit = {}): String {
    val failure = exceptionOrNull() as T
    block(failure)
    return "${T::class.simpleName}:${failure.message}"
}

fun ok(n: Int): Result<Int> = Result.success(n)

fun failed(message: String): Result<Int> = Result.failure(IllegalStateException(message))

fun combined(first: Result<Int>, add: Int = 10): Int = first.getOrElse { -1 } + add

fun Result<Int>.again(times: Int = 2): Result<Int> = map { it * times }
