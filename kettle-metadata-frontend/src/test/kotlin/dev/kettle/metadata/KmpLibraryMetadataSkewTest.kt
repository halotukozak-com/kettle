package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.File
import java.util.zip.ZipFile
import kotlin.metadata.jvm.JvmMetadataVersion
import kotlin.metadata.jvm.KotlinClassMetadata

/**
 * Version-skew pre-flight: measures Kettle's own, unmodified [MetadataReader.readMetadataLenient] against
 * every `@kotlin.Metadata`-bearing class in the CURRENT published `-jvm` jars of three real KMP libraries
 * (atomicfu, kotlinx-serialization-core, ktor-client-core), resolved by Gradle coordinate.
 *
 * Scope is the lenient-read mechanism only. This does NOT run the metadata extractor, the mapper or scalac
 * over these jars -- full end-to-end consumption of these libraries is a later phase's job.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KmpLibraryMetadataSkewTest {
    private data class JarSpec(val label: String, val prefix: String, val groupId: String)

    private data class JarSummary(
        val label: String,
        val coordinate: String,
        val classCount: Int,
        val withMetadataCount: Int,
        val lenientOkCount: Int,
        val lenientNullClasses: List<String>,
        val mvDistinct: List<List<Int>>,
        val mvMax: List<Int>,
        val aboveCeilingCount: Int,
        val usableClassSample: String?,
    )

    private val jarSpecs = listOf(
        JarSpec("ATOMICFU", "atomicfu-jvm-", "org.jetbrains.kotlinx"),
        JarSpec("SERIALIZATION", "kotlinx-serialization-core-jvm-", "org.jetbrains.kotlinx"),
        JarSpec("KTOR", "ktor-client-core-jvm-", "io.ktor"),
    )

    private val ceiling: List<Int>
        get() = JvmMetadataVersion.LATEST_STABLE_SUPPORTED.let { listOf(it.major, it.minor, it.patch) }

    private lateinit var summaries: Map<String, JarSummary>
    private var atomicfuMetadataEntry: Pair<String, ByteArray>? = null

    private fun labels(): List<String> = jarSpecs.map { it.label }

    private fun compareMv(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    @BeforeAll
    fun measure() {
        val property = System.getProperty("kettle.kmpVersionSkewProbe.jars")
            ?: error(
                "system property kettle.kmpVersionSkewProbe.jars is not set -- " +
                    "see kettle-metadata-frontend/build.gradle.kts",
            )
        val jarFiles = property.split(File.pathSeparator).map(::File)
        val jarsByLabel = jarSpecs.associate { spec ->
            val jar = jarFiles.firstOrNull { it.name.startsWith(spec.prefix) }
                ?: error(
                    "no jar matching prefix '${spec.prefix}' found among " +
                        "kettle.kmpVersionSkewProbe.jars=$property",
                )
            spec.label to jar
        }
        summaries = jarSpecs.associate { spec -> spec.label to summarize(spec, jarsByLabel.getValue(spec.label)) }
    }

    private fun summarize(spec: JarSpec, jar: File): JarSummary {
        val version = jar.name.removePrefix(spec.prefix).removeSuffix(".jar")
        val coordinate = "${spec.groupId}:${spec.prefix.removeSuffix("-")}:$version"
        var classCount = 0
        var withMetadata = 0
        val lenientNullClasses = mutableListOf<String>()
        val mvSet = sortedSetOf(Comparator(::compareMv))
        var mvMax = listOf(0, 0, 0)
        var aboveCeiling = 0
        var usableSample: String? = null
        ZipFile(jar).use { zip ->
            zip.entries().asSequence()
                .filter { it.name.endsWith(".class") && !it.name.startsWith("META-INF/") }
                .forEach { entry ->
                    classCount++
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    val node = MetadataReader.classNodeOf(bytes)
                    if (node.metadataAnnotation() != null) {
                        withMetadata++
                        val mv = node.metadataVersion()
                        if (mv != null) {
                            mvSet.add(mv)
                            if (compareMv(mv, mvMax) > 0) mvMax = mv
                            if (compareMv(mv, ceiling) > 0) aboveCeiling++
                        }
                        val metadata = MetadataReader.readMetadataLenient(node)
                        if (metadata == null) {
                            lenientNullClasses.add(node.name)
                        } else if (usableSample == null && metadata is KotlinClassMetadata.Class) {
                            val kmClass = metadata.kmClass
                            if (kmClass.name.isNotBlank() &&
                                (kmClass.functions.isNotEmpty() ||
                                    kmClass.properties.isNotEmpty() ||
                                    kmClass.constructors.isNotEmpty())
                            ) {
                                usableSample = node.name
                            }
                        }
                        if (spec.label == "ATOMICFU" && atomicfuMetadataEntry == null) {
                            atomicfuMetadataEntry = node.name to bytes
                        }
                    }
                }
        }
        return JarSummary(
            label = spec.label,
            coordinate = coordinate,
            classCount = classCount,
            withMetadataCount = withMetadata,
            lenientOkCount = withMetadata - lenientNullClasses.size,
            lenientNullClasses = lenientNullClasses,
            mvDistinct = mvSet.toList(),
            mvMax = mvMax,
            aboveCeilingCount = aboveCeiling,
            usableClassSample = usableSample,
        )
    }

    @ParameterizedTest
    @MethodSource("labels")
    fun `every jar carries at least one @Metadata-bearing class`(label: String) {
        val summary = summaries.getValue(label)
        assertTrue(
            summary.withMetadataCount > 0,
            "expected $label (${summary.coordinate}) to carry at least one @Metadata class, " +
                "observed ${summary.classCount} total classes",
        )
    }

    @ParameterizedTest
    @MethodSource("labels")
    fun `every @Metadata-bearing class yields a non-null lenient read, or exactly the pinned measured null set`(
        label: String,
    ) {
        val summary = summaries.getValue(label)
        val expectedNulls = PINNED_LENIENT_NULL_CLASSES[label].orEmpty()
        assertEquals(
            expectedNulls.sorted(),
            summary.lenientNullClasses.sorted(),
            "measured null-read set for $label (${summary.coordinate}) diverged from the pinned expectation " +
                "-- re-measure before loosening this assertion",
        )
    }

    @ParameterizedTest
    @MethodSource("labels")
    fun `at least one class per jar reconstructs a usable KotlinClassMetadata-Class model`(label: String) {
        val summary = summaries.getValue(label)
        assertNotNull(
            summary.usableClassSample,
            "expected at least one class in $label (${summary.coordinate}) to reconstruct a named class with " +
                "a non-empty function, property or constructor",
        )
    }

    @Test
    fun `stripping @Metadata from a real atomicfu class proves the harness distinguishes a metadata-bearing class from one without`() {
        val (entryName, bytes) = atomicfuMetadataEntry
            ?: error("no @Metadata-bearing class observed in the atomicfu jar during measurement")
        assertNotNull(
            MetadataReader.read(bytes).metadata,
            "expected $entryName's unstripped bytes to read non-null metadata",
        )
        val stripped = stripMetadata(bytes)
        assertNull(
            MetadataReader.read(stripped).metadata,
            "expected $entryName's stripped bytes to read null metadata",
        )
    }

    @Test
    fun `reports the measured skew per jar as machine-readable SKEW lines`() {
        // A leading blank line keeps every SKEW- line on its own line in the JUnit XML system-out: without
        // it, the first print lands glued to the <![CDATA[ opening tag on the same line.
        println()
        jarSpecs.forEach { spec ->
            val s = summaries.getValue(spec.label)
            println("SKEW-${spec.label}-COORDINATE: ${s.coordinate}")
            println("SKEW-${spec.label}-CLASSES: ${s.classCount}")
            println("SKEW-${spec.label}-WITH-METADATA: ${s.withMetadataCount}")
            println("SKEW-${spec.label}-LENIENT-OK: ${s.lenientOkCount}")
            println("SKEW-${spec.label}-LENIENT-NULL: ${s.lenientNullClasses.size}")
            println("SKEW-${spec.label}-MV-DISTINCT: ${s.mvDistinct.joinToString(";")}")
            println("SKEW-${spec.label}-MV-MAX: ${s.mvMax}")
            println("SKEW-${spec.label}-ABOVE-CEILING: ${s.aboveCeilingCount}")
            println("SKEW-${spec.label}-USABLE-CLASS-SAMPLE: ${s.usableClassSample}")
        }
        println("SKEW-READER-CEILING: $ceiling")
        val (entryName, bytes) = atomicfuMetadataEntry
            ?: error("no @Metadata-bearing class observed in the atomicfu jar during measurement")
        val distinguishes = MetadataReader.read(bytes).metadata != null &&
            MetadataReader.read(stripMetadata(bytes)).metadata == null
        println("SKEW-STRIP-CONTROL-DISTINGUISHES: $distinguishes ($entryName)")
    }

    companion object {
        /**
         * The EXACT, measured set of @Metadata-bearing classes (by internal name) for which
         * [MetadataReader.readMetadataLenient] returns `null`, per jar label. Pinned from a real run against
         * the coordinates resolved in `build.gradle.kts` -- see `evidence/70-02-metadata-skew-preflight.txt`
         * `## Findings`. Empty here means the real run found zero such classes in every jar; widen only if a
         * re-measurement finds a new one, never to silently tolerate an unexplained regression.
         */
        private val PINNED_LENIENT_NULL_CLASSES: Map<String, List<String>> = emptyMap()
    }
}
