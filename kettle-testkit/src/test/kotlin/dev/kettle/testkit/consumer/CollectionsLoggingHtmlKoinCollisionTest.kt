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
    zip
        .entries()
        .asSequence()
        .filter {
            !it.isDirectory && !it.name.startsWith("META-INF/") &&
                (it.name.endsWith(".class") || it.name.endsWith(".tasty"))
        }.map { it.name }
        .toList()
}

/**
 * The set of Scala packages (as `.tasty` directory paths) that receive a `$package` facade from [jar] --
 * the shape Scala 3 refuses to merge when two jars each pickle their OWN `$package` facade contributing a
 * top-level name to the SAME package (Dotty's "Toplevel definition ... is defined in ... and also in
 * ..." error), independent of whether the two facades' own member names happen to collide.
 */
private fun packageFacadeDirectories(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
    zip
        .entries()
        .asSequence()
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
 * Checks this wave's four headline jars together, something no single-library proof test can show on its
 * own: whether deriving all four into separate jars and loading them on ONE shared classpath ever makes
 * Scala 3 merge two pickled `$package` facades that each contribute the same top-level name to the same
 * package (Dotty's own "Toplevel definition ... is defined in ... and also in ..." package-merge limit),
 * or makes two of the jars ship the very same `.class`/`.tasty` entry path and silently shadow each other.
 * Flat class, no base class, its own small file-private jar-selection/entry-inspection helpers above.
 */
class CollectionsLoggingHtmlKoinCollisionTest {
    private fun filesFor(systemProperty: String): List<Path> = (
        System.getProperty(systemProperty)
            ?: error("$systemProperty is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private fun selectHeadline(files: List<Path>, exactFileName: String): Path =
        files.singleOrNull { it.fileName.toString() == exactFileName }
            ?: error("expected exactly one $exactFileName in the resolved file list: $files")

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `the four derived jars are checked together for namespace collision and a combined consumer compiles`(
        @TempDir tmp: Path,
    ) {
        val collectionsFiles = filesFor("kettle.kotlinxCollectionsImmutableJvm.files")
        val collectionsLib = selectHeadline(collectionsFiles, "kotlinx-collections-immutable-jvm-0.5.2.jar")
        val collectionsSiblings = collectionsFiles.filterNot { it == collectionsLib }

        val loggingFiles = filesFor("kettle.kotlinLoggingJvm.files")
        val loggingLib = selectHeadline(loggingFiles, "kotlin-logging-jvm-8.0.4.jar")
        val loggingSiblings = loggingFiles.filterNot { it == loggingLib }

        val htmlFiles = filesFor("kettle.kotlinxHtmlJvm.files")
        val htmlLib = selectHeadline(htmlFiles, "kotlinx-html-jvm-0.12.0.jar")
        val htmlSiblings = htmlFiles.filterNot { it == htmlLib }

        val koinFiles = filesFor("kettle.koinCoreJvm.files")
        val koinLib = selectHeadline(koinFiles, "koin-core-jvm-4.2.2.jar")
        val koinSiblings = koinFiles.filterNot { it == koinLib }

        val koinModuleFixtureJar = Path.of(
            System.getProperty("kettle.koinModuleFixture.jar")
                ?: error("kettle.koinModuleFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
        )

        val collectionsDerived = DerivedJarAssembler.assemble(
            plainJar = collectionsLib,
            classpath = collectionsSiblings,
            workRoot = tmp.resolve("collections-work"),
            outJar = tmp.resolve("kotlinx-collections-immutable-derived.jar"),
        )
        val loggingDerived = DerivedJarAssembler.assemble(
            plainJar = loggingLib,
            classpath = loggingSiblings,
            workRoot = tmp.resolve("logging-work"),
            outJar = tmp.resolve("kotlin-logging-derived.jar"),
        )
        val htmlDerived = DerivedJarAssembler.assemble(
            plainJar = htmlLib,
            classpath = htmlSiblings,
            workRoot = tmp.resolve("html-work"),
            outJar = tmp.resolve("kotlinx-html-derived.jar"),
        )
        // koinModuleFixtureJar is a classpath-only sibling for the Scala consumer's own fixture-built
        // Module -- never passed as plainJar, never derived.
        val koinDerived = DerivedJarAssembler.assemble(
            plainJar = koinLib,
            classpath = koinSiblings,
            workRoot = tmp.resolve("koin-work"),
            outJar = tmp.resolve("koin-core-derived.jar"),
        )

        val derivedJars = listOf(collectionsDerived.jar, loggingDerived.jar, htmlDerived.jar, koinDerived.jar)
        println("WAVE2-DERIVED-JARS: $derivedJars")

        val entriesByJar = derivedJars.associateWith(::classAndTastyEntries)
        val duplicateEntries = entriesByJar.values
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE2-DUPLICATE-ENTRIES: $duplicateEntries")

        val facadeDirsByJar = derivedJars.associateWith(::packageFacadeDirectories)
        val sharedFacadePackages = facadeDirsByJar.values
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE2-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            $$"Scala packages receiving a $package facade from more than one jar: $$sharedFacadePackages",
        )

        // The union of every library's own resolved siblings, de-duplicated to one jar per artifact at its
        // highest version. Any runtime failure traceable ONLY to this sibling-version choice (not to a
        // namespace collision between the four derived jars themselves) is a taxonomy-4 scope note, not a
        // collision finding -- recorded as such below, never silenced.
        val allSiblings = collectionsSiblings + loggingSiblings + htmlSiblings + koinSiblings
        val unionSiblings = dedupeByHighestVersion(allSiblings)
        println("WAVE2-UNION-SIBLINGS: $unionSiblings")

        // One already-passing call per library whose own evidence shows at least one PASS, taken verbatim
        // (same call shape) from that library's own proof test -- kotlinx-collections-immutable's
        // persistentListOf vararg + PersistentList's own immutable add, kotlin-logging's
        // KotlinLogging.logger(String) name resolution via the library's own documented no-backend
        // fallback property, kotlinx-html's createHTML() Boolean-default equality via TagConsumer.finalize,
        // and koin-core's non-reified GlobalContext.startKoin/Koin.get(KClass,...) default-binding
        // retrieval through the fixture-built Module (never one of koin-core's seven pinned reified
        // refusals).
        //language=Scala
        val combinedSrc = """
            package kettle.consumer.wave2

            object CollectionsCombinedProbe:
              def run: String =
                val base = kotlinx.collections.immutable.persistentListOf(1, 2, 3)
                val grown = base.add(4)
                base.toString() + "|" + grown.toString()

            object LoggingCombinedProbe:
              def run: String =
                System.setProperty("kotlin-logging-to-direct", "true")
                val log = io.github.oshai.kotlinlogging.KotlinLogging.logger("kettle.wave2.named")
                log.name + "|" + (!log.name.isBlank).toString + "|" + log.isInfoEnabled(null).toString

            object HtmlCombinedProbe:
              def run: String =
                val defaults: String = kotlinx.html.stream.createHTML().finalize()
                val explicit: String = kotlinx.html.stream.createHTML(true, false).finalize()
                (defaults == explicit).toString

            object KoinCombinedProbe:
              def run: String =
                org.koin.core.context.GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
                  a.modules(kettle.koinglue.KoinGlueKt.buildGreeterModule())
                  ()
                })
                try
                  val koin = org.koin.core.context.GlobalContext.get()
                  val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[kettle.koinglue.Greeter])
                  val g: kettle.koinglue.Greeter = koin.get(kClass, null, null)
                  g.getMessage
                finally
                  org.koin.core.context.GlobalContext.stopKoin()

            object Combined:
              def run: String =
                CollectionsCombinedProbe.run + "|" + LoggingCombinedProbe.run + "|" +
                  HtmlCombinedProbe.run + "|" + KoinCombinedProbe.run
        """.trimIndent()

        val outDir = tmp.resolve("out")
        val combinedClasspath = derivedJars + unionSiblings + listOf(koinModuleFixtureJar)
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            combinedClasspath,
        )
        println("[CollectionsLoggingHtmlKoinCollisionTest] combined compile result.success=${result.success}")
        println("[CollectionsLoggingHtmlKoinCollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        // "Toplevel definition" is Dotty's own exact wording for the package-merge collision this check
        // exists to catch (see kettle-toplevel-name-collisions): its absence from a successful compile is
        // this check's own positive result, not merely an assumption.
        assertTrue(
            !result.output.contains("Toplevel definition"),
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir) + derivedJars + unionSiblings + listOf(koinModuleFixtureJar),
            "kettle.consumer.wave2.Combined",
            "run",
        )
        println("WAVE2-COMBINED-E2E: $value")
        assertEquals(
            "[1, 2, 3]" + "|" + "[1, 2, 3, 4]" + "|" +
                "kettle.wave2.named" + "|" + "true" + "|" + "true" + "|" +
                "true" + "|" +
                "hello from koin",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
