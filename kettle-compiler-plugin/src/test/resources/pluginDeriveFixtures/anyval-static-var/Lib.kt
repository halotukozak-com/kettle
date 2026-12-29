package kettle.anyvalstaticvar

@JvmInline
value class Tag(val name: String)

@JvmInline
value class Slot(val index: Int)

var cursor: Tag = Tag("start")

object Registry {
    var main: Tag = Tag("object")
}

class Shelf {
    companion object {
        var last: Slot = Slot(9)
    }
}

fun viaKotlin(): String {
    cursor = Tag("kotlin")
    Registry.main = Tag("kotlin-object")
    Shelf.last = Slot(77)
    return listOf(cursor.name, Registry.main.name, Shelf.last.index).joinToString("/")
}
