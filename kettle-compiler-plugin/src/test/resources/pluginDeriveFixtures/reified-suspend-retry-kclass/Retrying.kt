package kettle.sample.retrying

import kotlin.reflect.KClass

class Policy(val retries: Int)

class Attempts {
    var count: Int = 0
}

suspend fun <E : Throwable> Policy.retry(
    errorType: KClass<E>,
    attempts: Attempts,
    failures: Int,
    error: Throwable,
    label: String,
): String {
    var left = retries
    while (true) {
        try {
            attempts.count++
            if (attempts.count <= failures) throw error
            return label + "#" + attempts.count
        } catch (e: Throwable) {
            if (!errorType.isInstance(e) || left == 0) throw e
            left--
        }
    }
}

suspend inline fun <reified E : Throwable> Policy.retry(
    attempts: Attempts,
    failures: Int,
    error: Throwable,
    label: String,
): String = retry(E::class, attempts, failures, error, label)
