package kettle.nestedcomp

class Outer {
    class In(val n: Int) {
        companion object {
            fun make(n: Int): In = In(n)

            @JvmStatic
            fun fixed(): String = "s"

            const val C: Int = 3

            @JvmField
            val F: String = "f"
        }
    }
}
