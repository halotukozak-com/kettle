package kettle.jvmstatic

object Registry {
    @JvmStatic val answer: Int = 42
    @JvmStatic val greeting: String get() = "hello"
    val plain: Int = 7
}

class Holder {
    companion object {
        @JvmStatic val shared: String = "companion"
    }
}
