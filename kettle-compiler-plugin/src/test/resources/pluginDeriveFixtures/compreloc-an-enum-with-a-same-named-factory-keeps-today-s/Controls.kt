package kettle.sample

enum class Mode { A, B }
fun Mode(i: Int): Mode = Mode.entries[i]

class Plain(val n: Int)
fun Plain(s: String): Plain = Plain(s.length)
