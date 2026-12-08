package kettle.companionconstructor

class Counter(val start: Int) {
    companion object {
        fun zero(): Counter = Counter(0)

        val label: String = "counter"
    }
}
