package kettle.nestedself

class Outer {
    class In(val n: Int) {
        companion object {
            class Deep(val d: Int) {
                companion object {
                    fun mk(): Deep = Deep(5)
                }
            }
        }
    }
}
