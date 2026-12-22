package kettle.sample

@JvmInline value class Meters(val value: Double)

class Plain(val n: Int)

class Lazy {
    val lm: Meters by lazy { Meters(4.0) }
}
