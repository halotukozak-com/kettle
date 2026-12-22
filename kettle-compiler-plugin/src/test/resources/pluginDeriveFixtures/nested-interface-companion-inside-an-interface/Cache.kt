package kettle.nested.cache

interface Cache<K : Any, V : Any> {
    fun size(): Int

    interface Builder<K : Any, V : Any> {
        fun build(): Cache<K, V>

        companion object {
            operator fun <K : Any, V : Any> invoke(): Builder<K, V> = DefaultBuilder()
        }
    }
}

private class DefaultBuilder<K : Any, V : Any> : Cache.Builder<K, V> {
    override fun build(): Cache<K, V> = object : Cache<K, V> {
        override fun size(): Int = 7
    }
}
