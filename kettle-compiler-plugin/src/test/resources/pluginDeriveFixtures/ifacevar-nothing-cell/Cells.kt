package kettle.sample

interface Cell<T> {
    var value: T
}

class NullCell : Cell<Nothing?> {
    override var value: Nothing? = null
}
