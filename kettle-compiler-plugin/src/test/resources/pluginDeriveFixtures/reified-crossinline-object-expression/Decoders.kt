package kettle.sample

interface Decoder<T> {
    fun supports(type: Class<*>): Boolean

    fun decode(text: String): T?
}

class IntDecoder : Decoder<Int> {
    override fun supports(type: Class<*>): Boolean = type == Int::class.javaObjectType

    override fun decode(text: String): Int? = text.toIntOrNull()
}

inline fun <T, reified U : Any> Decoder<T>.map(crossinline transform: (T) -> U): Decoder<U> =
    object : Decoder<U> {
        override fun supports(type: Class<*>): Boolean = U::class.java == type

        override fun decode(text: String): U? = this@map.decode(text)?.let { transform(it) }
    }

fun kotlinDirect(): String {
    val decoder = IntDecoder().map { it.toString() + "!" }
    return decoder.supports(String::class.java).toString() + "," + decoder.supports(Int::class.javaObjectType) + "," +
        decoder.decode("41")
}
