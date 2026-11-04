@file:Suppress("NOTHING_TO_INLINE")

package dev.kettle.util

import java.util.stream.IntStream

/**
 * A non-blank name -- a bare identifier or a dotted/qualified one (`dottedName`, `fullName`). Replaces
 * scattered `require(x.isNotBlank())` guards with a type that cannot hold one.
 */
@JvmInline
value class Name @PublishedApi internal constructor(private val value: String) :
    CharSequence by value,
    Comparable<Name> {

    companion {
        operator fun invoke(value: String): Name = mkSafe(value)
    }

    override fun toString(): String = value

    operator fun component1(): String = value

    override fun chars(): IntStream = value.chars()

    override fun codePoints(): IntStream = value.codePoints()

    override fun compareTo(other: Name): Int = value compareTo other.value


    @Deprecated("Name is never empty", ReplaceWith("false"))
    inline fun isEmpty(): Boolean = false

    @Deprecated("Name is never empty", ReplaceWith("true"))
    inline fun isNotEmpty(): Boolean = true

    @Deprecated("Name is never blank", ReplaceWith("false"))
    inline fun isBlank(): Boolean = false

    @Deprecated("Name is never blank", ReplaceWith("true"))
    inline fun isNotBlank(): Boolean = true
}

@PublishedApi
internal inline fun mkUnsafe(value: String): Name = Name(value)

@PublishedApi
internal inline fun mkSafe(value: String): Name {
    require(value.isNotBlank())
    return Name(value)
}

inline fun Name.substring(startIndex: Int, endIndex: Int = length): Name =
    mkSafe(this.toString().substring(startIndex, endIndex))

inline fun Name.replace(
    oldChar: Char,
    newChar: Char,
    ignoreCase: Boolean = false,
): Name = mkUnsafe(this.toString().replace(oldChar, newChar, ignoreCase))

inline fun Name.replace(
    oldValue: String,
    newValue: String,
    ignoreCase: Boolean = false,
): Name = mkUnsafe(this.toString().replace(oldValue, newValue, ignoreCase))

inline fun Name.substringAfterLast(delimiter: Char, missingDelimiterValue: String = this.toString()): Name =
    mkSafe(this.toString().substringAfterLast(delimiter, missingDelimiterValue))

inline fun Name.substringBeforeLast(delimiter: Char, missingDelimiterValue: String = this.toString()): Name =
    mkSafe(this.toString().substringBeforeLast(delimiter, missingDelimiterValue))

inline fun Name.substringAfter(delimiter: Char, missingDelimiterValue: String = this.toString()): Name =
    mkSafe(this.toString().substringAfter(delimiter, missingDelimiterValue))

inline fun Name.substringBefore(delimiter: Char, missingDelimiterValue: String = this.toString()): Name =
    mkSafe(this.toString().substringBefore(delimiter, missingDelimiterValue))

inline fun Name.replaceFirstChar(transform: (Char) -> Char) =
    mkUnsafe(this.toString().replaceFirstChar(transform))

inline fun Name.removeSuffix(suffix: CharSequence): Name =
    mkSafe(this.toString().removeSuffix(suffix))

inline fun Name.removePrefix(prefix: CharSequence): Name =
    mkSafe(this.toString().removePrefix(prefix))

inline operator fun Name.plus(other: String): Name = mkUnsafe(this.toString() + other)

inline operator fun Name.plus(other: Name): Name = this + other.toString()


fun Name.removeSurrounding(prefix: CharSequence, suffix: CharSequence): Name =
    mkSafe(this.toString().removeSurrounding(prefix, suffix))
