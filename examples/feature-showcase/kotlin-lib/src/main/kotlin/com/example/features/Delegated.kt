package com.example.features

// Extended Fidelity table: FIDELITY-04, delegated properties -- `val` (read-only) only. Kotlin compiles a
// delegated property's accessor to an ordinary `getX()` method regardless of what's inside; the delegation
// itself is hidden in the method BODY, invisible at the JVM signature level. `var` delegated properties are
// NOT demonstrated here -- see FEATURE-PARITY.md row 26 (every `var` class-body property, delegated or not,
// still pickles as an immutable Scala `val`, a separate, broader, not-yet-fixed gap).

class LazyHolder {
    val value: String by lazy { "computed-once" }
}

class ReadOnlyDelegate(private val backing: Int) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = backing
}

class Tracked(initial: Int) {
    val current: Int by ReadOnlyDelegate(initial)
}
