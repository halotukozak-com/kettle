package kettle.sample

class Offset private constructor(val seconds: Int) {
    companion object {
        val ZERO: Offset = Offset(0)

        fun of(seconds: Int): Offset = Offset(seconds)
    }
}
fun Offset(hours: Int = 0, minutes: Int = 0): Offset = Offset.of(hours * 3600 + minutes * 60)
fun Offset(): Offset = Offset.ZERO
