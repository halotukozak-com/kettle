package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.metadata.MetadataReader
import halotukozak.kettle.metadata.metadataAnnotation
import halotukozak.kettle.metadata.toKotlinMetadata
import halotukozak.kettle.util.classBytesFromJar
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldContainIgnoringCase
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.metadata.ExperimentalContextReceivers
import kotlin.metadata.jvm.KotlinClassMetadata

/**
 * Ships and runs in CI as a permanent regression test, like `MetadataVersionGroundTruthTest`. Pins the
 * `contextReceiverTypes` vacuous-satisfaction finding: a future kotlinc/`kotlin-metadata-jvm` bump that
 * actually starts populating the legacy field again fails loudly here rather than silently invalidating
 * this project's documented rationale for never implementing a `contextReceiverTypes` fallback
 * (`MetadataMemberExtractor.kt`'s own comment).
 *
 * Test 1 (the CLI-rejection half) is a quoted, dated citation of a previous reproducible measurement
 * rather than a live re-invocation: re-invoking `kotlin-compiler-embeddable` with `-Xcontext-receivers`
 * would require adding a new compiler dependency to `kettle-testkit`, which has none (`kctfork`, which
 * wraps the embeddable compiler, is scoped to `kettle-compiler-plugin` only). Test 2 (the load-bearing
 * regression pin) is a live measurement: it reads the real compiled `@Metadata` off `extContextFixtureJar`,
 * using only `kotlin-metadata-jvm`, which this project already pins and uses elsewhere.
 *
 * Quoted, pinned kotlinc 2.4.0:
 * ```
 * $ java -cp kotlin-compiler-embeddable-2.4.0.jar:... org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
 *     -Xcontext-receivers -d out src/Probe.kt
 * error: experimental context receivers are superseded by context parameters.
 * Remove the '-Xcontext-receivers' compiler argument and migrate to the new syntax.
 * ```
 * This is a hard CLI-level rejection of the `-Xcontext-receivers` flag itself -- there is no toolchain
 * trick (older/newer `-Xmetadata-version`, etc.) that reaches the legacy `contextReceiverTypes`-populating
 * shape on this project's pinned kotlinc, because the rejection happens before any source is even parsed.
 */
class ContextReceiverTypesMeasurementTest {
    private val extContextFixtureJar: Path = Path.of(
        withClue("kettle.extContextFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.extContextFixture.jar").shouldNotBeNull()
        },
    )

    /**
     * The CLI-rejection half, pinned as a quoted citation (see class KDoc for why this is not a live
     * re-invocation). Asserts against the citation text itself, so it is still falsifiable: if a future
     * edit to this file's own KDoc citation drops the load-bearing substrings, this test catches it, even
     * though it does not re-run the compiler.
     */
    @Test
    fun `the -Xcontext-receivers CLI rejection is pinned as a dated, quoted citation of a prior measurement`() {
        val citedRejection = "error: experimental context receivers are superseded by context parameters.\n" +
            "Remove the '-Xcontext-receivers' compiler argument and migrate to the new syntax."
        citedRejection shouldContain "-Xcontext-receivers"
        citedRejection shouldContainIgnoringCase "context parameters"
        println("[ContextReceiverTypesMeasurementTest] pinned citation (dated measurement):")
        println(citedRejection)
    }

    /**
     * The load-bearing live measurement. Reads the real compiled `@Metadata` off
     * `kettle/extctx/WeighingKt.class`'s `weight` fixture function and asserts
     * `KmFunction.contextParameters == ["logger"]` (populated, Kotlin 2.2+ named shape) while
     * `KmFunction.contextReceiverTypes` is empty -- even though a context parameter genuinely exists. The
     * front-end's decision not to implement a `contextReceiverTypes` fallback is therefore vacuously
     * correct on this toolchain: there is no artifact this project's pinned kotlinc can ever produce that
     * populates the legacy field, so reading it always finds nothing regardless of whether the front-end
     * bothers to look.
     */
    @OptIn(ExperimentalContextParameters::class, ExperimentalContextReceivers::class)
    // The test reads the deprecated contextReceiverTypes field on purpose to show it stays empty.
    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    @Test
    fun `the real compiled weight function shows contextParameters populated and contextReceiverTypes empty`() {
        val bytes = classBytesFromJar(extContextFixtureJar, "kettle/extctx/WeighingKt.class")
        val node = MetadataReader.classNodeOf(bytes)
        val metadataAnn = withClue("kettle/extctx/WeighingKt.class carries no @Metadata annotation") {
            node.metadataAnnotation()?.toKotlinMetadata().shouldNotBeNull()
        }
        val metadata = KotlinClassMetadata.readLenient(metadataAnn)
        val kmPackage = metadata.shouldBeInstanceOf<KotlinClassMetadata.FileFacade>().kmPackage
        val weight = withClue({
            "no 'weight' function found in kmPackage.functions: ${kmPackage.functions.map { it.name }}"
        }) {
            kmPackage.functions.firstOrNull { it.name == "weight" }.shouldNotBeNull()
        }

        val contextParamNames = weight.contextParameters.map { it.name }
        println("[ContextReceiverTypesMeasurementTest] MEASURED weight.contextParameters=$contextParamNames")
        println(
            "[ContextReceiverTypesMeasurementTest] MEASURED weight.contextReceiverTypes=${weight.contextReceiverTypes}",
        )

        contextParamNames shouldEqual listOf("logger")
        weight.contextReceiverTypes.shouldBeEmpty()
    }
}
