package kettle.shapethree

class Plain private constructor(val v: Int) {
    constructor(label: String, scale: Int = 1) : this(label.length * scale)
}

class WithCompanion private constructor(val v: Int) {
    constructor(label: String, extra: Int = 0) : this(label.length + extra)

    companion object {
        fun of(v: Int): WithCompanion = WithCompanion(v)
    }
}

class OnlyFactory private constructor(val v: Int) {
    companion object {
        fun of(v: Int): OnlyFactory = OnlyFactory(v)
    }
}

object Solo {
    val tag = "solo"
}

fun isOnlyFactory(a: Any): Boolean = a === OnlyFactory.Companion
