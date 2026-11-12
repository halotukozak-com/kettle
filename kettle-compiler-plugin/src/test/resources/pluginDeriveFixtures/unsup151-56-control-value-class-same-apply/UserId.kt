package kettle.sample

@JvmInline
value class UserId(val raw: String) {
    companion object {
        fun apply(raw: String): String = raw + "!"
    }
}
