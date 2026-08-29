package com.example.features

// Extended Fidelity table: FIDELITY-02, operator overloading. `operator` never changes the compiled JVM
// method name (kotlinc keeps `plus`/`get`/`invoke` as plain names) -- Kettle synthesizes a real, executable
// alias under the Scala-conventional symbolic name (`+`, `apply`, ...) alongside the always-unchanged
// plain-named method. Shape mirrors `OperatorOverloadAcceptanceTest`'s proven fixture.

class Vec(val x: Int, val y: Int) {
    fun show(): String = "$x,$y"

    operator fun plus(other: Vec): Vec = Vec(x + other.x, y + other.y)

    operator fun unaryMinus(): Vec = Vec(-x, -y)
}

class Grid(private val base: Int) {
    operator fun get(i: Int): Int = base + i * 10
}

class Adder(private val base: Int) {
    operator fun invoke(x: Int): Int = base + x
}
