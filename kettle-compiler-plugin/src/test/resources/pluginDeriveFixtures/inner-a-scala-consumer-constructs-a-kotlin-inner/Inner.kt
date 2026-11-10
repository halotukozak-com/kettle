package kettle.sample

class Outer(val label: String) {
    inner class Inner(val n: Int) {
        fun describe(): String = label + ":" + n
    }
}

class Sibling(val tag: String) {
    fun read(): String = "sibling:" + tag
}
