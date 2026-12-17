package kettle.sample

data class Message(val key: String, val args: List<String> = emptyList(), val text: String = key) {
    override fun toString(): String = text
}

sealed interface ValidationError {
    val message: Message

    data class Root(override val message: Message) : ValidationError {
        override fun toString(): String = message.toString()
    }

    data class Field(val name: String, override val message: Message) : ValidationError

    data class Element(val index: Int, override val message: Message, val detail: String) : ValidationError
}

interface Named {
    val label: String
}

open class Plain(override val label: String) : Named

class Sub(label: String, val extra: Int) : Plain(label)
