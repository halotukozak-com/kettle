package com.example.features

// Extended Fidelity table: FIDELITY-04, delegated properties -- `val` AND `var`. Kotlin compiles a
// delegated property's accessor(s) to ordinary `getX()`/`setX(...)` methods regardless of what's inside;
// the delegation itself is hidden in the method BODY, invisible at the JVM signature level. `var` delegated
// properties needed row 26's own mutability fix (`Basics.kt`'s `Counter`) to become writable too -- fixed
// the same day it was found, see FEATURE-PARITY.md rows 12/26.

class LazyHolder {
    val value: String by lazy { "computed-once" }
}

class ReadOnlyDelegate(private val backing: Int) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = backing
}

class Tracked(initial: Int) {
    val current: Int by ReadOnlyDelegate(initial)
}

class ReadWriteDelegate(private var backing: Int) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = backing

    operator fun setValue(
        thisRef: Any?,
        property: kotlin.reflect.KProperty<*>,
        value: Int,
    ) {
        backing = value
    }
}

class MutableTracked(initial: Int) {
    var current: Int by ReadWriteDelegate(initial)
}
