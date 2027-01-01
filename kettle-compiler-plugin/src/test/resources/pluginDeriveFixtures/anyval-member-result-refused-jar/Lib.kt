package kettle.anyvalresultrefused

@JvmInline
value class Meters(val v: Double) {
    fun maybe(r: Result<Int>?): Int = r?.getOrDefault(-1) ?: v.toInt()

    suspend fun load(): Result<Int> = Result.success(v.toInt())

    val outcome: Result<Int> get() = Result.success(v.toInt())
}
