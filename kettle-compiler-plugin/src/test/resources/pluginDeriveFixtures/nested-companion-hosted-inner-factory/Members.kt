package kettle.hostedinner

class Widget {
    companion object {
        class Row(val d: Int) {
            class Inner(val n: Int)
        }

        fun make(): Row.Inner = Row.Inner(5)
    }
}
