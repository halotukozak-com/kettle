package kettle.nestedcomp

class Outer {
    @JvmInline
    value class In(val n: Int) {
        companion object {
            fun make(n: Int): In = In(n)

            const val C: Int = 3
        }
    }
}
