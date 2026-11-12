package kettle.sample

class Host {
    class Mid(val m: Int) {
        inner class Leaf(val z: Int) {
            fun describe(): String = m.toString() + ":" + z
        }
    }
}
