package com.example.arrowglue

import arrow.core.Either
import arrow.core.Ior
import arrow.core.Option

/**
 * Phase 24 / 24-02 (CVALID-01 headless Arrow gate): a plain-kotlinc glue library over the REAL published
 * `io.arrow-kt:arrow-core:2.2.3` jar -- no `dev.kettle` anywhere in this file or its compiled output
 * (`ArrowGlueFixtureHygieneTest` grep-asserts it). Mirrors `examples/arrow-showcase/kotlin-lib`'s own
 * `com.example.showcase.ArrowGlue` helper surface exactly (same function names, same signatures, same
 * fixed-value `Ior` shape and its documented reason), over the real published jar rather than a vendored
 * source subset -- the more honest "consumed as a dependency" shape `24-RESEARCH.md` §1 recommends.
 */

/** Parses [input] as a non-negative [Int], or explains why it couldn't. */
fun parsePositive(input: String): Either<String, Int> {
    val n = input.toIntOrNull() ?: return Either.Left("not a number: $input")
    return if (n >= 0) Either.Right(n) else Either.Left("negative: $n")
}

/** Looks up a greeting for [name] in a tiny built-in directory. */
fun lookupGreeting(name: String): Option<String> = Option.fromNullable(
    if (name ==
        "kettle"
    ) {
        "Hello from Kettle!"
    } else {
        null
    },
)

/**
 * Three fixed [Ior] values, one per branch -- deliberately NOT a single `combineScores(a, b)` taking
 * optional/nullable parameters, mirroring `com.example.showcase.ArrowGlue`'s own documented reason
 * (FIDELITY-03 / FIDELITY-13, both real, tracked gaps unrelated to this fixture's own surface). These three
 * functions still prove the same thing CVALID-01 needs -- real `Ior` values, all three branches,
 * exhaustively pattern-matched from Scala.
 */
fun noScores(): Ior<String, Int> = Ior.Left("no scores provided")

fun oneScore(value: Int): Ior<String, Int> = Ior.Right(value)

fun bothScores(a: Int, b: Int): Ior<String, Int> = Ior.Both("both scores provided, summing", a + b)
