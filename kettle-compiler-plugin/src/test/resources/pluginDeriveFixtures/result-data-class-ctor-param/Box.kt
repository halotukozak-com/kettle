package kettle.sample

data class Box(val result: Result<Int>)

fun kotlinBox(): Box = Box(Result.success(9))

fun describe(box: Box): String = box.result.getOrNull().toString()
