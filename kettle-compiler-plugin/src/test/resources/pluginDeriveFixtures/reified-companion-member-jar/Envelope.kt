package kettle.sample

import kotlin.reflect.typeOf

class Envelope(val description: String) {
    companion object {
        fun statusText(status: Int): String = status.toString()

        inline fun <reified T> payload(value: T, status: Int = 200): Envelope =
            Envelope("${T::class.simpleName}:${value is T}:${typeOf<T>().isMarkedNullable}:${statusText(status)}")
    }
}
