package kettle.nestedcomp

interface Store<K : Any, V : Any> {
    fun size(): Int

    interface Builder<K : Any, V : Any> {
        fun capacity(n: Int): Builder<K, V>

        fun build(): Store<K, V>

        companion object {
            operator fun <K : Any, V : Any> invoke(): Builder<K, V> = StoreBuilder()
        }
    }
}

private class StoreBuilder<K : Any, V : Any> : Store.Builder<K, V> {
    private var capacity = 0

    override fun capacity(n: Int): Store.Builder<K, V> {
        capacity = n
        return this
    }

    override fun build(): Store<K, V> = object : Store<K, V> {
        override fun size(): Int = capacity
    }
}
