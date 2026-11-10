@file:Suppress("NOTHING_TO_INLINE")

package dev.kettle.util

import java.util.stream.IntStream

inline fun NES(value: String): NonEmptyString = mkSafe(value)

/**
 * A non-blank name -- a bare identifier or a dotted/qualified one (`dottedName`, `fullName`). Replaces
 * scattered `require(x.isNotBlank())` guards with a type that cannot hold one.
 */
@JvmInline
value class NonEmptyString @PublishedApi internal constructor(private val value: String) :
    CharSequence by value,
    Comparable<NonEmptyString> {

    companion {
        inline operator fun invoke(value: String): NonEmptyString = mkSafe(value)
    }

    override fun toString(): String = value

    operator fun component1(): String = value

    override fun chars(): IntStream = value.chars()

    override fun codePoints(): IntStream = value.codePoints()

    override fun compareTo(other: NonEmptyString): Int = value compareTo other.value


    @Deprecated("Name is never empty", ReplaceWith("false"))
    fun isEmpty(): Boolean = false

    @Deprecated("Name is never empty", ReplaceWith("true"))
    fun isNotEmpty(): Boolean = true

    @Deprecated("Name is never blank", ReplaceWith("false"))
    fun isBlank(): Boolean = false

    @Deprecated("Name is never blank", ReplaceWith("true"))
    fun isNotBlank(): Boolean = true
}


inline fun String.toNonEmpty(): NonEmptyString = mkSafe(this)

@PublishedApi
internal inline fun mkUnsafe(value: String): NonEmptyString = NonEmptyString(value)

@PublishedApi
internal inline fun mkSafe(value: String): NonEmptyString {
    require(value.isNotBlank())
    return NonEmptyString(value)
}

inline fun NonEmptyString.substring(startIndex: Int, endIndex: Int = length): NonEmptyString =
    mkSafe(this.toString().substring(startIndex, endIndex))

inline fun NonEmptyString.replace(
    oldChar: Char,
    newChar: Char,
    ignoreCase: Boolean = false,
): NonEmptyString = mkUnsafe(this.toString().replace(oldChar, newChar, ignoreCase))

inline fun NonEmptyString.replace(
    oldValue: String,
    newValue: String,
    ignoreCase: Boolean = false,
): NonEmptyString = mkUnsafe(this.toString().replace(oldValue, newValue, ignoreCase))

inline fun NonEmptyString.substringAfterLast(
    delimiter: Char,
    missingDelimiterValue: String = this.toString(),
): NonEmptyString =
    mkSafe(this.toString().substringAfterLast(delimiter, missingDelimiterValue))

inline fun NonEmptyString.substringBeforeLast(
    delimiter: Char,
    missingDelimiterValue: String = this.toString(),
): NonEmptyString =
    mkSafe(this.toString().substringBeforeLast(delimiter, missingDelimiterValue))

inline fun NonEmptyString.substringAfter(
    delimiter: Char,
    missingDelimiterValue: String = this.toString(),
): NonEmptyString =
    mkSafe(this.toString().substringAfter(delimiter, missingDelimiterValue))

inline fun NonEmptyString.substringBefore(
    delimiter: Char,
    missingDelimiterValue: String = this.toString(),
): NonEmptyString =
    mkSafe(this.toString().substringBefore(delimiter, missingDelimiterValue))

inline fun NonEmptyString.replaceFirstChar(transform: (Char) -> Char) =
    mkUnsafe(this.toString().replaceFirstChar(transform))

inline fun NonEmptyString.removeSuffix(suffix: CharSequence): NonEmptyString =
    mkSafe(this.toString().removeSuffix(suffix))

inline fun NonEmptyString.removePrefix(prefix: CharSequence): NonEmptyString =
    mkSafe(this.toString().removePrefix(prefix))

inline operator fun NonEmptyString.plus(other: String): NonEmptyString = mkUnsafe(this.toString() + other)

inline operator fun NonEmptyString.plus(other: NonEmptyString): NonEmptyString = this + other.toString()

inline fun NonEmptyString.removeSurrounding(prefix: CharSequence, suffix: CharSequence): NonEmptyString =
    mkSafe(this.toString().removeSurrounding(prefix, suffix))

inline infix fun NonEmptyString?.dot(other: CharSequence): NonEmptyString =
    if (this == null) mkSafe(other.toString()) else mkUnsafe("$this.$other")
