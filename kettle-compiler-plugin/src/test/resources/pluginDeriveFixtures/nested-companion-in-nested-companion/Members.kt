package kettle.nestedcomp

class Outer {
    class In(val n: Int) {
        companion object {
            fun make(n: Int): In = In(n)

            class Deep(val d: Int) {
                fun twice(): Int = d * 2
            }
        }
    }
}
