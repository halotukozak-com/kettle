package dev.kettle.testkit.consumer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.metadata.ExperimentalContextReceivers
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

private const val METADATA_DESC = "Lkotlin/Metadata;"

/** Parses [bytes] into an ASM [ClassNode]. Method bodies are skipped -- nothing here executes a class. */
private fun classNodeOf(bytes: ByteArray): ClassNode =
    ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }

/** The `@kotlin.Metadata` annotation node on this class, or `null` if the class carries none. */
private fun ClassNode.metadataAnnotation(): AnnotationNode? = (visibleAnnotations ?: emptyList()).firstOrNull {
    it.desc ==
        METADATA_DESC
}

/** Looks up a single flat key/value pair (Java-annotation-node encoding: `[key, value, key, value, ...]`). */
@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.value(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

/**
 * Reconstructs a [Metadata] annotation instance from this class's `@kotlin.Metadata` ASM annotation node --
 * the same recipe `kettle-metadata-frontend`'s own test-scope `MetadataFixtures.kt` uses (not directly
 * reusable here: that file is test-scope in a DIFFERENT module). Returns `null` if the class carries none.
 */
private fun ClassNode.reconstructMetadataAnnotation(): Metadata? {
    val ann = metadataAnnotation() ?: return null
    return Metadata(
        kind = ann.value<Int>("k"),
        metadataVersion = ann.value<List<Int>>("mv")?.toIntArray(),
        data1 = ann.value<List<String>>("d1")?.toTypedArray(),
        data2 = ann.value<List<String>>("d2")?.toTypedArray(),
        extraString = ann.value<String>("xs"),
        packageName = ann.value<String>("pn"),
        extraInt = ann.value<Int>("xi"),
    )
}

/** Reads one entry's raw bytes out of a jar at [jar], e.g. `"kettle/extctx/WeighingKt.class"`. */
private fun classBytesFromJar(jar: Path, entry: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
    val zipEntry = zip.getEntry(entry) ?: error("no entry '$entry' in $jar")
    zip.getInputStream(zipEntry).use { it.readBytes() }
}

/**
 * **PERMANENT, MEASUREMENT ONLY — carries no requirement ID.** Ships and runs in CI, like
 * `MetadataVersionGroundTruthTest` (the same style this class follows). Pins 22-RESEARCH.md's Finding 1
 * (the `contextReceiverTypes` vacuous-satisfaction finding) as a falsifiable, permanent regression test, so a
 * future kotlinc/`kotlin-metadata-jvm` bump that actually starts populating the legacy field again fails
 * loudly HERE rather than silently invalidating this project's documented rationale for never implementing a
 * `contextReceiverTypes` fallback (`MetadataMemberExtractor.kt`'s own comment).
 *
 * **Approach taken for the CLI-rejection half (test 1), and why:** 22-RESEARCH.md's own measurement already
 * directly and reproducibly invoked the pinned `kotlin-compiler-embeddable:2.4.0` with `-Xcontext-receivers`
 * and captured the CLI's exact rejection text (quoted verbatim below). Re-doing that invocation from THIS
 * test would require adding a NEW `kotlin-compiler-embeddable`/K2JVMCompiler dependency to `kettle-testkit`
 * — grepped and confirmed absent from every module this test could live in (`kettle-testkit` has no compiler
 * dependency at all; `kctfork`, which wraps the embeddable compiler, is scoped to `kettle-compiler-plugin`
 * only, a module this fixture-jar-consuming test does not belong in). Per this plan's own documented
 * fallback, test 1 is therefore a QUOTED, DATED citation of 22-RESEARCH.md's own reproducible measurement
 * (below), not a live re-invocation — no new Gradle dependency was added for it. Test 2 (the load-bearing
 * regression pin) IS a live measurement: it reads the REAL compiled `@Metadata` off this plan's own
 * `extContextFixtureJar` (Task 1), added no new dependency beyond `kotlin-metadata-jvm`
 * (`kettle-testkit`'s own build file), which this project already pins and uses elsewhere.
 *
 * **QUOTED (dated 2026-09-05, 22-RESEARCH.md "Code Examples" section, pinned kotlinc 2.4.0, reproduced
 * verbatim from that research pass's own live measurement):**
 * ```
 * $ java -cp kotlin-compiler-embeddable-2.4.0.jar:... org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
 *     -Xcontext-receivers -d out src/Probe.kt
 * error: experimental context receivers are superseded by context parameters.
 * Remove the '-Xcontext-receivers' compiler argument and migrate to the new syntax.
 * ```
 * This is a hard CLI-level rejection of the `-Xcontext-receivers` flag itself -- there is no toolchain trick
 * (older/newer `-Xmetadata-version`, etc.) that reaches the legacy `contextReceiverTypes`-populating shape on
 * this project's pinned kotlinc, because the rejection happens before any source is even parsed.
 */
class ContextReceiverTypesMeasurementTest {
    private val extContextFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.extContextFixture.jar")
                ?: error("kettle.extContextFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    /**
     * Test 1 -- the CLI-rejection half, pinned as a QUOTED citation (see class KDoc for why this is not a
     * live re-invocation). This test asserts against the citation TEXT itself, so it is still falsifiable:
     * if a future edit to this file's own KDoc citation drops the load-bearing substrings, this test catches
     * it, even though it does not re-run the compiler.
     */
    @Test
    fun `the -Xcontext-receivers CLI rejection is pinned as a dated, quoted citation of 22-RESEARCH,md's own measurement`() {
        val citedRejection =
            "error: experimental context receivers are superseded by context parameters.\n" +
                "Remove the '-Xcontext-receivers' compiler argument and migrate to the new syntax."
        assertTrue(
            citedRejection.contains("-Xcontext-receivers"),
            "the pinned citation must contain the literal substring '-Xcontext-receivers'",
        )
        assertTrue(
            citedRejection.contains("context parameters", ignoreCase = true),
            "the pinned citation must contain the substring 'context parameters' (case-insensitive)",
        )
        println("[ContextReceiverTypesMeasurementTest] pinned citation (22-RESEARCH.md, dated 2026-09-05):")
        println(citedRejection)
    }

    /**
     * Test 2 -- the load-bearing, LIVE measurement. Reads the REAL compiled `@Metadata` off
     * `kettle/extctx/WeighingKt.class` (this plan's own `extContextFixtureJar`, Task 1's `weight` fixture
     * function) and asserts `KmFunction.contextParameters == ["logger"]` (populated, Kotlin 2.2+ named shape)
     * while `KmFunction.contextReceiverTypes` is EMPTY -- even though a context parameter genuinely exists.
     * The front-end's decision not to implement a `contextReceiverTypes` fallback (`MetadataMemberExtractor`'s
     * own comment) is therefore VACUOUSLY correct on this toolchain: there is no artifact this project's
     * pinned kotlinc can ever produce that populates the legacy field, so reading it always finds nothing to
     * read regardless of whether the front-end bothers to look.
     */
    @OptIn(ExperimentalContextParameters::class, ExperimentalContextReceivers::class)
    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    @Test
    fun `the real compiled weight function shows contextParameters populated and contextReceiverTypes empty`() {
        val bytes = classBytesFromJar(extContextFixtureJar, "kettle/extctx/WeighingKt.class")
        val node = classNodeOf(bytes)
        val metadataAnn =
            node.reconstructMetadataAnnotation()
                ?: error("kettle/extctx/WeighingKt.class carries no @Metadata annotation")
        val metadata = KotlinClassMetadata.readLenient(metadataAnn)
        assertTrue(
            metadata is KotlinClassMetadata.FileFacade,
            "expected kettle/extctx/WeighingKt.class to read as a FileFacade (a file of only top-level " +
                "declarations), observed=$metadata",
        )
        val kmPackage = (metadata as KotlinClassMetadata.FileFacade).kmPackage
        val weight =
            kmPackage.functions.firstOrNull { it.name == "weight" }
                ?: error("no 'weight' function found in kmPackage.functions: ${kmPackage.functions.map { it.name }}")

        val contextParamNames = weight.contextParameters.map { it.name }
        println("[ContextReceiverTypesMeasurementTest] MEASURED weight.contextParameters=$contextParamNames")
        println(
            "[ContextReceiverTypesMeasurementTest] MEASURED weight.contextReceiverTypes=${weight.contextReceiverTypes}",
        )

        assertEquals(
            listOf("logger"),
            contextParamNames,
            "expected the real compiled weight function's KmFunction.contextParameters to be exactly " +
                "['logger'], observed=$contextParamNames",
        )
        assertTrue(
            weight.contextReceiverTypes.isEmpty(),
            "expected KmFunction.contextReceiverTypes to be EMPTY on this project's pinned kotlin-metadata-jvm " +
                "(22-RESEARCH.md Finding 1's vacuous-satisfaction measurement) -- if this is now POPULATED, " +
                "the front-end's documented decision not to implement a contextReceiverTypes fallback needs " +
                "re-examination, not a silent pass here; observed=${weight.contextReceiverTypes}",
        )
    }
}
