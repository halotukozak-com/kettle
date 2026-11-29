package kettle.sample.boxes

class Box(@JvmField val item: Any?, @JvmField var count: Int)

inline fun <reified T> holds(box: Box): Boolean = box.item is T

inline fun <reified T> countIfHolds(box: Box): Int {
    if (box.item is T) box.count += 1
    return box.count
}

fun kotlinDirect(): String =
    listOf(
        holds<String>(Box("x", 0)),
        holds<Int>(Box("x", 0)),
        countIfHolds<String>(Box("x", 4)),
        countIfHolds<Int>(Box("x", 4)),
    ).joinToString(",")
