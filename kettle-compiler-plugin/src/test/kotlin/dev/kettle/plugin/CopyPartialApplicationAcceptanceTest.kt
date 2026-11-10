package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A Kettle-emitted data class's `copy()` is callable with a PARTIAL argument list
 * (`p.copy(name = "bob")`); every omitted field keeps the RECEIVER's CURRENT value. The Scala consumer
 * round trips live in the `copypartial-*` plugin-derive fixture folders; this class keeps the
 * derive-only check that the fixture sources emit silently.
 *
 * Kettle synthesizes REAL, separate, reduced-arity `copy` overloads whose omitted arguments are read via
 * `ALOAD 0; GETFIELD this.<field>`. Where two candidate overloads erase to the same JVM descriptor
 * (`data class Point(val x: Int, val y: Int)`), the mapper's deterministic first-seen-wins rule keeps only
 * the trailing-suffix drop.
 */
class CopyPartialApplicationAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            data class Person(val name: String, val age: Int)

            data class Point(val x: Int, val y: Int)

            data class Trio(val a: String, val b: Int, val c: Boolean)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Copies.kt" to FIXTURE_SOURCE.trimIndent())

    @Test
    fun `no Kettle warning and no runtime-backing skip is produced for any of these fixtures`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "the silent collision rule must be genuinely silent; kettleWarnings: ${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "every synthesized copy overload must have real runtime backing; skipped: " +
                "${out.attribution.runtimeBacking.skipped}",
        )
    }
}
