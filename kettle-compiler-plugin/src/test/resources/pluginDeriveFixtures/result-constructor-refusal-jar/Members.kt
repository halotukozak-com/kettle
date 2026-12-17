package kettle.sample

data class Box(val result: Result<Int>)

class Handler(result: Result<Int>?) {
    val empty: Boolean = result == null
}

class Holder {
    fun member(): Result<Int> = Result.success(1)
}
