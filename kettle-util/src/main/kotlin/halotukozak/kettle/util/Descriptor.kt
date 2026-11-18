package halotukozak.kettle.util

import java.util.stream.IntStream

/**
 * A JVM field descriptor (`I`, `Ljava/lang/String;`, `[I`) or method descriptor (`(I)Ljava/lang/String;`). Never
 * an internal class name and never a dotted name.
 */
@JvmInline
value class Descriptor(private val value: String) :
    CharSequence by value,
    Comparable<Descriptor> {
    init {
        require(isValid(value)) { "'$value' is not a JVM field or method descriptor" }
    }

    fun toNonEmptyString(): NonEmptyString = NES(value)

    override fun chars(): IntStream = value.chars()

    override fun codePoints(): IntStream = value.codePoints()

    override fun compareTo(other: Descriptor): Int = value compareTo other.value

    override fun toString(): String = value
}

fun CharSequence.toDescriptor(): Descriptor = Descriptor(toString())

fun CharSequence.toDescriptorOrNull(): Descriptor? = toString().let { if (isValid(it)) Descriptor(it) else null }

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
    return when (val char = value.getOrNull(index)) {
        null -> -1

        'L' -> {
            val end = value.indexOf(';', index)
            val name = value.substring(index + 1, if (end < 0) value.length else end)
            if (end < 0 || name.isEmpty() ||
                name.any { it == '.' || it == '[' || it == '(' || it == ')' }
            ) {
                -1
            } else {
                end + 1
            }
        }

        'V' -> if (index == start && start == 0) index + 1 else -1

        else -> if (char in PRIMITIVES) index + 1 else -1
    }
}
