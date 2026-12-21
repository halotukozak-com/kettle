package kettle.sample

interface Cell<T> {
    var value: T
}

class IntCell : Cell<Int> {
    override var value: Int = 1
}
