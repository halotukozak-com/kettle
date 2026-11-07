package kettle.aliasfix

// The expect class's own type-parameter name must be `V`, matching java.util.concurrent.atomic
// .AtomicReference<V>'s own declared name verbatim -- kotlinc's actual-typealias-to-Java-generic-class
// checker rejects a same-shape-but-differently-NAMED type parameter ("the names of type parameters are
// different"), measured against this exact fixture with the pinned kotlinc.
expect class AtomicRef<V>(initial: V) {
    fun get(): V

    fun set(newValue: V)
}

fun <T> newRef(initial: T): AtomicRef<T> = AtomicRef(initial)

fun <T> readRef(ref: AtomicRef<T>): T = ref.get()

typealias Label = String

fun labelOf(id: Int): Label = "user-$id"

fun names(): ArrayList<String> = arrayListOf("a", "b")
