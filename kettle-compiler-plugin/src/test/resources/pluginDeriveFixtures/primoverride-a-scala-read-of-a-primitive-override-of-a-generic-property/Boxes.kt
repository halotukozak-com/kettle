package kettle.sample

interface Box<T> {
    val v: T
}

interface Cell<T> {
    val value: T
}

class IntBoxImpl : Box<Int> {
    override val v: Int = 9
}

class IntCellImpl : Cell<Int> {
    override val value: Int = 4
}
