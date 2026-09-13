package kettle.companion

class Envelope(val label: String, val size: Int) {
    companion object {
        @JvmName("create")
        operator fun invoke(label: String, size: Int): Envelope = Envelope(label, size)

        fun plainFactory(label: String): Envelope = Envelope(label, 0)
    }
}
