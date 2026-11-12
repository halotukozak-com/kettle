package kettle.sample

class Table {
    operator fun get(i: Int): String = "g" + i
    operator fun invoke(i: Int): String = "i" + i
}
