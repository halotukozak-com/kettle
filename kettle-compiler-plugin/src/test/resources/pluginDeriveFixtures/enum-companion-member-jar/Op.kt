package kettle.sample

enum class Op(val sym: String) {
    PLUS("+"),
    MINUS("-");

    companion object {
        fun parse(s: String): Op = entries.first { it.sym == s }
    }
}
