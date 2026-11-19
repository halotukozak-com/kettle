package halotukozak.kettle.util

import java.util.stream.IntStream

public fun NES(value: String): NonEmptyString = value.toNonEmpty()

/**
 * A non-blank name -- a bare identifier or a dotted/qualified one (`dottedName`, `fullName`). Replaces
 * scattered `require(x.isNotBlank())` guards with a type that cannot hold one.
 */
@JvmInline
public value class NonEmptyString
    @PublishedApi
    internal constructor(
        @PublishedApi internal val value: String
    ) : CharSequence by value,
        Comparable<NonEmptyString> {
        companion {
            public operator fun invoke(value: String): NonEmptyString = mkSafe(value)
        }

        override fun toString(): String = value

        internal operator fun component1(): String = value

        override fun chars(): IntStream = value.chars()

        override fun codePoints(): IntStream = value.codePoints()

        override fun compareTo(other: NonEmptyString): Int = value compareTo other.value

        @Deprecated("Name is never empty", ReplaceWith("false"))
        internal fun isEmpty(): Boolean = false

        @Deprecated("Name is never empty", ReplaceWith("true"))
        internal fun isNotEmpty(): Boolean = true

        @Deprecated("Name is never blank", ReplaceWith("false"))
        internal fun isBlank(): Boolean = false

        @Deprecated("Name is never blank", ReplaceWith("true"))
        internal fun isNotBlank(): Boolean = true
    }

public fun String.toNonEmpty(): NonEmptyString = mkSafe(this)

public fun String.toNonEmptyOrNull(): NonEmptyString? = if (isNotBlank()) mkUnsafe(this) else null

@PublishedApi
internal fun mkUnsafe(value: String): NonEmptyString = NonEmptyString(value)

@PublishedApi
internal fun mkSafe(value: String): NonEmptyString {
    require(value.isNotBlank())
    return NonEmptyString(value)
}

public fun NonEmptyString.substring(startIndex: Int, endIndex: Int = length): NonEmptyString =
    mkSafe(this.value.substring(startIndex, endIndex))

public fun NonEmptyString.replace(
    oldChar: Char,
    newChar: Char,
    ignoreCase: Boolean = false,
): NonEmptyString = mkUnsafe(this.value.replace(oldChar, newChar, ignoreCase))

public fun NonEmptyString.replace(
    oldValue: String,
    newValue: String,
    ignoreCase: Boolean = false,
): NonEmptyString = mkUnsafe(this.value.replace(oldValue, newValue, ignoreCase))

public fun NonEmptyString.substringAfterLast(
    delimiter: Char,
    missingDelimiterValue: String = this.value,
): NonEmptyString = mkSafe(this.value.substringAfterLast(delimiter, missingDelimiterValue))

public fun NonEmptyString.substringBeforeLast(
    delimiter: Char,
    missingDelimiterValue: String = this.value,
): NonEmptyString = mkSafe(this.value.substringBeforeLast(delimiter, missingDelimiterValue))

public fun NonEmptyString.substringAfter(delimiter: Char, missingDelimiterValue: String = this.value,): NonEmptyString =
    mkSafe(this.value.substringAfter(delimiter, missingDelimiterValue))

public fun NonEmptyString.substringBefore(
    delimiter: Char,
    missingDelimiterValue: String = this.value,
): NonEmptyString = mkSafe(this.value.substringBefore(delimiter, missingDelimiterValue))

public inline fun NonEmptyString.replaceFirstChar(transform: (Char) -> Char): NonEmptyString =
    mkUnsafe(this.value.replaceFirstChar(transform))

public fun NonEmptyString.removeSuffix(suffix: CharSequence): NonEmptyString = mkSafe(this.value.removeSuffix(suffix))

public fun NonEmptyString.removePrefix(prefix: CharSequence): NonEmptyString = mkSafe(this.value.removePrefix(prefix))

public operator fun NonEmptyString.plus(other: String): NonEmptyString = mkUnsafe(this.value + other)

public operator fun NonEmptyString.plus(other: NonEmptyString): NonEmptyString = this + other.value

public fun NonEmptyString.removeSurrounding(prefix: CharSequence, suffix: CharSequence): NonEmptyString =
    mkSafe(this.value.removeSurrounding(prefix, suffix))

public infix fun NonEmptyString?.dot(other: CharSequence): NonEmptyString =
    if (this == null) mkSafe(other.toString()) else mkUnsafe("$this.$other")
