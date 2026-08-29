package com.example.features

// Extended Fidelity table: FIDELITY-01, default/named parameters.
//  - Named arguments: Scala 3's `f(y = 2, x = 1)` reads real parameter names straight out of TASTY --
//    zero Kettle-side code needed.
//  - Default VALUES: a strict TRAILING run of Kotlin-defaulted parameters gets one real, executable Scala
//    overload per dropped suffix length (`greet(String)` alongside the full-arity `greet(String, String)`,
//    forwarding via `INVOKESTATIC` to kotlinc's own real `<name>$default`). A non-trailing default (a
//    default followed by a required parameter) stays unrepresented -- not exercised here, see
//    `DefaultArgumentAcceptanceTest`'s `middleDefault` for that documented gap.

fun greet(name: String, greeting: String = "hello"): String = "$greeting, $name"

class Rect(val width: Int, val height: Int) {
    fun area(): Int = width * height

    fun resize(newWidth: Int, newHeight: Int = 5): Rect = Rect(newWidth, newHeight)
}
