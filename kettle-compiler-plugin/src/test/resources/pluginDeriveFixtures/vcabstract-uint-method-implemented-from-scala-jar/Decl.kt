package kettle.sample

interface Scaler {
    fun scale(x: UInt): UInt
}

abstract class ScalerBase {
    abstract fun twice(x: UInt): UInt
}

fun callScaler(s: Scaler, v: UInt): UInt = s.scale(v)

fun callTwice(s: ScalerBase, v: UInt): UInt = s.twice(v)

fun kotlinScaler(): Scaler = object : Scaler {
    override fun scale(x: UInt): UInt = x * 3u
}

fun plusTen(x: UInt): UInt = x + 10u
