package kettle.sample

class Counter {
    var value: Int = 0
}

class Named {
    var label: String = "initial"
}

class LazyBackedCounter {
    var tracked: Int by CountingDelegate(0)
}

class CountingDelegate(private var backing: Int) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = backing
    operator fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: Int) { backing = value }
}
