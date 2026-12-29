package kettle.sample

abstract class Box(val result: Result<Int>)

class Holder {
    fun member(): Result<Int> = Result.success(1)
}
