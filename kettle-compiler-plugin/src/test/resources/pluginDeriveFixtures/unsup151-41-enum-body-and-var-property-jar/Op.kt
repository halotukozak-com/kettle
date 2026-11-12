package kettle.sample

enum class Op(val weight: Int, var tag: String) {
    PLUS(2, "p") {
        override fun apply(x: Int): Int = x + weight
    },
    TIMES(3, "t") {
        override fun apply(x: Int): Int = x * weight
    };

    val doubled: Int get() = weight * 2

    abstract fun apply(x: Int): Int
}
