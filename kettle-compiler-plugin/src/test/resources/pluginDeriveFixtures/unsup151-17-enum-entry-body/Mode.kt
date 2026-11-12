package kettle.sample

enum class Mode {
    A {
        override fun f(): Int = 1
    },
    B;

    open fun f(): Int = 0
}
