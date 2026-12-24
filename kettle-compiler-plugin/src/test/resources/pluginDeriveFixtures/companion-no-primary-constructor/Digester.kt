package kettle.sample

class Digester : Appendable {
    private val text: String

    internal constructor(seed: String) {
        text = seed
    }

    internal constructor(seed: String, suffix: String) {
        text = seed + suffix
    }

    override fun append(csq: CharSequence?): Appendable = this

    override fun append(csq: CharSequence?, start: Int, end: Int): Appendable = this

    override fun append(c: Char): Appendable = this

    fun value(): String = text

    companion object {
        fun plain(seed: String): Digester = Digester(seed)

        fun suffixed(seed: String): Digester = Digester(seed, "!")
    }
}
