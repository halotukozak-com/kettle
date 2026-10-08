package kettle.skew

/**
 * Version-skew fixture — a SMALL PLAIN Kotlin library, compiled by every Kotlin-matrix line's real kotlinc
 * (never the Kettle compiler plugin): the pinned line via the ordinary Kotlin Gradle Plugin build, and the
 * older lines via a real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` invoked out-of-process. Every line
 * shares the same sources and the same `-Xmulti-platform` compile shape; only the compiler/stdlib
 * coordinates differ per line.
 *
 * The construct surface covers one curated fixture per category: this file carries data class / enum /
 * generics / sealed hierarchy (`Pair2` / `Season` / `Box` / `Node`); [SkewValue.kt] carries the
 * `@JvmInline value class`; [SkewSuspend.kt] carries the top-level suspend fun; [SkewExpect.kt] (common) +
 * [SkewActual.kt] (JVM) carry the KMP expect/actual pair. NO Kettle dependency of any kind —
 * `SkewFixtureHygieneTest` asserts its absence.
 */
data class Pair2(val a: Int, val b: String)

enum class Season { WINTER, SPRING, SUMMER, FALL }

class Box<out T>(val value: T)

sealed interface Node {
    data class A(val n: Int) : Node

    data class B(val s: String) : Node
}
