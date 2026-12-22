package kettle.nestedcomp

class Outer {
    class In(val n: Int) {
        companion object Factory {
            fun make(): In = In(9)
        }
    }
}
