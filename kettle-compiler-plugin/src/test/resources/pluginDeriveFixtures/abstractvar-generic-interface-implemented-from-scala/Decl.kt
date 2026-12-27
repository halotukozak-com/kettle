package kettle.sample

interface Cell<T> {
    var value: T
}

open class KotlinCell<T>(initial: T) : Cell<T> {
    override var value: T = initial
}

abstract class AbstractCell<T> {
    abstract var value: T
}

@JvmInline
value class Id(val raw: Int)

fun <T> swap(cell: Cell<T>, next: T): T {
    val previous = cell.value
    cell.value = next
    return previous
}

fun <T> swapAbstract(cell: AbstractCell<T>, next: T): T {
    val previous = cell.value
    cell.value = next
    return previous
}
