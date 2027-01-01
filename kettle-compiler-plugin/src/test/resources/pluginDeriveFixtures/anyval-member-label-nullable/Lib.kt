package kettle.anyvallabelnull

@JvmInline
value class Label(val text: String)

@JvmInline
value class Meters(val v: Double) {
    fun orNone(prefix: Label?): Label? = if (prefix == null) null else Label(prefix.text + v)

    fun maybe(): Label? = Label("m" + v)

    val tag: Label? get() = Label("tag" + v)
}

class Plain {
    fun orNone(prefix: Label?): Label? = if (prefix == null) null else Label(prefix.text + "!")
}
