package kettle.companionmembers

class Config {
    companion object {
        @JvmField
        var level: Int = 1

        @JvmField
        val fixed: String = "f"
    }
}

object Calc {
    operator fun plus(other: Int): Int = other + 1

    @JvmOverloads
    operator fun invoke(a: Int, b: Int = 10): Int = a + b
}
