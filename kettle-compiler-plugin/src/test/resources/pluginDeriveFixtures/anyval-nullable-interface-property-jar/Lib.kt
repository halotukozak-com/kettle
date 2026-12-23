package kettle.anyvalnullif

@JvmInline
value class Meters(val v: Double)

interface HasWidth {
    val width: Meters?
}

interface Doubling : HasWidth {
    val doubled: Meters?
        get() = width?.let { Meters(it.v * 2) }
}

class FixedWidth(override val width: Meters?) : Doubling

class LazyWidth : HasWidth {
    override val width: Meters? by lazy { Meters(4.0) }
}

class Wrapped(inner: HasWidth) : HasWidth by inner

fun makeWide(v: Double?): Doubling = FixedWidth(if (v == null) null else Meters(v))

fun readWidth(h: HasWidth): String = h.width?.v?.toString() ?: "none"

fun readDoubled(h: Doubling): String = h.doubled?.v?.toString() ?: "none"
