package kettle.sample

interface Cell<T> {
    var value: T
}

@JvmInline
value class Id(val raw: String)

class IdCell : Cell<Id> {
    override var value: Id = Id("a")
}
