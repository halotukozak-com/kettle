package kettle.sample

interface Sized {
    val size: UInt
}

abstract class SizedBase {
    abstract val limit: UInt
    fun describe(): String = "$limit"
}

fun readSize(s: Sized): String = "${s.size + 1u}"
