package halotukozak.kettle.util

/**
 * A JVM internal class name (`kettle/sample/Outer$Inner`), or the array form accepted by `CHECKCAST` and
 * `ANEWARRAY` (`[I`, `[Ljava/lang/String;`). Never a dotted name and never a method or field descriptor.
 */
@JvmInline
value class JvmInternalName(private val value: String) :
    CharSequence,
    Comparable<JvmInternalName> {
    init {
        require(value.isNotBlank()) { "an internal name is never blank" }
        require('.' !in value) { "'$value' is a dotted name, not an internal name" }
        require('(' !in value && ')' !in value) { "'$value' is a method descriptor, not an internal name" }
        require(value.startsWith('[') || (';' !in value && '[' !in value)) {
            "'$value' carries descriptor characters outside the array form"
        }
    }

    /** The slash-separated package of this name; empty for the default package. */
    val packagePath: String get() = value.substringBeforeLast('/', "")

    /** The part after the last slash, nested-class `$` segments included. */
    val simpleName: String get() = value.substringAfterLast('/')

    fun child(nestedSimpleName: String): JvmInternalName = JvmInternalName("$value\$$nestedSimpleName")

    override val length: Int get() = value.length

    override fun get(index: Int): Char = value[index]

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = value.subSequence(startIndex, endIndex)

    fun toNonEmptyString(): NonEmptyString = NES(value)

    override fun compareTo(other: JvmInternalName): Int = value compareTo other.value

    override fun toString(): String = value
}
