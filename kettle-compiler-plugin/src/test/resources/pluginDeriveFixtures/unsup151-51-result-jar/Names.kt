package kettle.sample

fun `try it`(r: Result<Int>): Result<Int> = Result.success(r.getOrThrow() + 1)

fun `make result`(a: Int): Result<Int> = Result.success(a)
