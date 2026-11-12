package spike

class Host(val id: Int) {
    inner data class Row(val v: Int, val w: String = "x")
    inner class Plain(val q: Int)
    inner class Mid {
        inner class Leaf(val z: Int)
    }
}

object Holder {
    val x = 1
}
interface Iface {
    val n: Int
}
