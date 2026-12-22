package kettle.anyvalprops

@JvmInline
value class Meters(val value: Double)

class Box(val m: Meters) {
    var mutM: Meters = m
    val plainCount: Int = 7
}

data class Pointy(val m: Meters)

enum class Lane(val w: Meters) {
    NARROW(Meters(2.0)),
    WIDE(Meters(4.5)),
}

fun makeBox(v: Double): Box = Box(Meters(v))

fun makePointy(v: Double): Pointy = Pointy(Meters(v))
