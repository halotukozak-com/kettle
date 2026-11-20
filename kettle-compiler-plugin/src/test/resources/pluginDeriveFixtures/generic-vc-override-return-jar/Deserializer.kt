package kettle.sample

@JvmInline
value class Nel<out E>(val all: List<E>)

abstract class Deserializer<T> {
    abstract fun deserialize(text: String): T
}

class NelDeserializer : Deserializer<Nel<*>>() {
    override fun deserialize(text: String): Nel<*> = Nel(text.split(",").map { it.trim() })
}
