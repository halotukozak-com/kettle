package kettle.sample

object Registry {
    class Entry(val id: Int)

    fun size(): Int = 1
}

fun isRegistry(a: Any): String = (a === Registry).toString()

fun registrySize(r: Registry): Int = r.size()
