package kettle.const4

annotation class Cap(val limit: Int, val label: String)

object Consts {
    const val BYTE: Byte = 7
    const val SHORT: Short = 300
    const val INT = 42
    const val LONG = 9_000_000_000L
    const val FLOAT = 1.5f
    const val DOUBLE = 2.25
    const val BOOL = true
    const val CHAR = 'k'
    const val TEXT = "kettle"
}

@Cap(Consts.INT, Consts.TEXT)
class Annotated {
    fun limit(): Int = Consts.INT
}
