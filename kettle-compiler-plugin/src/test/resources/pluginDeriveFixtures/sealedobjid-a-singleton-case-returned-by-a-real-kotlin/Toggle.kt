package kettle.sample

sealed class Toggle
object Off : Toggle()
data class On(val level: Int) : Toggle()

fun makeOff(): Toggle = Off
