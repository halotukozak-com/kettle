package kettle.plugin.appliedparent

interface Box<T> {
    fun get(): T
}

class StringBox(private val s: String) : Box<String> {
    override fun get(): String = s
}
