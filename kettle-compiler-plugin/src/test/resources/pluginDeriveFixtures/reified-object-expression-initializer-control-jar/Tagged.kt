package kettle.sample

class Counter {
    var value = 0
}

val counter = Counter()

fun initializationCount(): Int = counter.value

abstract class Ref<A>

inline fun <reified T : Any> tagged(): Ref<T> = object : Ref<T>() {
    init {
        counter.value++
    }
}
