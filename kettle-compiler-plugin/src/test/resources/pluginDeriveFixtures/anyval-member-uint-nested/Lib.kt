package kettle.anyvaluint

@JvmInline
value class Name(val text: String)

@JvmInline
value class Tag(val name: Name)

@JvmInline
value class Meters(val v: Double) {
    fun count(): UInt = v.toInt().toUInt()

    fun plus(extra: UInt): UInt = v.toInt().toUInt() + extra

    fun tagged(prefix: Tag): Tag = Tag(Name(prefix.name.text + v))

    fun nested(): Tag = Tag(Name("n$v"))

    val total: UInt get() = v.toInt().toUInt() * 2u
}
