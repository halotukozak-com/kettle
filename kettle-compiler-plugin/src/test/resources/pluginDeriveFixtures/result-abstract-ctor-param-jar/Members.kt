package kettle.sample

abstract class Base(val result: Result<Int>) {
    abstract val label: String
}

class Derived(result: Result<Int>) : Base(result) {
    override val label: String = "derived"
}

sealed class Shape(val result: Result<Int>)

class Circle(result: Result<Int>) : Shape(result)

fun kotlinShape(): Shape = Circle(Result.success(7))

fun describe(shape: Shape): String = shape.result.getOrNull().toString()
