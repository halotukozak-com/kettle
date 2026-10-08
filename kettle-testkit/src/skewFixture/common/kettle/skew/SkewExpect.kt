package kettle.skew

/** The common (KMP) half of an expect/actual pair: a class with state plus a platform-tag function. */
expect class Tally(start: Int) {
    fun next(): Int
}

expect fun platformTag(): String
