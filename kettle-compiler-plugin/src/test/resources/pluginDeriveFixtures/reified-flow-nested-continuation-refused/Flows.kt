package kettle.sample.flows

interface Sink<in T> {
    suspend fun emit(value: T)
}

interface Source<out T> {
    suspend fun collect(sink: Sink<T>)
}

inline fun <T> Source<T>.filterBy(crossinline predicate: suspend (T) -> Boolean): Source<T> {
    val upstream = this
    return object : Source<T> {
        override suspend fun collect(sink: Sink<T>) {
            upstream.collect(
                object : Sink<T> {
                    override suspend fun emit(value: T) {
                        if (predicate(value)) sink.emit(value)
                    }
                },
            )
        }
    }
}

inline fun <reified R> Source<*>.filterIsInstance(): Source<R> = (this as Source<Any?>).filterBy { it is R } as Source<R>
