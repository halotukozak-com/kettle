package kettle.sample

class Widget {
    companion object {
        class Row(val n: Int) {
            fun twice(): Int = n * 2
        }
    }
}
