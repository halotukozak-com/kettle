package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The mandatory erased-signature collision guard for synthesized default-argument overloads, proven at
 * rung-3 (real kotlinc 2.4.0 -> real
 * Kettle plugin -> real scalac -> real JVM). Lives in its OWN fixture so it can deliberately produce ONE
 * Kettle warning without polluting the warning-free default-argument fixtures.
 *
 * `clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` has a trailing default run of 1 (`d`), so the synthesized
 * overloads are drop-`d` `[a,b,c]` and drop-`b` `[a,c,d]` — both erase to `(III)`. The first-seen (drop-`d`)
 * survives; drop-`b` is refused with a located diagnostic and the module still compiles.
 *
 * Do not weaken an assertion, drop `-Werror`, or replace `invokeObjectMethod` with a typecheck-only
 * assertion — a red test here is a production finding to triage.
 */
class DefaultArgumentCollisionAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2): Int = a + b + c + d

            fun safe(x: Int, y: Int = 5): Int = x + y
            """
    }

    private fun fixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Clash.kt" to FIXTURE_SOURCE.trimIndent(),
    )

    @Test
    fun `a colliding non-trailing default overload is refused with a located diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertEquals(1, out.kettleWarnings.size, "warnings were: ${out.kettleWarnings}")
        val warning = out.kettleWarnings.single()
        assertTrue("clash" in warning, "warning was: $warning")
        assertTrue("Clash.kt" in warning, "warning was: $warning")
        assertTrue(Regex("Clash\\.kt:\\d+").containsMatchIn(warning), "warning was: $warning")
        assertTrue(
            "[default argument; tracked as FIDELITY-01]" in warning,
            "warning was: $warning",
        )
        // A refused overload must never be emitted-then-skipped at runtime-backing time; it must never be
        // emitted at all.
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
    }
}
