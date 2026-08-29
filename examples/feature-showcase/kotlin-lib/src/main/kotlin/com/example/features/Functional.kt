package com.example.features

// Extended Fidelity table: FUTURE-11 (functional interfaces / SAM), FUTURE-07 (function literals with
// receiver, functional half), FUTURE-10 (callable references used as a function type), plus ordinary
// Kotlin function-typed parameters (the FIDELITY-07/Phase-8 fix these all build on).

/** FUTURE-11: a Kotlin `fun interface` compiles to an ordinary one-abstract-method JVM interface -- Scala
 *  3's own SAM conversion turns a plain lambda literal into an instance, zero Kettle-side bridging. */
fun interface IntTransformer {
    fun transform(x: Int): Int
}

fun applyTransformer(x: Int, t: IntTransformer): Int = t.transform(x)

/** Ordinary Kotlin function-typed parameters/returns -- `kotlin.FunctionN` maps to the real
 *  `kotlin.jvm.functions.FunctionN`, and a plain Scala 3 lambda literal SAM-converts to it directly. */
fun applyTwice(x: Int, f: (Int) -> Int): Int = f(f(x))

/** FUTURE-07 (functional half): `Recv.(A) -> B` erases IDENTICALLY to `(Recv, A) -> B` -- the Scala caller
 *  passes an ordinary lambda with the receiver as a leading positional parameter (`b => b.append(...)`),
 *  not Kotlin's own implicit-receiver DSL sugar (out of scope, see FEATURE-PARITY.md row 24). */
class Builder {
    var text: String = ""

    fun append(s: String) {
        text += s
    }
}

fun build(block: Builder.() -> Unit): String {
    val b = Builder()
    b.block()
    return b.text
}

/** FUTURE-10 (function-type half): a top-level function reference (`::square`) used where a function type
 *  is expected compiles to a synthetic `kotlin.jvm.functions.FunctionN` class -- indistinguishable, at the
 *  JVM/TASTY boundary, from a lambda-built one. */
fun square(x: Int): Int = x * x

val squareRef: (Int) -> Int = ::square

fun applyRef(x: Int): Int = squareRef(x)
