package kettle.sample

fun twice(): (Int) -> Int = { it * 2 }

val handler: (Int) -> Int = { it + 100 }

fun adder(k: Int): (Int) -> Int = { it + k }

fun combine(): (Int, Int) -> Int = { a, b -> a * b }
