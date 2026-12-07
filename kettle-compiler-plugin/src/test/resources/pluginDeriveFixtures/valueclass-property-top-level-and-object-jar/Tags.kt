package kettle.sample

@JvmInline
value class Tag(val name: String)

@JvmInline
value class Slot(val index: Int)

val current: Tag = Tag("top")

val first: Slot = Slot(1)

var cursor: Tag = Tag("start")

object Registry {
    val main: Tag = Tag("object")
}

class Shelf {
    companion object {
        val last: Slot = Slot(9)
    }
}
