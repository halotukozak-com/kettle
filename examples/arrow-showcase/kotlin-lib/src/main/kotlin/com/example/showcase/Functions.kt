package com.example.showcase

/**
 * Plain Kotlin functions taking/returning a Kotlin function type ((Int) -> Int, List<Int> -> ...). Both
 * functions below ONCE crashed calling them from `scala-consumer/Main.scala` — Kettle's own registry
 * genuinely refused both, with a real, located diagnostic:
 * ```
 * w: Kettle: function Functions.applyTwice: Kotlin function type kotlin.Function1 has no real classfile on
 * the JVM classpath (Kotlin's backend lowers a call site to kotlin.jvm.functions.Function1, a distinct class
 * from the source-level kotlin.Function1 this reference names); leaving it unrefused pickles a TYPEREF real
 * scalac cannot resolve [Kotlin function type; tracked as v1 representability limit]
 * ```
 * This was the SAME root cause FIDELITY-07 in `.planning/REQUIREMENTS.md` tracked via Arrow's own
 * `.map`/`.fold`/`.flatMap` — this file is what confirmed that finding independent of Arrow, with the
 * simplest possible fixture. **Fixed the same session**: `Scala3TypeMapping.kt` now maps `kotlin.FunctionN`
 * to the REAL `kotlin.jvm.functions.FunctionN` class, and a plain Scala 3 lambda literal SAM-converts to it
 * directly — no bridging code anywhere in Kettle. `mapAll`'s own `List<Int>` parameter also surfaced a
 * SECOND, closely related gap the same session (`kotlin.collections.List` erasing to the real
 * `java.util.List`, not a class of its own) — also fixed, in the same `BUILTINS` table. Both functions are
 * now called for real from `Main.scala`.
 */
fun applyTwice(
    x: Int,
    f: (Int) -> Int,
): Int = f(f(x))

fun mapAll(
    xs: List<Int>,
    f: (Int) -> Int,
): List<Int> = xs.map(f)
