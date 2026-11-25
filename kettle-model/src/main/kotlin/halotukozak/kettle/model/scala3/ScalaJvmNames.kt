package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

private val OPERATOR_CHAR_WORDS: Map<Char, String> = mapOf(
    '~' to "tilde",
    '=' to "eq",
    '<' to "less",
    '>' to "greater",
    '!' to "bang",
    '#' to "hash",
    '%' to "percent",
    '^' to "up",
    '&' to "amp",
    '|' to "bar",
    '+' to "plus",
    '-' to "minus",
    '*' to "times",
    '/' to "div",
    '\\' to "bslash",
    '?' to "qmark",
    '@' to "at",
    ':' to "colon",
)

/**
 * The JVM method name scalac gives a method with Scala name [name], and the name every compiled Scala call
 * site refers to it by, whatever class really declares it.
 *
 * Mirrors `scala.reflect.NameTransformer.encode`: an operator character becomes `$word`, any other
 * character that is not a Java identifier part becomes `$uXXXX` (four uppercase hex digits), and every
 * Java identifier part is kept. TASTY stores the unencoded name, so a Kotlin member whose own JVM name is
 * the raw `name` is unreachable from Scala until a method under this encoded name forwards to it.
 */
public fun scalaJvmName(name: NonEmptyString): NonEmptyString = NES(
    buildString {
        for (ch in name) {
            val word = OPERATOR_CHAR_WORDS[ch]
            when {
                word != null -> append('$').append(word)

                Character.isJavaIdentifierPart(ch) -> append(ch)

                else -> append("\$u").append(
                    ch.code
                        .toString(16)
                        .uppercase()
                        .padStart(4, '0'),
                )
            }
        }
    },
)
