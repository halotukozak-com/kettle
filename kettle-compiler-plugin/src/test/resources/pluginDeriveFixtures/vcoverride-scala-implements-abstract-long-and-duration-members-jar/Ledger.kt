package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@JvmInline
value class Cents(val v: Long)

interface Ledger {
    fun charge(c: Cents): Cents

    fun onTimeout(timeMillis: Long): String

    fun onTimeout(timeout: Duration): String
}

abstract class Scheduler {
    abstract fun pause(d: Duration): Duration

    abstract fun bill(c: Cents, times: Int): Cents
}

fun kotlinLedger(): Ledger = object : Ledger {
    override fun charge(c: Cents): Cents = Cents(c.v + 1)

    override fun onTimeout(timeMillis: Long): String = "kl" + timeMillis

    override fun onTimeout(timeout: Duration): String = "kd" + timeout
}

fun kotlinScheduler(): Scheduler = object : Scheduler() {
    override fun pause(d: Duration): Duration = d + 1.seconds

    override fun bill(c: Cents, times: Int): Cents = Cents(c.v * times)
}

fun driveLedger(l: Ledger): String =
    listOf(l.charge(Cents(10L)).v, l.onTimeout(5L), l.onTimeout(2.seconds)).joinToString(",")

fun driveScheduler(s: Scheduler): String = listOf(s.pause(3.seconds), s.bill(Cents(7L), 3).v).joinToString(",")

fun seconds(n: Int): Duration = n.seconds
