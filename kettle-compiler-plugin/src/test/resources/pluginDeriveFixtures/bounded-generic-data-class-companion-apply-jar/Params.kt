package kettle.sample

interface Event

class Started(val name: String) : Event

data class EventAndArgument<E : Event>(val event: E, val argument: Any?)

fun started(): Started = Started("go")

interface Transition<E : Event> {
    val label: String
}

@ConsistentCopyVisibility
data class TransitionParams<E : Event> internal constructor(
    val transition: Transition<E>,
    val direction: String,
    val event: E,
    val argument: Any?,
)

fun transition(): Transition<Started> = object : Transition<Started> {
    override val label: String = "t1"
}
