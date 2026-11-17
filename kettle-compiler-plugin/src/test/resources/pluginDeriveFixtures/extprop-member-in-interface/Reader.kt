package kettle.sample

interface Reader {
    val base: Int
    val Int.withBase: Int
        get() = this + base
}

class FixedReader(override val base: Int) : Reader
