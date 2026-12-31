package kettle.sample.resultparam

suspend inline fun <reified T : Any> unwrap(r: Result<Int>): String = T::class.java.simpleName + ":" + r.getOrThrow()
fun five(): Result<Int> = Result.success(5)
