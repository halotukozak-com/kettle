package kettle.sample

class Guard(val limit: Int) {
    fun within(n: Int): Boolean = n <= limit
}
