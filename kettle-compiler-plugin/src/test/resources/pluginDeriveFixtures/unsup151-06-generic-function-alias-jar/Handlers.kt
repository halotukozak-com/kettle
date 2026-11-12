package kettle.sample

typealias Handler<T> = (T) -> Unit

fun <T> dispatch(handler: Handler<T>, value: T) {
    handler(value)
}
