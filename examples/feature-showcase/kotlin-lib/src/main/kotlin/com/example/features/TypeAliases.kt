package com.example.features

// Extended Fidelity table: TYPEALIAS-01 (a monomorphic package-level typealias resolves transparently in a
// signature, via Mirror derivation, and via pattern matching) and TYPEALIAS-02 (a typealias to a function
// type is usable as an ordinary Scala function value).

data class AliasedBox(val x: Int)

typealias BoxAlias = AliasedBox
typealias Handler = (Int) -> String

fun unboxAliased(b: AliasedBox): Int = b.x

fun applyHandler(h: Handler, n: Int): String = h(n)
