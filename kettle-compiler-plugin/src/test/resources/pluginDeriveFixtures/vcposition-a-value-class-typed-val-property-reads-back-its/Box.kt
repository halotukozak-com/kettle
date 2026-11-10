package kettle.sample

@JvmInline value class Meters(val value: Double)

class Box(val m: Meters) {
    var mutM: Meters = m
    val plainCount: Int = 7
}

data class Pointy(val m: Meters)

fun makeBox(v: Double): Box = Box(Meters(v))
fun makePointy(v: Double): Pointy = Pointy(Meters(v))
