package halotukozak.kettle.util

import java.util.stream.IntStream

/**
 * A JVM internal class name (`kettle/sample/Outer$Inner`), or the array form accepted by `CHECKCAST` and
 * `ANEWARRAY` (`[I`, `[Ljava/lang/String;`). Never a dotted name and never a method or field descriptor.
 */
@JvmInline
public value class JvmInternalName(private val value: String) :
    CharSequence by value,
    Comparable<JvmInternalName> {
    init {
        problemWith(value)?.let { throw IllegalArgumentException(it) }
    }

    /** The slash-separated package of this name; empty for the default package. */
    public val packagePath: String get() = value.substringBeforeLast('/', "")

    /** The part after the last slash, nested-class `$` segments included. */
    public val simpleName: String get() = value.substringAfterLast('/')

    public fun child(nestedSimpleName: String): JvmInternalName = JvmInternalName("$value\$$nestedSimpleName")

    public operator fun plus(suffix: String): JvmInternalName = JvmInternalName(value + suffix)

    public fun toNonEmptyString(): NonEmptyString = NES(value)

    override fun chars(): IntStream = value.chars()

    override fun codePoints(): IntStream = value.codePoints()

    override fun compareTo(other: JvmInternalName): Int = value compareTo other.value

    override fun toString(): String = value
}

internal fun String.toJvmInternalName(): JvmInternalName = JvmInternalName(this)

internal fun String.toJvmInternalNameOrNull(): JvmInternalName? =
    if (problemWith(this) == null) JvmInternalName(this) else null

private fun problemWith(value: String): String? = when {
    value.isBlank() -> "an internal name is never blank"

    '.' in value -> "'$value' is a dotted name, not an internal name"

    '(' in value || ')' in value -> "'$value' is a method descriptor, not an internal name"

    !value.startsWith('[') && (';' in value || '[' in value) ->
        "'$value' carries descriptor characters outside the array form"

    else -> null
}
