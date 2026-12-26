package kettle.sample

interface Event {
    val name: String
}

class Tick(override val name: String) : Event

data class EventAndArgument<E : Event>(val event: E, val argument: Any? = null)
