package kettle.sample

class BoomException(message: String) : RuntimeException(message)

fun ordinaryResultOk(x: Int): Result<Int> = Result.success(x + 1)
fun ordinaryResultFail(x: Int): Result<Int> = Result.failure(BoomException("ordinary failure"))
fun ordinaryResultParam(r: Result<Int>): Boolean = r.isSuccess
