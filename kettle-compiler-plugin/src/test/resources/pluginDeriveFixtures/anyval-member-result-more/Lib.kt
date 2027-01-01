package kettle.anyvalresultmore

import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@JvmInline
value class Meters(val v: Double) {
    fun maybe(r: Result<Int>?): Int = r?.getOrDefault(-1) ?: v.toInt()

    fun maybeReturn(present: Boolean): Result<Int>? = if (present) Result.success(v.toInt()) else null

    val outcome: Result<Int> get() = Result.success(v.toInt())

    val outcomeOrNull: Result<Int>? get() = Result.success(v.toInt() + 1)

    var stored: Result<Int>
        get() = Result.success(v.toInt() + 2)
        set(value) {
            lastStored = value.getOrDefault(-1)
        }

    var storedOrNull: Result<Int>?
        get() = null
        set(value) {
            lastStored = value?.getOrDefault(-1) ?: -2
        }

    suspend fun load(): Result<Int> = Result.success(v.toInt() + 3)

    suspend fun loadLater(): Result<Int> = suspendCoroutine { cont ->
        Thread { cont.resume(Result.success(v.toInt() + 4)) }.start()
    }

    suspend fun loadFailed(): Result<Int> = Result.failure(IllegalStateException("boom"))

    suspend fun loadOrNull(present: Boolean): Result<Int>? = if (present) Result.success(v.toInt()) else null

    suspend fun take(r: Result<Int>): Int = r.getOrDefault(-1) + v.toInt()
}

var lastStored: Int = 0
