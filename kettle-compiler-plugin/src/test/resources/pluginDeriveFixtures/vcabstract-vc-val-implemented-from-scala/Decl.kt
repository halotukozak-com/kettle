package kettle.sample

@JvmInline
value class Meters(val raw: Int)

interface Tall {
    val height: Meters
}

abstract class TallBase {
    abstract val reach: Meters
    fun describe(): String = "${reach.raw}"
}

fun readHeight(t: Tall): String = "${t.height.raw + 1}"
