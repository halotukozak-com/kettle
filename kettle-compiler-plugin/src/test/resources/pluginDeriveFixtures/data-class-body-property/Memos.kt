package kettle.sample

interface Slot<A> {
    var result: A?
}

data class Memo(val source: String) : Slot<String> {
    override var result: String? = null
    val label: String = "memo"
    var hits: Int = 0
}

data class Counter(var n: Int) {
    var total: Long = 0
}

sealed class Node {
    data class Leaf(val v: Int) : Node() {
        var seen: Int = 0
        val doubled: Int = v * 2
    }
}

interface Cache {
    interface Cell {
        var held: String?
    }
}

class StringCell : Cache.Cell {
    override var held: String? = null
}
