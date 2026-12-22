package kettle.anyvalnullclass

@JvmInline
value class Meters(val v: Double)

class Holder(val om: Meters?, var tag: Meters?) {
    var count: Meters? = null

    fun pick(m: Meters?, fallback: Int): Meters? = m ?: Meters(fallback.toDouble())

    fun pass(m: Meters?): Meters? = m

    fun describe(m: Meters?): String = m?.v?.toString() ?: "none"
}

enum class Mark(val width: Meters?) {
    WIDE(Meters(8.0)),
    NONE(null),
}

fun markWidth(mark: Mark): String = mark.width?.v?.toString() ?: "none"

fun makeHolder(v: Double?): Holder = Holder(if (v == null) null else Meters(v), null)
