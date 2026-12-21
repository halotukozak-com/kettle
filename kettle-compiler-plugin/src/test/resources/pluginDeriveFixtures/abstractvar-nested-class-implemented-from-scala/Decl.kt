package kettle.sample

object Holder {
    abstract class CounterBase {
        abstract var n: Int
        fun bump(): Int {
            n += 1
            return n
        }
    }

    interface Counter {
        var m: Int
    }

    class KotlinCounter : CounterBase() {
        override var n: Int = 100
    }

    fun bumpCounter(counter: Counter): Int {
        counter.m += 1
        return counter.m
    }
}
