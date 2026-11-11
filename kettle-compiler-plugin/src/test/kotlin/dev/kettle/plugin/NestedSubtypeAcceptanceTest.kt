package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A real Kotlin sealed generic class whose subclasses are declared INSIDE its body — Arrow's
 * `Either`/`Ior` shape exactly — compiled through the real Kettle plugin and mapped as members of the
 * outer's companion object. This class pins the emit-time layout; the Scala 3 consumer legs (construct,
 * exhaustive match, execute) live in the `nestedsubtype-*` plugin-derive fixtures.
 *
 * The `Outcome` fixture below is a deliberate miniature of Arrow's `Ior` — THREE nested children rather
 * than `Either`'s two, since `Ior` is the better real-world test of exhaustiveness work.
 *
 * The fixture deliberately declares NO Kotlin `companion object`, so this class also exercises the
 * companion-synthesis path: the Scala consumer's `Outcome.Success`/`Outcome.Failure`/`Outcome.Partial` all
 * resolve against a companion object Kettle invented, not one Kotlin declared.
 *
 * **What this class does NOT prove:** anything about Arrow's actual vendored source (covered elsewhere);
 * and nothing about genuine Scala INNER classes — a Kotlin `inner` class is a different construct (it
 * captures an outer instance) and stays out of scope, still refused with a registry diagnostic.
 */
class NestedSubtypeAcceptanceTest {
    private fun outcomeFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Nested.kt" to
            //language=kotlin
            """
                package kettle.sample

                sealed class Outcome<out A, out B> {
                    data class Failure<out A>(val error: A) : Outcome<A, Nothing>()
                    data class Success<out B>(val value: B) : Outcome<Nothing, B>()
                    data class Partial<out A, out B>(val error: A, val value: B) : Outcome<A, B>()
                }
            """.trimIndent(),
    )

    @Test
    fun `a nested subtype tasty is emitted`(
        @TempDir tmp: Path,
    ) {
        val out = outcomeFixture(tmp)
        out.kettleWarnings.shouldBeEmpty()

        // NESTED_CLASS_TASTY_FILE_LAYOUT: exactly one .tasty file for the outer class, carrying every
        // nested class's TYPEDEF plus every nested companion pair inside its own TEMPLATE.
        out.files shouldContain "kettle/sample/Outcome.tasty"
        out.files shouldNotContain $$"kettle/sample/Outcome$Failure.tasty"
        out.files shouldNotContain $$"kettle/sample/Outcome$Success.tasty"
        out.files shouldNotContain $$"kettle/sample/Outcome$Partial.tasty"

        // kotlinc's own real nested-class JVM naming, byte-identical to Scala's own object-member flatname
        // (see RuntimeBackingSpec's KDoc) -- the fact the whole companion-object model rests on.
        ["Failure", "Success", "Partial"].forEach { inner ->
            withClue("expected a real kotlinc-emitted nested class file for $inner") {
                out.files shouldContain $$"kettle/sample/Outcome$$$inner.class"
            }
            withClue("expected a Kettle-backed nested module class for $inner") {
                out.files shouldContain $$"kettle/sample/Outcome$$$inner$.class"
            }
        }
    }
}
