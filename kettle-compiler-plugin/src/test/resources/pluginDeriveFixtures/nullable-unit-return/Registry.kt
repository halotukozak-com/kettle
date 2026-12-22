package kettle.sample

class Registry(var open: Boolean) {
    val names = mutableListOf<String>()

    fun add(name: String): Unit? = if (open) {
        names.add(name)
        Unit
    } else {
        null
    }
}

fun Registry.register(name: String) = if (open) {
    names.add(name)
    Unit
} else {
    null
}
