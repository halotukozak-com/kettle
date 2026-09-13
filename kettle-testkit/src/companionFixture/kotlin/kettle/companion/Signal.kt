package kettle.companion

class Signal(val code: Int) {
    companion object {
        @JvmField
        val READY: Signal = Signal(1)

        @JvmField
        val DONE: Signal = Signal(2)

        val PLAIN: Signal = Signal(3)
    }
}
