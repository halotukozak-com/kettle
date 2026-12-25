package kettle.sample

enum class Render { AUTO, ALWAYS, NEVER }

@JvmInline
value class Rgb(val argb: UInt) {
    fun toHex(withSign: Boolean = true, render: Render = Render.AUTO): String =
        (if (withSign) "#" else "") + argb.toString(16) + "/" + render
}
