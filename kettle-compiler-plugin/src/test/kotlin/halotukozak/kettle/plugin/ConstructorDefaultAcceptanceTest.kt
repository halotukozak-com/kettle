package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import halotukozak.kettle.testkit.toKotlinList
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldHaveAtLeastSize
import io.kotest.matchers.collections.shouldHaveAtMostSize
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A Kotlin constructor with default parameters is callable from Scala omitting the defaulted parameters
 * (`new Foo(1)`). The behavioural proofs (real kotlinc -> real Kettle plugin -> real scalac -> real JVM
 * execution) live in the `ctordefault-*` folders under `pluginDeriveFixtures/`; what stays here is the
 * TASTY-structure check, which has no Scala consumer to express as a fixture.
 */
class ConstructorDefaultAcceptanceTest {
    //language=kotlin
    private val fixtureSource = """
        package kettle.sample

        class Sized(val w: Int, val h: Int = 5) {
            fun area(): Int = w * h
        }

        class Middle(val a: Int, val b: Int = 1, val c: Int) {
            fun total(): Int = a + b + c
        }
        """.trimIndent()

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Ctors.kt" to fixtureSource)

    @Test
    fun `the emitted TASTY contains no DefaultConstructorMarker and no int mask`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)

        // The emitted DEFDEF/constructor parameter lists must contain no DefaultConstructorMarker and no
        // int mask -- proven by a real TASTY read-back (tasty-query), never a binary grep.
        ["kettle.sample.Sized" to 2, "kettle.sample.Middle" to 3].forEach { [fqn, primaryArity] ->
            val cls = inspector.topLevelClass(fqn)
            val ctors = cls
                .declarations(inspector.context)
                .toKotlinList()
                .filter { it.name().toString() == "<init>" }
                .map { it.asTerm() }
            withClue("$fqn must declare at least the primary <init> plus one reduced-arity overload") {
                ctors shouldHaveAtLeastSize 2
            }
            ctors.forAll { ctor ->
                val signature = ctor.signature(inspector.context)
                val rendered = signature.toDebugString()
                withClue(
                    "$fqn's <init> must not carry a DefaultConstructorMarker parameter -- that would mean " +
                        "Kettle's OWN emitted TASTY leaked kotlinc's marker+mask ABI",
                ) {
                    rendered shouldNotContain "DefaultConstructorMarker"
                }
                withClue(
                    "$fqn's <init> must never declare more parameters than the primary constructor's own " +
                        "arity ($primaryArity) -- an extra trailing int mask would mean the marker+mask shape " +
                        "leaked into Kettle's own TASTY; decoded signature: $rendered",
                ) {
                    signature.paramsSig().toKotlinList() shouldHaveAtMostSize primaryArity
                }
            }
        }
    }
}
