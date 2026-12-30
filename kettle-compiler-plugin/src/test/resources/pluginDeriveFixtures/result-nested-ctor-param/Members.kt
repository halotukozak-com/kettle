package kettle.sample

class Outer {
    class Nested(val result: Result<Int>)
}

fun kotlinNested(): Outer.Nested = Outer.Nested(Result.success(4))
