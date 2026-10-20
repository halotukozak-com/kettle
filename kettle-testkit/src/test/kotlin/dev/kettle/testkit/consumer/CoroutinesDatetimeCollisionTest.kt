package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Every real `.class`/`.tasty` entry inside [jar] (excluding `META-INF/`) -- the file-identity shape two
 * jars on the same classpath would shadow each other over if either carried the same entry path.
 */
private fun classAndTastyEntries(jar: Path): List<String> = ZipFile(jar.toFile()).use { zip ->
    zip.entries().asSequence()
        .filter {
            !it.isDirectory && !it.name.startsWith("META-INF/") &&
                (it.name.endsWith(".class") || it.name.endsWith(".tasty"))
        }
        .map { it.name }
        .toList()
}

/**
 * The set of Scala packages (as `.tasty` directory paths) that receive a `$package` facade from [jar] --
 * the shape Scala 3 refuses to merge when two jars each pickle their OWN `$package` facade contributing a
 * top-level name to the SAME package (Dotty's "Toplevel definition ... is defined in ... and also in
 * ..." error), independent of whether the two facades' own member names happen to collide.
 */
private fun packageFacadeDirectories(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
    zip.entries().asSequence()
        .filter { !it.isDirectory && it.name.endsWith($$"$package.tasty") }
        .map { it.name.substringBeforeLast('/', missingDelimiterValue = "") }
        .toSet()
}

/** The artifact identity of a jar file name, with its trailing `-<version>.jar` suffix stripped, so two
 *  differently-versioned releases of the SAME artifact group together while two DIFFERENT artifacts that
 *  merely share a prefix do not. */
private fun artifactKey(fileName: String): String {
    val withoutExt = fileName.removeSuffix(".jar")
    val match = Regex("^(.*?)-\\d.*$").matchEntire(withoutExt)
    return match?.groupValues?.get(1) ?: withoutExt
}

/** De-duplicates [paths] to one entry per [artifactKey], keeping the lexicographically highest file name. */
private fun dedupeByHighestVersion(paths: List<Path>): List<Path> = paths
    .distinct()
    .groupBy { artifactKey(it.fileName.toString()) }
    .map { (_, group) -> group.maxByOrNull { it.fileName.toString() }!! }

/**
 * Checks this wave's two headline jars together, something no single-library proof test can show on its
 * own: whether deriving both into separate jars and loading them on ONE shared classpath ever makes
 * Scala 3 merge two pickled `$package` facades that each contribute the same top-level name to the same
 * package (Dotty's own "Toplevel definition ... is defined in ... and also in ..." package-merge limit),
 * or makes the two jars ship the very same `.class`/`.tasty` entry path and silently shadow each other.
 * Both headline jars are derived independently, inside this module, via [DerivedJarAssembler.assemble]
 * directly -- the same way every other collision test in this file's sibling files derives its own jars --
 * rather than reaching across to `kettle-coroutines-runtime`'s own separate, module-internal derivation of
 * the same coroutines artifact. The two derivations are independent and both legitimate. Flat class, no
 * base class, its own small file-private jar-selection/entry-inspection helpers above.
 */
