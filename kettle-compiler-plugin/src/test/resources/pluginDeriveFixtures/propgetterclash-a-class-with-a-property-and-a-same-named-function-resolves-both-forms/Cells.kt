package kettle.sample

class Cell(private val seed: Int) {
    val value: Int get() = seed

    fun value(): Int = seed + 1
}
