package kettle.anyvalvarlabel

@JvmInline
value class Label(val text: String)

object Log {
    var last: String = "none"
}

@JvmInline
value class Meters(val v: Double) {
    var label: Label
        get() = Label(Log.last + v)
        set(value) {
            Log.last = value.text
        }
}
