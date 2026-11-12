package kettle.sample

@JvmInline
value class UserId(val raw: String) {
    companion object {
        fun apply(n: Int): String = "u$n"
    }
}
