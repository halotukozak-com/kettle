package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **What this proves:** the unsupported-feature registry's "skip with warning, never abort the module"
 * contract, from REAL Kotlin source through the real Kettle compiler plugin: a module containing one
 * supported and one deliberately-out-of-v1-scope declaration compiles fully, emits usable TASTY for the
 * supported declaration, and produces a located, categorised warning for the other — proven on this small
 * fixture BEFORE Arrow's real source is ever pointed at the registry.
 *
 * **What this does NOT prove:** nothing about Arrow itself, and nothing about the registry's OTHER
 * categories (`NESTED_CLASS`, ...) — [UnsupportedFeatureRegistryTest] already
 * covers those at the mapper-unit level; this test's whole point is the real-pipeline rung for
 * exactly one representative category; the Scala consumer rung lives in the `unsupportedskip-*` plugin-derive fixture.
 */
class UnsupportedFeatureSkipAcceptanceTest {
    companion {
        private fun mixedFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
            tmp,
            "Mixed.kt" to
                //language=kotlin
                """
                    package kettle.sample

                    class Supported {
                        fun twice(x: Int): Int = x * 2
                    }

                    class Unsupported {
                        inline fun <reified T> nameOf(value: T): String = T::class.simpleName ?: "?"
                    }
                """.trimIndent(),
        )
    }

    @Test
    fun `the module compiles and the supported declaration still emits tasty`(
        @TempDir tmp: Path,
    ) {
        val out = mixedFixture(tmp)
        withClue("the Kotlin build must not have aborted — no TASTY was written at all") {
            out.attribution.total shouldBeGreaterThan 0
        }
        out.files shouldContain "kettle/sample/Supported.tasty"
    }

    @Test
    fun `the unsupported declaration produces a located, categorised warning`(
        @TempDir tmp: Path,
    ) {
        val out = mixedFixture(tmp)
        withClue("warnings were: " + out.kettleWarnings) { out.kettleWarnings shouldHaveSize 1 }
        val warning = out.kettleWarnings.single()
        warning shouldContain "kettle.sample.Unsupported.nameOf"
        warning shouldContain "[at Mixed.kt:"
        warning shouldContain "reified type parameter"
    }
}
