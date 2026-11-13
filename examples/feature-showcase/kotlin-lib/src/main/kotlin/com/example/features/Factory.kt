@file:Suppress("ktlint:standard:filename")

package com.example.features

// Companion factory patterns. `companion object { operator fun invoke(...) }` lets a Kotlin caller write
// `Coord(x, y)` as if it were a constructor -- not a distinct mechanism from the ordinary `invoke` ->
// `apply` alias, just applied to a companion member. Shape mirrors `CompanionFactoryAcceptanceTest`'s
// proven fixture (renamed `Point` -> `Coord` here to avoid colliding with Shapes.kt's own data-class
// `Point`).

class Coord(val x: Int, val y: Int) {
    companion object {
        operator fun invoke(x: Int, y: Int): Coord = Coord(x, y)
    }

    fun show(): String = "($x, $y)"
}
