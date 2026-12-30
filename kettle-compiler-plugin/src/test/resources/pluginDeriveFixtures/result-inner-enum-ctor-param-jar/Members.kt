package kettle.sample

class Outer {
    inner class Inner(val n: Int, val result: Result<Int>)

    fun makeInner(): Inner = Inner(7, Result.success(8))
}

enum class Mode(val result: Result<Int>) {
    A(Result.success(1)),
    B(Result.failure(IllegalStateException("b"))),
}
