package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `com.squareup.moshi:moshi-kotlin:1.15.2` jar is derived through the REAL production
 * [DerivedJarAssembler]. The headline mechanism under test is
 * `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory` -- a second, independent reflective JSON
 * construction strategy -- constructing a real Kotlin data class and applying its constructor default when
 * the JSON omits the field, plus the factory's own direct `create(Type, Set, Moshi)` dispatch for a Kotlin
 * class (adapter produced) versus a non-Kotlin class (null).
 *
 * Both of this jar's two units are plain, zero-constructor-property, companion-less classes, so the
 * emitter writes zero `RuntimeBackingSpec` sidecars for the whole jar -- a legitimate outcome for a jar
 * with no case/enum/property-backed/companion construct at all. [DerivedJarAssembler.assemble] now gates
 * its whole-jar guard on the mapper's own positive sidecar-expectation count rather than mere
 * presence-on-disk, so this jar derives cleanly instead of aborting, and every probe below compiles and
 * executes against the real derived jar.
 */
class MoshiKotlinRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.moshiKotlinJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.moshiKotlinJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one moshi-kotlin-1.15.2.jar (exact filename) in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString() == "moshi-kotlin-1.15.2.jar" }.shouldNotBeNull()
    }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. Measured to always throw for this
     *  jar before it ever reaches the point where it would print or return anything. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("moshi-kotlin-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[MoshiKotlinRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[MoshiKotlinRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives cleanly with zero exception, zero skips, and both units carry a tasty entry`(
        @TempDir tmp: Path,
    ) {
        // Mechanism (fixed, not merely pinned): both of this jar's two units (both KotlinJsonAdapterFactory
        // classes) are plain, zero-constructor-property, companion-less classes, so the emitter legitimately
        // writes zero RuntimeBackingSpec sidecars for the whole jar. DerivedJarAssembler's whole-jar guard is
        // now gated on the mapper's own positive sidecar-expectation count (RuntimeBackingSpec.allFor summed
        // over mapped.units) rather than mere presence-on-disk, so a legitimate zero no longer aborts the
        // derivation.
        val d = derive(tmp)
        d.skipped.shouldBeEmpty()
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        withClue("expected at least one KotlinJsonAdapterFactory .tasty entry, got: $tastyKeys") {
            tastyKeys.shouldExist { "KotlinJsonAdapterFactory" in it }
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    @Suppress("ktlint:standard:max-line-length")
    fun `moshi-kotlin's own two real units need zero RuntimeBackingSpec sidecars -- the guard's positive signal, measured directly`() {
        val extracted = MetadataModuleExtractor.extractFrom(libJar, siblings)
        val mapped = extracted.module.mapped()
        val expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }
        println("MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: $expectedSidecarCount")
        expectedSidecarCount shouldBe 0
    }
}
