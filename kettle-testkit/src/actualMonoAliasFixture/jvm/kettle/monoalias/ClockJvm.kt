package kettle.monoalias

import java.util.concurrent.locks.ReentrantLock

class FixedClock {
    fun now(): Long = 42L
}
actual typealias Clock = FixedClock
actual typealias Lock = ReentrantLock

fun newClock(): Clock = FixedClock()

fun newLock(): Lock = ReentrantLock()
