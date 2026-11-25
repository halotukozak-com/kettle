package kettle.sample

class Pipeline(val name: String) {
    sealed class Step {
        abstract val label: String
    }

    object Start : Step() {
        override val label: String = "start"
    }

    class Run(val times: Int, val note: String) : Step() {
        override val label: String get() = "run" + times
    }

    class Stop(val code: Long, val clean: Boolean) : Step() {
        override val label: String get() = "stop" + code
    }

    fun first(): Step = Start

    fun running(): Step = Run(3, "fast")

    fun stopped(): Step = Stop(9L, true)
}
