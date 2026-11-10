package kettle.sample

enum class State {
    WAITING { override fun signal(): State = TALKING },
    TALKING { override fun signal(): State = WAITING };
    abstract fun signal(): State
}
