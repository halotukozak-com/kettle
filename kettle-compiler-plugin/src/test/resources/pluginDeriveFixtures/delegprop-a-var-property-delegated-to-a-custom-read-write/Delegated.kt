package kettle.sample

class LazyHolder {
    val value: String by lazy { "computed" }
}

class ReadOnlyDelegate(private val value: Int) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = value
}

class Box(initial: Int) {
    val tracked: Int by ReadOnlyDelegate(initial)
}

class MutableDelegate(private var backing: String) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): String = backing
    operator fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: String) { backing = value }
}

class Slot {
    var current: String by MutableDelegate("start")
}
