package kettle.sample

@JvmInline
value class Meters(val value: Double)

interface HasM {
    val m: Meters
}

class ImplM(override val m: Meters) : HasM

fun makeImpl(v: Double): HasM = ImplM(Meters(v))
