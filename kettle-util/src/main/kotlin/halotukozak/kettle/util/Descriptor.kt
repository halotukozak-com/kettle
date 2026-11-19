package halotukozak.kettle.util

import java.util.stream.IntStream

/**
 * A JVM field descriptor (`I`, `Ljava/lang/String;`, `[I`) or method descriptor (`(I)Ljava/lang/String;`). Never
 * an internal class name and never a dotted name.
 */
@JvmInline
public value class Descriptor(private val value: String) :
    CharSequence by value,
    Comparable<Descriptor> {
    init {
        require(isValid(value)) { "'$value' is not a JVM field or method descriptor" }
    }

    public fun toNonEmptyString(): NonEmptyString = NES(value)

    override fun chars(): IntStream = value.chars()

    override fun codePoints(): IntStream = value.codePoints()

    override fun compareTo(other: Descriptor): Int = value compareTo other.value

    override fun toString(): String = value
}

public fun CharSequence.toDescriptor(): Descriptor = Descriptor(toString())

internal fun CharSequence.toDescriptorOrNull(): Descriptor? =
    toString().let { if (isValid(it)) Descriptor(it) else null }

private const val PRIMITIVES = "ZBCSIJFD"

private fun isValid(value: String): Boolean =
    if (value.startsWith('(')) isMethod(value) else fieldTypeEnd(value, 0) == value.length

private fun isMethod(value: String): Boolean {
    var index = 1
    while (index < value.length && value[index] != ')') {
        index = fieldTypeEnd(value, index)
        if (index < 0) return false
    }
    if (index >= value.length) return false
    val returnStart = index + 1
    val isVoid = value.getOrNull(returnStart) == 'V' && returnStart + 1 == value.length
    return isVoid || fieldTypeEnd(value, returnStart) == value.length
}

/** The index just past the field type starting at [start], or -1 when none starts there. */
private fun fieldTypeEnd(value: String, start: Int): Int {
    var index = start
    while (value.getOrNull(index) == '[') index++

    fun classTypeEnd(): Int {
        val end = value.indexOf(';', index)
        if (end < 0) return -1
        val name = value.substring(index + 1, end)
        return if (name.isEmpty() || name.any { it in ".[()" }) -1 else end + 1
    }

    fun isVoidAtStart(): Boolean = index == start && start == 0

    return when (val char = value.getOrNull(index)) {
        null -> -1
        'L' -> classTypeEnd()
        'V' -> if (isVoidAtStart()) index + 1 else -1
        else -> if (char in PRIMITIVES) index + 1 else -1
    }
}
