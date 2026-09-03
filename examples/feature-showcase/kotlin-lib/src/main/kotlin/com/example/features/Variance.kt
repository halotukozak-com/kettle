package com.example.features

// Core Shapes table: TYPE-03 -- Kotlin declaration-site variance (`in`/`out`) -> Scala 3's own `-`/`+`
// declaration-site variance, proven with a real widening assignment (not just typechecking the declaration).

/** `out T`: `Box[Circle] <: Box[Shape]` -- a real covariant widening assignment in Main.scala proves this. */
class Box<out T>(val value: T)

/** `in T`: `Sink[Shape] <: Sink[Circle]` -- a real contravariant widening assignment in Main.scala. */
class Sink<in T> {
    private var count = 0

    fun accept(value: T) {
        count += 1
    }

    fun count(): Int = count
}

// GENINFER-02 (Phase 16, v1.1): a two-type-parameter generic class -- `Pair(a, b)` infers BOTH A and B via
// Scala 3 Creator Applications, no explicit type argument needed.
class Pair<A, B>(val a: A, val b: B)

class Tag(val name: String)
