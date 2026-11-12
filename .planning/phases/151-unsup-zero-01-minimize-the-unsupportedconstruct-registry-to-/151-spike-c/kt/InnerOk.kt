package spike

class Host(val id: Int) {
    inner class Plain(val q: Int)
    inner class Mid {
        inner class Leaf(val z: Int) { fun get() = z + id }
    }
}
