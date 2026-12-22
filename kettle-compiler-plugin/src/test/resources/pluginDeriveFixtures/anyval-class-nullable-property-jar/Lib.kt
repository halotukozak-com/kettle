package kettle.anyvalnullable

@JvmInline
value class Meters(val value: Double)

class Holder(val om: Meters?)

class Plain(val n: Int)

fun makePlain(n: Int): Plain = Plain(n)
