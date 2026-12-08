package kettle.sample

object Registry {
    val name: String = "reg"

    class Entry(val id: Int) {
        fun show(): String = "entry $id"
    }

    data class Row(val id: Int)

    class Box<T>(val value: T)

    interface Sink {
        fun take(e: Entry): String
    }

    enum class Mode { FAST, SLOW }

    object Sub {
        fun hello(): String = "sub"

        object Deeper {
            val tag: String = "deeper"

            class Leaf(val n: Int)
        }
    }

    data object Marker

    sealed class State {
        object Idle : State()

        data class Busy(val job: Int) : State()
    }

    sealed interface Signal

    object Go : Signal

    object Stop : Signal

    fun describe(e: Entry): String = e.show()

    fun mode(): Mode = Mode.SLOW

    fun sub(): Sub = Sub
}

interface Handler {
    fun handle(r: Registry, s: Registry.Sub, d: Registry.Sub.Deeper, e: Registry.Entry): String

    fun pick(): Registry.Sub.Deeper
}

class KotlinHandler : Handler {
    override fun handle(r: Registry, s: Registry.Sub, d: Registry.Sub.Deeper, e: Registry.Entry): String =
        "kotlin ${r.name} ${s.hello()} ${d.tag} ${e.id}"

    override fun pick(): Registry.Sub.Deeper = Registry.Sub.Deeper
}

fun runHandler(h: Handler): String =
    h.handle(Registry, Registry.Sub, Registry.Sub.Deeper, Registry.Entry(3)) + " " + (h.pick() === Registry.Sub.Deeper)

fun identities(r: Any, s: Any, d: Any, m: Any): String =
    "${r === Registry} ${s === Registry.Sub} ${d === Registry.Sub.Deeper} ${m === Registry.Marker}"

fun state(s: Registry.State): String = when (s) {
    is Registry.State.Idle -> "idle"
    is Registry.State.Busy -> "busy ${s.job}"
}

fun signal(s: Registry.Signal): String = when (s) {
    is Registry.Go -> "go"
    is Registry.Stop -> "stop"
}

fun sink(s: Registry.Sink): String = s.take(Registry.Entry(5))

fun sums(e: Registry.Entry, r: Registry.Row, b: Registry.Box<String>, m: Registry.Mode, l: Registry.Sub.Deeper.Leaf): String =
    "${e.id} ${r.id} ${b.value} ${m.name} ${l.n}"

fun reflection(): String = listOf(
    Registry.Sub.Deeper.javaClass.name,
    Registry.Entry::class.qualifiedName,
    Registry.Sub::class.objectInstance === Registry.Sub,
    Registry::class.nestedClasses.mapNotNull { it.simpleName }.sorted().joinToString("+"),
).joinToString()
