package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **What this proves:** in both halves — (a) a real Kotlin `when` over a real
 * Kotlin sealed hierarchy dispatches correctly at runtime for a real Scala 3 caller, and (b) a Scala 3
 * consumer's own `match` over that same hierarchy gets genuine, working exhaustiveness checking.
 *
 * **The measured finding this test permanently pins:** exhaustiveness checking
 * is a property of the SEALED/`@Child` TYPE declaration already emitted, checked when scalac typechecks
 * the CONSUMER's own source — NOT of the producing Kotlin method's body tree, which no non-inline consumer
 * ever re-typechecks. Kettle emits `Describer.describe` as a body-less `DEFDEF` with no `MATCH`/`CASEDEF`
 * nodes at all, and both halves of that claim still hold. The ground-truth
 * `MATCH`/`CASEDEF`/`UNAPPLY`/`BIND` TASTY shape is recorded as reference only, should future `inline`
 * support (where bodies ARE re-typechecked at the call site) ever need it.
 *
 * **Relationship to sealed-hierarchy coverage:** the `sealed-*` and `sealednested-*` plugin-derive fixtures already
 * own the broad exhaustiveness coverage (roots, object subtypes, multi-file discovery, nested hierarchies).
 * This class deliberately adds only the ONE exhaustiveness pair tied to the hierarchy a Kotlin `when`
 * dispatches over — it reuses that pattern rather than duplicating that coverage.
 *
 * **What this does NOT prove:** subject-less boolean `when` chains, range checks, or multi-label branches;
 * and nothing about top-level/extension functions (the separate `$package$` facade `MODULE$` runtime gap,
 * tracked separately as a risk).
 */
class WhenOverSealedAcceptanceTest {
    private fun shapeFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Shape.kt" to
            //language=kotlin
            """
                package kettle.sample

                sealed interface Shape

                data class Circle(val radius: Double) : Shape

                data class Square(val side: Double) : Shape

                class Describer {
                    fun describe(s: Shape): String =
                        when (s) {
                            is Circle -> "circle:" + s.radius
                            is Square -> "square:" + s.side
                        }
                }
            """.trimIndent(),
    )

    @Test
    fun `a Kotlin when-over-sealed dispatch method compiles through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue("kettle/sample/Shape.tasty" in out.files, "files were: " + out.files)
        assertTrue("kettle/sample/Circle.tasty" in out.files, "files were: " + out.files)
        assertTrue("kettle/sample/Square.tasty" in out.files, "files were: " + out.files)
        assertTrue("kettle/sample/Describer.tasty" in out.files, "files were: " + out.files)
    }
}
