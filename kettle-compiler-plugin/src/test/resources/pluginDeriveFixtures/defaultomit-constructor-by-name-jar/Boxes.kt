package kettle.sample

class Box(val first: Int = 1, val second: Int = 2, val label: String) {
    fun show(): String = "$first:$second:$label"
}

class Pair2 {
    val text: String

    constructor(left: Int = 1, right: Int = 2, tag: String) {
        text = "$left|$right|$tag"
    }
}
