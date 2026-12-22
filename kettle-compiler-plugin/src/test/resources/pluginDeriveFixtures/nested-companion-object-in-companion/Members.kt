package kettle.nestedcomp

class Outer {
    class In(val n: Int) {
        companion object {
            object Reg {
                val x: Int = 4

                fun twice(): Int = x * 2
            }
        }
    }
}
