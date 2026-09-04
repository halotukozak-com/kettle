package kettle.core

/**
 * Phase 20 / EXTRACT-01..03 + CPARITY-01 core-surface fixture — a PLAIN Kotlin library. This source set is
 * compiled by the ordinary Kotlin Gradle Plugin with NO Kettle compiler plugin and NO Kettle library dependency
 * of any kind: it stands in for an "already-published, plain Kotlin jar" whose author never ran Kettle. Do
 * not add a Kettle dependency here — `CoreFixtureHygieneTest` asserts its absence.
 *
 * A plain class, a non-generic interface, and an implementing class — the classifier resolver's
 * class-vs-interface fallback target.
 */
interface Greeter {
    fun greet(): String
}

class Point(val x: Int, val y: Int) {
    fun sum(): Int = x + y
}

class EnglishGreeter(val who: String) : Greeter {
    override fun greet(): String = "hi " + who
}
