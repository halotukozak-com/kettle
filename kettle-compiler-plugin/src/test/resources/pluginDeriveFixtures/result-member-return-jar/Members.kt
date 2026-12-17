package kettle.sample

class Holder(private val value: Int) {
    fun member(): Result<Int> = Result.success(value)
    fun plus(extra: Int): Result<Int> = Result.success(value + extra)
    fun take(other: Result<Int>): Int = value + other.getOrThrow()
    fun both(other: Result<Int>): Result<Int> = other.map { it + value }
    fun defaulted(extra: Int = 10): Result<Int> = Result.success(value + extra)
    fun failed(): Result<Int> = Result.failure(IllegalStateException("boom"))
    fun maybe(present: Boolean): Result<Int>? = if (present) Result.success(value) else null
    val property: Result<Int> get() = Result.success(value + 1)
    val stored: Result<Int> = Result.success(value + 2)
    var variable: Result<Int> = Result.success(0)
}

open class Base {
    open fun open(): Result<Int> = Result.success(1)
    fun viaKotlin(): String = open().toString()
}

interface Source {
    fun next(): Result<Int>
    val last: Result<Int>
    fun fallback(): Result<Int> = Result.success(-1)
}

private class FixedSource : Source {
    override fun next(): Result<Int> = Result.success(5)
    override val last: Result<Int> get() = Result.success(6)
}

fun fixedSource(): Source = FixedSource()

fun drain(source: Source): String = "${source.next()},${source.last},${source.fallback()}"

object Registry {
    suspend fun load(): Result<Int> = Result.success(10)

    fun lookup(): Result<Int> = Result.success(7)

    @JvmStatic
    fun shared(): Result<Int> = Result.success(8)
}

class Wrapper<T>(private val value: T) {
    fun wrapped(): Result<T> = Result.success(value)

    companion object {
        fun answer(): Result<Int> = Result.success(42)
    }
}

enum class Level {
    LOW;

    fun rank(): Result<Int> = Result.success(ordinal)
}

class Later {
    suspend fun fetch(): Result<Int> = Result.success(9)
    suspend fun fail(): Result<Int> = Result.failure(IllegalStateException("late"))
}

open class Parent {
    open fun value(): Result<Int> = Result.success(1)
}

class Child : Parent() {
    override fun value(): Result<Int> = Result.success(2)
}

class Ops(private val base: Int) {
    fun sum(vararg xs: Int): Result<Int> = Result.success(base + xs.sum())
    fun String.sized(): Result<Int> = Result.success(length)
    operator fun get(i: Int): Result<Int> = Result.success(base + i)
}

interface Producer<T> {
    fun produce(): T
}

class ResultProducer : Producer<Result<Int>> {
    override fun produce(): Result<Int> = Result.success(3)
}
