package com.example.features

// Extended Fidelity table: INNER-01, a single-level `inner class` -- "Option B"
// (`.planning/phases/13-inner-classes/13-INNER-VERDICT.md`): the outer instance is folded into the inner
// class's own primary constructor as a leading value parameter (`new Outer.Inner(outer, n)`), not Scala's
// own native path-dependent `outer.Inner` model.

class Outer(val label: String) {
    inner class Inner(val n: Int) {
        fun describe(): String = label + ":" + n
    }
}
