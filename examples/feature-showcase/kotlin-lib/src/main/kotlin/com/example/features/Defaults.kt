package com.example.features

// Default/named parameters.
//  - Named arguments: Scala 3's `f(y = 2, x = 1)` reads real parameter names straight out of TASTY --
//    zero Kettle-side code needed.
//  - Default VALUES: a strict TRAILING run of Kotlin-defaulted parameters gets one real, executable Scala
//    overload per dropped suffix length (`greet(String)` alongside the full-arity `greet(String, String)`,
//    forwarding via `INVOKESTATIC` to kotlinc's own real `<name>$default`).
//  - `copy()` partial application, a NON-trailing default (single-parameter drop, positionally or by
//    name), and constructor default-parameter omission (`new Foo(1)`) all ship too -- see Person /
//    middleDefault / Sized below. (A Kotlin SECONDARY constructor carrying a default is refused with a
//    located diagnostic instead -- not exercised here, see ConstructorDefaultAcceptanceTest.)

fun greet(name: String, greeting: String = "hello"): String = "$greeting, $name"

class Rect(val width: Int, val height: Int) {
    fun area(): Int = width * height

    fun resize(newWidth: Int, newHeight: Int = 5): Rect = Rect(newWidth, newHeight)
}

// copy() partial application. Person's two fields have distinct JVM types (String, Int), so BOTH a
// leading-field drop (copy(age = ...)) and a trailing-field drop (copy(name = ...)) survive the mapper's
// erased-signature collision guard.
data class Person(val name: String, val age: Int)

// A NON-trailing default -- b is defaulted but followed by a required c. Ships as a single-drop overload
// omitting exactly b, positionally or by name; the dropped dummy is interleaved at b's ORIGINAL position,
// not appended at the end.
fun middleDefault(
    a: Int,
    b: Int = 1,
    c: Int
): Int = a + b + c

// A defaulted PRIMARY constructor parameter. `new Sized(3)` omits h and gets kotlinc's real default (5),
// not a dummy.
class Sized(val w: Int, val h: Int = 5) {
    fun area(): Int = w * h
}
