package kettle.anyvallabel

@JvmInline
value class Label(val text: String)

@JvmInline
value class Meters(val v: Double) {
    fun named(prefix: Label): Label = Label(prefix.text + v)

    fun tagged(): Label = Label("m" + v)

    fun same(other: Label, extra: Int): String = other.text + extra

    val tag: Label get() = Label("tag" + v)
}
