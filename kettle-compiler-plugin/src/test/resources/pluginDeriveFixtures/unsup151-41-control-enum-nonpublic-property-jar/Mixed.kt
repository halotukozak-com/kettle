package kettle.sample

enum class Secret(private val hidden: Int, internal val inner: Int) {
    ONE(1, 2),
    TWO(4, 5);

    fun reveal(): Int = hidden + inner
}

enum class Plain { RED, GREEN }
