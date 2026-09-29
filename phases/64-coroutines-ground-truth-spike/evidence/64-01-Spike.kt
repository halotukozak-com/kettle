import kotlinx.coroutines.*

fun startLaunch(scope: CoroutineScope): Job {
    return scope.launch {
        delay(10)
    }
}

fun startAsync(scope: CoroutineScope): Deferred<Int> {
    return scope.async {
        delay(10)
        42
    }
}
