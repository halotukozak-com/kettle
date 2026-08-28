package com.example.showcase

/**
 * A generic class with declaration-site variance (`out`, covariant) — Kettle emits this as a Scala 3
 * `class Box[+T]`, so `Box[Circle]` is a subtype of `Box[Shape]` from Scala exactly as Kotlin's
 * `Box<Circle>` is a subtype of `Box<Shape>`.
 */
class Box<out T>(val value: T) {
    fun <R> map(f: (T) -> R): Box<R> = Box(f(value))
}

/**
 * A generic class with declaration-site variance (`in`, contravariant) — Kettle emits this as a Scala 3
 * `class Sink[-T]`, so a `Sink[Shape]` can stand in wherever a `Sink[Circle]` is expected.
 */
class Sink<in T> {
    private val received = mutableListOf<Any?>()

    fun accept(value: T) {
        received += value
    }

    fun count(): Int = received.size
}

/** An `object` singleton — Kettle emits this as a real Scala 3 `object`, with a genuine `MODULE$`-backed
 * runtime instance, so `Registry.describe(...)` reads from Scala like calling a method on a native
 * Scala object.
 */
object Registry {
    fun describe(shape: Shape): String = "registry: " + describeShape(shape)
}
