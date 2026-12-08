package kettle.companionapply

interface Named {
    fun name(): String
}

class Counter(val start: Int) {
    constructor(label: String, scale: Int = 2) : this(label.length * scale)

    companion object {
        fun zero(): Counter = Counter(0)
    }
}

class Widget(val w: Int, val h: Int = 3) {
    companion object {
        fun square(n: Int): Widget = Widget(n, n)
    }
}

class Box<T>(val value: T) {
    companion object {
        fun <T> of(v: T): Box<T> = Box(v)
    }
}

class Tagged(val tag: String) {
    companion object : Named {
        override fun name(): String = "tagged"
    }
}

fun isCounterCompanion(a: Any): Boolean = a === Counter.Companion

fun isWidgetCompanion(a: Any): Boolean = a === Widget.Companion

fun isBoxCompanion(a: Any): Boolean = a === Box.Companion

fun isTaggedCompanion(a: Any): Boolean = a === Tagged.Companion

fun nameOf(n: Named): String = n.name()
