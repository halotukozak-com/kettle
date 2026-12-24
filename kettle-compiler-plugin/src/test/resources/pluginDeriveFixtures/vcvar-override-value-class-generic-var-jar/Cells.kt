package kettle.sample

interface Cell<T> {
    var value: T
}

@JvmInline
value class Id(val raw: Int)

class IdCell : Cell<Id> {
    override var value: Id = Id(1)
}

fun readCell(c: Cell<Id>): Int = c.value.raw

fun writeCell(c: Cell<Id>, raw: Int) {
    c.value = Id(raw)
}
