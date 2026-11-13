@file:Suppress("ktlint:standard:filename")

package com.example.features

// A single-level `inner class`: the outer instance is folded into the inner class's own primary
// constructor as a leading value parameter (`new Outer.Inner(outer, n)`), not Scala's own native
// path-dependent `outer.Inner` model.

class Outer(val label: String) {
    inner class Inner(val n: Int) {
        fun describe(): String = label + ":" + n
    }
}
