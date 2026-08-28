package com.example.showcase

/**
 * Plain Kotlin functions taking/returning a Kotlin function type ((Int) -> Int, List<Int> -> ...). NEITHER
 * function below is callable from `scala-consumer/Main.scala` — Kettle's own registry genuinely refuses
 * both, with a real, located diagnostic:
 * ```
 * w: Kettle: function Functions.applyTwice: Kotlin function type kotlin.Function1 has no real classfile on
 * the JVM classpath (Kotlin's backend lowers a call site to kotlin.jvm.functions.Function1, a distinct class
 * from the source-level kotlin.Function1 this reference names); leaving it unrefused pickles a TYPEREF real
 * scalac cannot resolve [Kotlin function type; tracked as v1 representability limit]
 * ```
 * This is the SAME root cause FIDELITY-07 in `.planning/REQUIREMENTS.md` already tracks via Arrow's own
 * `.map`/`.fold`/`.flatMap` (and, confirmed the same session this file was added: `arrow.core.Either.map`/
 * `.flatMap` and `Option.map`/`.flatMap` too — meaning a Scala 3 `for`-comprehension over a Kettle-emitted
 * `Either`/`Option` doesn't compile today either, since desugaring a `for` needs exactly these refused
 * members). This file exists to confirm that finding independent of Arrow, with the simplest possible
 * fixture, not to demonstrate working functionality — deliberately left uncalled from `Main.scala`, the same
 * way `ArrowGlue.kt`'s own note documents its still-open gaps.
 */
fun applyTwice(
    x: Int,
    f: (Int) -> Int,
): Int = f(f(x))

fun mapAll(
    xs: List<Int>,
    f: (Int) -> Int,
): List<Int> = xs.map(f)
