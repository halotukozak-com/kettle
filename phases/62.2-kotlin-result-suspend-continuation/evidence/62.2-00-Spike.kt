import kotlin.coroutines.suspendCoroutine

class BoomException(msg: String) : RuntimeException(msg)

// Forces a REAL suspend-then-resume: schedules the resume on a background thread after a real delay,
// guaranteeing the caller sees COROUTINE_SUSPENDED and the eventual resumeWith happens asynchronously.
suspend fun realSuspend() {
    suspendCoroutine<Unit> { cont ->
        Thread {
            Thread.sleep(50)
            cont.resumeWith(Result.success(Unit))
        }.start()
    }
}

suspend fun plainOk(x: Int): Int {
    realSuspend()
    return x + 1
}

suspend fun plainCrash(x: Int): Int {
    realSuspend()
    throw BoomException("plain crash")
}

suspend fun resultOk(x: Int): Result<Int> {
    realSuspend()
    return Result.success(x + 1)
}

suspend fun resultFail(x: Int): Result<Int> {
    realSuspend()
    return Result.failure(BoomException("result failure, not a crash"))
}

suspend fun resultCrash(x: Int): Result<Int> {
    realSuspend()
    throw BoomException("genuine crash underneath a Result-returning fn")
}

// No suspension point at all -- exercises the SYNCHRONOUS (did-not-suspend) fast path only.
suspend fun resultOkSync(x: Int): Result<Int> = Result.success(x + 1)
suspend fun resultFailSync(x: Int): Result<Int> = Result.failure(BoomException("sync failure, not a crash"))
suspend fun resultCrashSync(x: Int): Result<Int> {
    throw BoomException("sync genuine crash")
}

// Ordinary (non-suspend) function returning Result<T> directly -- tests the plain value-class-return ABI.
fun ordinaryResultOk(x: Int): Result<Int> = Result.success(x + 1)
fun ordinaryResultFail(x: Int): Result<Int> = Result.failure(BoomException("ordinary failure"))

// Ordinary function taking Result<T> as a parameter -- tests the plain value-class-parameter ABI.
fun ordinaryResultParam(r: Result<Int>): Boolean = r.isSuccess

// Result<T> at a GENERIC position (list element) -- tests whether kotlinc boxes it automatically here,
// unlike the direct-position case above.
fun listOfResults(x: Int): List<Result<Int>> = listOf(Result.success(x), Result.failure(BoomException("g")))

// Result<T> at a nullable direct position.
fun nullableResult(fail: Boolean): Result<Int>? = if (fail) null else Result.success(1)
