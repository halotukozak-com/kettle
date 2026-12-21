package kettle.sample

abstract class CounterBase {
    abstract var m: Int
    fun bump(): Int {
        m += 1
        return m
    }
}
