package kettle.sample

class Breaker(val name: String) {
    sealed class Strategy {
        data class Count(val max: Int, val failures: Int = 0) : Strategy() {
            companion object {
                fun of(max: Int): Count = Count(max)
            }
        }

        data class Window(val millis: Long, val flags: List<Boolean>) : Strategy()
    }

    sealed class State {
        class Closed(val strategy: Strategy) : State()

        class Open(val since: Long, val reason: String) : State()

        class HalfOpen(val trials: Int) : State()
    }

    fun initial(): State = State.Closed(Strategy.Count.of(3))

    fun opened(): State = State.Open(42L, "boom")

    fun probing(): State = State.HalfOpen(2)

    fun counted(): Strategy = Strategy.Count.of(7)

    fun windowed(): Strategy = Strategy.Window(500L, listOf(true, false))
}
