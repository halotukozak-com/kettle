package kettle.sample

interface Cell<T> {
    var value: T
}

@JvmInline
value class Id(val raw: String)

class IdCell : Cell<Id> {
    override var value: Id = Id("a")
}

fun readCell(c: Cell<Id>): String = c.value.raw

fun writeCell(c: Cell<Id>, raw: String) {
    c.value = Id(raw)
}
