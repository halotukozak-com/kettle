package com.example.showcase

import arrow.core.Either
import arrow.core.Ior
import arrow.core.Option

/**
 * Uses real vendored Arrow types in this module's OWN function signatures — not just Arrow-in-isolation.
 * Kettle carries `Either`/`Option`/`Ior`'s own TASTY (sealed hierarchy + case classes/objects) through to
 * the Scala consumer with the same native fidelity as this module's own [Shape] hierarchy, so a Scala 3
 * caller can `match` on the result of these functions exhaustively, with no `case _ =>` fallback.
 */

/** Parses [input] as a non-negative [Int], or explains why it couldn't. */
fun parsePositive(input: String): Either<String, Int> {
    val n = input.toIntOrNull() ?: return Either.Left("not a number: $input")
    return if (n >= 0) Either.Right(n) else Either.Left("negative: $n")
}

/** Looks up a greeting for [name] in a tiny built-in directory. */
fun lookupGreeting(name: String): Option<String> =
    Option.fromNullable(if (name == "kettle") "Hello from Kettle!" else null)

/**
 * Three fixed [Ior] values, one per branch -- deliberately NOT a single `combineScores(a, b)` taking
 * optional/nullable parameters. Two different parameter shapes were tried and both hit a real, tracked
 * gap building this very example (2026-08-28):
 *  - `Int?` (nullable primitive): FIDELITY-03 -- kotlinc boxes it to `java.lang.Integer`, but Kettle's
 *    TASTY signature said unboxed `Int`, so a real Scala caller got `NoSuchMethodError`.
 *  - `Option<Int>`: FIDELITY-13 -- `Option.None` cannot safely cross the Kotlin/Scala boundary in either
 *    direction today when the receiving side needs to recognize/compare it (a Kotlin `is None` check on a
 *    Scala-constructed `None` throws `ClassCastException`; the reverse direction throws `MatchError`).
 * Both are real, tracked in `.planning/REQUIREMENTS.md`, not fixed here. These three functions still prove
 * the SAME thing the showcase wants -- real `Ior` values, all three branches, exhaustively pattern-matched
 * from Scala -- without routing through either broken parameter shape.
 */
fun noScores(): Ior<String, Int> = Ior.Left("no scores provided")

fun oneScore(value: Int): Ior<String, Int> = Ior.Right(value)

fun bothScores(
    a: Int,
    b: Int,
): Ior<String, Int> = Ior.Both("both scores provided, summing", a + b)
