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
