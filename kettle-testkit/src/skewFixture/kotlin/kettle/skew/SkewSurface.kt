package kettle.skew

/**
 * Phase 24 / 24-04 (CVALID-02, the version-skew slice) fixture — a SMALL PLAIN Kotlin library. This one
 * source set is compiled to a jar TWICE:
 *  * by the pinned Kotlin Gradle Plugin kotlinc 2.4.0 (`skewFixtureJar`, `@Metadata mv=[2,2,0]`), and
 *  * by a genuinely different REAL kotlinc — 1.9.25 — invoked as
 *    `java -cp kotlin-compiler-embeddable-1.9.25.jar org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` via a
 *    Gradle `JavaExec` (`skewFixtureKt19Jar`, `@Metadata mv=[1,9,0]`), with `-no-stdlib` and an explicit
 *    1.9.x stdlib on the classpath.
 *
 * The construct surface is deliberately broad-but-tiny so that a metadata proto-shape delta between the two
 * kotlinc majors would actually surface: a data class, an enum, a generic class with declaration-site
 * variance, and a nested sealed hierarchy (the `Either.Left`/`Ior.Both` shape 24-01's `classifierRef` fix
 * unblocked). NO Kettle dependency of any kind — `SkewFixtureHygieneTest` asserts its absence.
 */
data class Pair2(val a: Int, val b: String)

enum class Season { WINTER, SPRING, SUMMER, FALL }

class Box<out T>(val value: T)

sealed interface Node {
    data class A(val n: Int) : Node

    data class B(val s: String) : Node
}
