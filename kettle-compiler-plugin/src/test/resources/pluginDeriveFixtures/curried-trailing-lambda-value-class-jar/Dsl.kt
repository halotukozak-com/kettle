package kettle.sample

@JvmInline
value class Id(val value: Int)

fun f(x: Id, d: Int = 10, block: (Int) -> Int): Id = Id(block(x.value) + d)
