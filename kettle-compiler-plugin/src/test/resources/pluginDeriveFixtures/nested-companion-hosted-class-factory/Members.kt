package kettle.hostedclass

class Widget {
    companion object {
        class Row(val d: Int)

        fun make(): Row = Row(5)
    }
}
