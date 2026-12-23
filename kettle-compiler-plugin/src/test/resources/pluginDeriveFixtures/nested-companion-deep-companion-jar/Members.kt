package kettle.nestedcomp

class Outer {
    class In(val n: Int) {
        companion object {
            class Deep(val d: Int) {
                companion object {
                    fun mk(): Int = 5

                    const val K: Int = 9
                }
            }
        }
    }
}
