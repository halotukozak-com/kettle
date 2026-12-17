package kettle.sample

interface Source {
    fun pending(): Result<Int>?

    suspend fun fetch(): Result<Int> = Result.success(1)
}

fun sanity(n: Int): Int = n + 1
