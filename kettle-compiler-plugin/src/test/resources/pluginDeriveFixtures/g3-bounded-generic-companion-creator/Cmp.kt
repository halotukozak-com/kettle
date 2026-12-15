package kettle.sample

class Cmp<T : Comparable<T>>(val v: T) {
    companion object {
        fun <T : Comparable<T>> of(v: T, extra: Int = 0): Cmp<T> = Cmp(v)
    }
}
