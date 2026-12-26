package kettle.sample

class Offset private constructor(val seconds: Int) {
    companion object {
        val ZERO: Offset = Offset(0)

        fun of(seconds: Int): Offset = Offset(seconds)
    }
}