class CoroutinesDatetimeCollisionTest {
    /**
     * `kotlinx-coroutines-core`'s own suspend-fn-shaped members (e.g. `Deferred`'s inherited `await`)
     * pickle a signature referencing kettle-runtime's `CoroutineSuspended` marker type -- scalac needs it
     * on the classpath to resolve the derived coroutines jar's own facades at all, even for a call site
     * that never itself suspends (the same mechanism `ArrowConsumerProofTest.kettleRuntimeJar` already
     * names for an unrelated library).
     */
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("dev.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private fun filesFor(systemProperty: String): List<Path> = (
        System.getProperty(systemProperty)
            ?: error("$systemProperty is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private fun selectHeadline(files: List<Path>, exactFileName: String): Path =
        files.singleOrNull { it.fileName.toString() == exactFileName }
            ?: error("expected exactly one $exactFileName in the resolved file list: $files")

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `the two wave-3 derived jars are checked together for namespace collision and a combined consumer compiles`(
        @TempDir tmp: Path,
    ) {
        val datetimeFiles = filesFor("kettle.kotlinxDatetimeJvm.files")
        val datetimeLib = selectHeadline(datetimeFiles, "kotlinx-datetime-jvm-0.8.0.jar")
        val datetimeSiblings = datetimeFiles.filterNot { it == datetimeLib }

        val coroutinesFiles = filesFor("kettle.kotlinxCoroutinesCoreJvm.files")
        val coroutinesLib = selectHeadline(coroutinesFiles, "kotlinx-coroutines-core-jvm-1.11.0.jar")
        val coroutinesSiblings = coroutinesFiles.filterNot { it == coroutinesLib }

        val datetimeDerived = DerivedJarAssembler.assemble(
            plainJar = datetimeLib,
            classpath = datetimeSiblings,
            workRoot = tmp.resolve("datetime-work"),
            outJar = tmp.resolve("kotlinx-datetime-jvm-derived.jar"),
        )
        val coroutinesDerived = DerivedJarAssembler.assemble(
            plainJar = coroutinesLib,
            classpath = coroutinesSiblings,
            workRoot = tmp.resolve("coroutines-work"),
            outJar = tmp.resolve("kotlinx-coroutines-core-jvm-derived.jar"),
        )

        val derivedJars = listOf(datetimeDerived.jar, coroutinesDerived.jar)
        println("WAVE3-DERIVED-JARS: $derivedJars")

        val entriesByJar = derivedJars.associateWith(::classAndTastyEntries)
        val duplicateEntries = entriesByJar.values.flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE3-DUPLICATE-ENTRIES: $duplicateEntries")

        val facadeDirsByJar = derivedJars.associateWith(::packageFacadeDirectories)
        val sharedFacadePackages = facadeDirsByJar.values.flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE3-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            "Scala packages receiving a \$package facade from more than one jar: $sharedFacadePackages",
        )

        // The union of both libraries' own resolved siblings, de-duplicated to one jar per artifact at its
        // highest version. Any runtime failure traceable ONLY to this sibling-version choice (not to a
        // namespace collision between the two derived jars themselves) is a taxonomy-4 scope note, not a
        // collision finding -- recorded as such below, never silenced.
        val allSiblings = datetimeSiblings + coroutinesSiblings
        val unionSiblings = dedupeByHighestVersion(allSiblings)
        println("WAVE3-UNION-SIBLINGS: $unionSiblings")

        // One already-passing call per library, taken verbatim (same call shape) from that library's own
        // proof test: the datetime half from KotlinxDatetimeConsumerProofTest's own Method 5 LocalDate
        // common+jvm round trip (the simplest confirmed PASS, no javap-measured-private-member nuance
        // needed); the coroutines half from CoroutineTypesTest's own Deferred/"done" round trip,
        // reproduced here as a plain JVM call directly against the derived coroutines jar -- NOT through
        // kettle-coroutines-runtime's own suspend/Flow bridge machinery, which lives in a different module.
        //language=Scala
        val combinedSrc = """
            package kettle.consumer.wave3

            object DatetimeCombinedProbe:
              def run: String =
                val common = kotlinx.datetime.LocalDate(2024, 1, 1)
                val jvm = kotlinx.datetime.LocalDate(2024, java.time.Month.JANUARY, 1)
                common.toString + "|" + jvm.toString

            object CoroutinesCombinedProbe:
              def run: String =
                val d = kotlinx.coroutines.CompletableDeferredKt.CompletableDeferred("done")
                d.isCompleted.toString + "|" + d.getCompleted()

            object Combined:
              def run: String =
                DatetimeCombinedProbe.run + "|" + CoroutinesCombinedProbe.run
        """.trimIndent()

        val outDir = tmp.resolve("out")
        val combinedClasspath = derivedJars + unionSiblings + listOf(kettleRuntimeJar)
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            combinedClasspath,
        )
        println("[CoroutinesDatetimeCollisionTest] combined compile result.success=${result.success}")
        println("[CoroutinesDatetimeCollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        // "Toplevel definition" is Dotty's own exact wording for the package-merge collision this check
        // exists to catch (see kettle-toplevel-name-collisions): its absence from a successful compile is
        // this check's own positive result, not merely an assumption.
        assertTrue(
            !result.output.contains("Toplevel definition"),
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir) + combinedClasspath,
            "kettle.consumer.wave3.Combined",
            "run",
        )
        println("WAVE3-COMBINED-E2E: $value")
        assertEquals(
            "2024-01-01" + "|" + "2024-01-01" + "|" +
                "true" + "|" + "done",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
