package kettle.sample

object Holder {
    enum class Kind(val tag: String, val weight: Int) {
        A("a", 1),
        B("b", 2),
    }
}
