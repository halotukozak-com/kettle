package kettle.anyvalnullvc

@JvmInline
value class Meters(val v: Double) {
    fun orElse(other: Meters?): Meters = other ?: this

    fun maybe(keep: Boolean): Meters? = if (keep) this else null

    fun pass(other: Meters?): Meters? = other

    fun describe(other: Meters?): String = other?.v?.toString() ?: "none"

    val twin: Meters? get() = if (v > 0) this else null

    val none: Meters? get() = null
}
