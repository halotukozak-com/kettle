package kettle.sample

interface Cell<T> {
    var value: T
}

class StringCell : Cell<String> {
    override var value: String = "a"
}
