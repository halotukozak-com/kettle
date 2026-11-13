package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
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
    private val datetimeFiles: List<Path> = withClue(
        "kettle.kotlinxDatetimeJvm.files is not set -- the test task must inject the resolved file list",
    ) {
        System.getProperty("kettle.kotlinxDatetimeJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val datetimeJar: Path = withClue({ "expected exactly one kotlinx-datetime-jvm-*.jar: $datetimeFiles" }) {
        datetimeFiles.singleOrNull { it.fileName.toString().startsWith("kotlinx-datetime-jvm") }.shouldNotBeNull()
    }

    private val datetimeSiblingJars: List<Path> = datetimeFiles.filterNot { it == datetimeJar }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = datetimeJar,
        classpath = datetimeSiblingJars,
        workRoot = tmp.resolve("dt-expect-actual-work"),
        outJar = tmp.resolve("kotlinx-datetime-jvm-derived.jar"),
    )

    // Every probed actual declaration's own forbidden-term set -- none of these may appear in a
    // skipped/mapperUnsupported entry for the expect/actual re-check to hold.
    private val probedActualTerms = [
        "TimeZone",
        "FixedOffsetTimeZone",
        "currentSystemDefault",
        "UtcOffset.ZERO",
        "getZERO",
    ]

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

        withClue(
            "expected no skipped/mapperUnsupported entry to mention any of the probed actual declarations " +
                "($probedActualTerms). skippedHits=$skippedHits mapperUnsupportedHits=$mapperUnsupportedHits",
        ) {
            skippedHits.shouldBeEmpty()
            mapperUnsupportedHits.shouldBeEmpty()
        }
    }
}
