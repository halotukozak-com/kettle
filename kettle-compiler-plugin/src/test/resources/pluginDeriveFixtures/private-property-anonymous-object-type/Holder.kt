package kettle.sample

open class Registry<T>(val label: String) {
    fun describe(): String = "registry $label"
}

class Holder {
    private val registry = object : Registry<String>("instance") {}

    fun describe(): String = registry.describe()

    companion object {
        private val shared = object : Registry<Int>("shared") {}

        fun sharedLabel(): String = shared.label
    }
}
