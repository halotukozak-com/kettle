package kettle.sample

interface Repo {
    var cursor: Int
}

interface Cell<T> {
    var value: T
}

class Backing : Repo {
    override var cursor: Int = 0
}

class StringCell : Cell<String> {
    override var value: String = ""
}
