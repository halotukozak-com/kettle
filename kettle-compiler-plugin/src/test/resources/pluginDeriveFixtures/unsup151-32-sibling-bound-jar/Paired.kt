package kettle.sample

class Paired<A, B : Comparable<A>>(val first: A, val second: B) {
    fun cmp(): Int = second.compareTo(first)
}
