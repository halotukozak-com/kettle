package kettle.monoalias

// Monomorphic actual-typealias fixture: the common fragment declares two expect classes, each actualised
// by the jvm fragment via a plain (non-generic) typealias.
expect class Clock {
    fun now(): Long
}

expect class Lock {
    fun lock()

    fun unlock()

    fun isLocked(): Boolean
}

fun stamp(c: Clock): String = "t=" + c.now()
