package kettle.sample

@JvmInline
value class Pixel(val packed: Int) {
    constructor(r: Int, g: Int) : this((r shl 8) or g)

    constructor(r: Int, g: Int, b: Int = 7, a: Int = 1) : this((a shl 24) or (r shl 16) or (g shl 8) or b)

    fun value(): Int = packed
}
