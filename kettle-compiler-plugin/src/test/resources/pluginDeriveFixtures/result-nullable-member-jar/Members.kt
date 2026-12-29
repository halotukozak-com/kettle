package kettle.sample

class Handler(val result: Result<Int>?) {
    val empty: Boolean = result == null
}

class Quiet(result: Result<Int>?) {
    val empty: Boolean = result == null
}

abstract class Slot {
    abstract val pending: Result<Int>?

    fun describe(): String = pending.toString()
}

class KotlinSlot(private val value: Result<Int>?) : Slot() {
    override val pending: Result<Int>? get() = value
}

fun kotlinSlot(ready: Boolean): Slot = KotlinSlot(if (ready) Result.success(4) else null)
