package kettle.skew

/** The JVM half of the expect/actual pair: only the PRIMARY constructor is ever observable in TASTY. */
actual class Tally actual constructor(start: Int) {
    private var n: Int = start

    actual fun next(): Int {
        n += 1
        return n
    }
}

actual fun platformTag(): String = "jvm"
