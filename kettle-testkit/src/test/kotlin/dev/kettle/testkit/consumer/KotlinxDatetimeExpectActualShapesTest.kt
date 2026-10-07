package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * SC4 re-check (not a new fix): [KotlinxDatetimeConsumerProofTest] already exercises `kotlinx-datetime-jvm`'s
 * `actual` surface incidentally, through its multifile-facade/default-bridge story. This class names each
 * call by the specific `actual` declaration kind it routes through -- `actual class`, `actual companion
 * object`, `actual val`, `actual fun`, `actual override equals` -- so the already-true fact that this real,
 * published jar's expect/actual shapes derive and execute correctly is made explicit, per this project's own
 * `kettle-honest-requirement-reframing` discipline. The one declared target this class does NOT reach is the
 * library's public single-arg `actual constructor(offset: UtcOffset)` -- see the second test method's own
 * KDoc for the measured, pre-existing, non-expect/actual-specific reason.
 */
class KotlinxDatetimeExpectActualShapesTest {
    private val datetimeFiles: List<Path> = (
        System.getProperty("kettle.kotlinxDatetimeJvm.files")
            ?: error(
                "kettle.kotlinxDatetimeJvm.files is not set -- the test task must inject the resolved file list",
            )
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val datetimeJar: Path =
        datetimeFiles.singleOrNull { it.fileName.toString().startsWith("kotlinx-datetime-jvm") }
            ?: error("expected exactly one kotlinx-datetime-jvm-*.jar: $datetimeFiles")

    private val datetimeSiblingJars: List<Path> = datetimeFiles.filterNot { it == datetimeJar }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = datetimeJar,
        classpath = datetimeSiblingJars,
        workRoot = tmp.resolve("dt-expect-actual-work"),
        outJar = tmp.resolve("kotlinx-datetime-jvm-derived.jar"),
    )

    // Every probed actual declaration's own forbidden-term set -- none of these may appear in a
    // skipped/mapperUnsupported entry for the expect/actual re-check to hold.
    private val probedActualTerms = listOf(
        "TimeZone",
        "FixedOffsetTimeZone",
        "currentSystemDefault",
        "UtcOffset.ZERO",
        "getZERO",
    )

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives every probed actual declaration`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val skippedHits = d.skipped.filter { line -> probedActualTerms.any { term -> line.contains(term) } }
        val mapperUnsupportedHits = d.mapperUnsupported.filter { u ->
            probedActualTerms.any { term -> u.render().contains(term) }
        }

        println("KMP-06-DATETIME-SKIPPED: ${skippedHits.size}")
        skippedHits.forEach { println("  $it") }
        println("KMP-06-DATETIME-UNSUPPORTED: ${mapperUnsupportedHits.size}")
        mapperUnsupportedHits.forEach { println("  ${it.render()}") }

        assertFalse(
            skippedHits.isNotEmpty() || mapperUnsupportedHits.isNotEmpty(),
            "expected no skipped/mapperUnsupported entry to mention any of the probed actual declarations " +
                "($probedActualTerms). skippedHits=$skippedHits mapperUnsupportedHits=$mapperUnsupportedHits",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `actual class, companion, val, fun and equals are callable by name on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        // Routes through: actual companion object + actual val UTC; actual fun of; actual fun
        // currentSystemDefault; actual val id/totalSeconds; actual override equals (twice: true and false).
        //
        // No `new FixedOffsetTimeZone` call here: measured (not predicted by this plan) that ANY use of a
        // `UtcOffset`-typed value -- not just the top-level factory call this plan's own `<important_context>`
        // already named, but even the `.offset` property's own return type or a constructor argument --
        // independently hits the same already-known, general, cross-facade "Toplevel definition UtcOffset is
        // defined in ... and also in ..." collision (identical shape to `LocalDateTime`'s), because
        // `UtcOffset.kt`/`UtcOffsetJvm.kt` each declare their own top-level factory function sharing that same
        // simple name under one shared package. `totalSeconds`'s own deprecated Int-returning convenience
        // property sidesteps this (never names or returns `UtcOffset`), so the rest of this class's real
        // `actual` surface stays provable; see the evidence file's own Masked-gap summary for the full,
        // honest scope note.
        val src = """
            package kettle.consumer.datetimeka

            object DatetimeExpectActualProbe {
              def run(): String = {
                val utc: kotlinx.datetime.FixedOffsetTimeZone = kotlinx.datetime.TimeZone.UTC
                val waw = kotlinx.datetime.TimeZone.of("Europe/Warsaw")
                val sys = kotlinx.datetime.TimeZone.currentSystemDefault()
                utc.totalSeconds.toString + "|" + waw.id + "|" + (utc == kotlinx.datetime.TimeZone.UTC) + "|" + (utc == waw) + "|" + sys.id.nonEmpty
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-datetime-expect-actual")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DatetimeExpectActualProbe.scala" to src),
            outDir,
            listOf(d.jar) + datetimeSiblingJars,
        )

        assertEquals(
            true,
            result.success,
            "expected the datetime expect/actual probe to compile -Werror. errorCount=${result.errorCount}\n\n${result.output}",
        )

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
            outDir,
            "kettle.consumer.datetimeka.DatetimeExpectActualProbe",
            "run",
        )
        println("KMP-06-DATETIME-E2E: $value")

        assertEquals("0|Europe/Warsaw|true|false|true", value)
    }
}
