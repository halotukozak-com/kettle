package kettle.nestedcomp

interface Outer {
    class In(val n: Int) {
        companion object {
            fun make(): In = In(8)
        }
    }
}
