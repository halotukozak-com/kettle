package kettle.sample

/**
 * Phase 19 / CSPIKE-01 toy fixture — a PLAIN Kotlin library. This source set is compiled by the ordinary
 * Kotlin Gradle Plugin with NO Kettle compiler plugin and NO dev.kettle dependency of any kind: it stands
 * in for an "already-published, plain Kotlin jar" whose author never ran Kettle. Do not add a Kettle
 * dependency here — `ToyFixtureHygieneTest` asserts its absence.
 */
class Point(val x: Int, val y: Int) {
    fun sum(): Int = x + y
}

class Box<T>(val value: T)
