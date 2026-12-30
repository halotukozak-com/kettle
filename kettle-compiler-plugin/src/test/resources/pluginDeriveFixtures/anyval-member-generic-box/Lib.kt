package kettle.anyvalbox

@JvmInline
value class Box<T>(val item: T)

@JvmInline
value class Meters(val v: Double) {
    fun wrap(label: String): Box<String> = Box(label + v)

    fun unwrap(box: Box<String>): String = box.item + v

    fun twice(box: Box<String>): Box<String> = Box(box.item + box.item)

    val boxed: Box<String> get() = Box("p" + v)
}
