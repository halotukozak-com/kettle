package kettle.nestedcomp

class Outer {
    class Mid {
        class In(val n: Int) {
            companion object {
                fun make(): In = In(12)
            }
        }
    }
}
