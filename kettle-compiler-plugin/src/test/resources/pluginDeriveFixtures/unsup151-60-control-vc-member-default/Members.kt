package kettle.sample

@JvmInline
value class Distance(val metres: Int) {
    fun plain(a: Int, b: Int = 5): String = "$metres:$a:$b"
}
