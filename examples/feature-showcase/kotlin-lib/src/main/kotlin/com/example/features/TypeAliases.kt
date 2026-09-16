package com.example.features

// A monomorphic package-level typealias resolves transparently in a signature, via Mirror derivation, and
// via pattern matching; a typealias to a function type is usable as an ordinary Scala function value.

data class AliasedBox(val x: Int)

typealias BoxAlias = AliasedBox
typealias Handler = (Int) -> String

fun unboxAliased(b: AliasedBox): Int = b.x

fun applyHandler(h: Handler, n: Int): String = h(n)
