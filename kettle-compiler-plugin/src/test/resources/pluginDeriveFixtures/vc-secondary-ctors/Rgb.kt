package kettle.sample

@JvmInline
value class Rgb(val argb: UInt) {
    constructor(r: UByte, g: UByte, b: UByte, a: UByte = 0xff.toUByte()) :
        this(Rgb(r.toInt(), g.toInt(), b.toInt(), a.toInt()).argb)

    constructor(r: Int, g: Int, b: Int, a: Int = 0xff) :
        this(((a shl 24) or (r shl 16) or (g shl 8) or b).toUInt())

    constructor(r: Float, g: Float, b: Float, a: Float = 1f) :
        this(Rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt(), (a * 255).toInt()).argb)

    fun hex(): String = argb.toString(16)
}
