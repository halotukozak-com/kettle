package kettle.sample

class Host(val label: String) {
    inner class Mid(val m: Int) {
        inner class Leaf(val z: Int) {
            fun describe(): String = label + ":" + m + ":" + z
        }
    }
}
