package kettle.nestedcomp

class Outer {
    data class In(val n: Int) {
        companion object {
            fun make(n: Int): In = In(n)

            @JvmStatic
            fun fixed(): String = "s"

            const val C: Int = 3
        }
    }
}
