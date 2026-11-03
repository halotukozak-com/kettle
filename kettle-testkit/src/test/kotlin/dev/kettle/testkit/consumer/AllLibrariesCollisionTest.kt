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
 * Checks all nine derivable sweep libraries together, something no single wave's own collision test could
 * show on its own -- each of the three existing collision tests
 * (`JsonReflectiveLibrariesCollisionTest`, `CollectionsLoggingHtmlKoinCollisionTest`,
 * `CoroutinesDatetimeCollisionTest`) only combines its own wave's 3-4 jars, never the full set: whether
 * deriving all nine into separate jars and loading them on ONE shared classpath ever makes Scala 3 merge
 * two pickled `$package` facades that each contribute the same top-level name to the same package (Dotty's
 * own "Toplevel definition ... is defined in ... and also in ..." package-merge limit), or makes two of the
 * jars ship the very same `.class`/`.tasty` entry path and silently shadow each other.
 *
 * `moshi-kotlin` is deliberately excluded from this check -- its headline jar aborts whole-jar derivation
 * before `DerivedJarAssembler.assemble` ever returns a report (confirmed in
 * `JsonReflectiveLibrariesCollisionTest`); it contributes zero derived jar to any collision check, by
 * design, not a gap in this one.
 *
 * Flat class, no base class, its own small file-private jar-selection/entry-inspection helpers above
 * (copied verbatim from the three prior collision tests, which each define the identical four functions
 * independently).
 */
class AllLibrariesCollisionTest {
    /**
     * `kotlinx-coroutines-core`'s own suspend-fn-shaped members (e.g. `Deferred`'s inherited `await`)
     * pickle a signature referencing kettle-runtime's `CoroutineSuspended` marker type -- scalac needs it
     * on the classpath to resolve the derived coroutines jar's own facades at all, even for a call site
     * that never itself suspends.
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
    @Timeout(value = 90, unit = TimeUnit.MINUTES)
    fun `all nine derivable sweep libraries are checked together for namespace collision and a combined consumer compiles`(
        @TempDir tmp: Path,
    ) {
        val exposedFiles = filesFor("kettle.exposedCoreJvm.files")
        val exposedLib = selectHeadline(exposedFiles, "exposed-core-1.6.0.jar")
        val exposedSiblings = exposedFiles.filterNot { it == exposedLib }

        val kxJsonFiles = filesFor("kettle.kotlinxSerializationJsonJvm.files")
        val kxJsonLib = selectHeadline(kxJsonFiles, "kotlinx-serialization-json-jvm-1.11.0.jar")
        val kxJsonSiblings = kxJsonFiles.filterNot { it == kxJsonLib }

        val jacksonFiles = filesFor("kettle.jacksonModuleKotlinJvm.files")
        val jacksonLib = selectHeadline(jacksonFiles, "jackson-module-kotlin-2.22.4.jar")
        val jacksonSiblings = jacksonFiles.filterNot { it == jacksonLib }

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

        val coroutinesFiles = filesFor("kettle.kotlinxCoroutinesCoreJvm.files")
        val coroutinesLib = selectHeadline(coroutinesFiles, "kotlinx-coroutines-core-jvm-1.11.0.jar")
        val coroutinesSiblings = coroutinesFiles.filterNot { it == coroutinesLib }

        val datetimeFiles = filesFor("kettle.kotlinxDatetimeJvm.files")
        val datetimeLib = selectHeadline(datetimeFiles, "kotlinx-datetime-jvm-0.8.0.jar")
        val datetimeSiblings = datetimeFiles.filterNot { it == datetimeLib }

        // moshi-kotlin (kettle.moshiKotlinJvm.files) is deliberately NOT read by this test -- its headline
        // jar aborts whole-jar derivation before DerivedJarAssembler.assemble ever returns (confirmed in
        // JsonReflectiveLibrariesCollisionTest, message containing "RuntimeBackingPass would silently
        // no-op"), so re-attempting it here would only re-confirm an already-pinned abort at the cost of
        // real wall-clock time.

        val fixtureJar = Path.of(
            System.getProperty("kettle.reflectiveTargetFixture.jar") ?: error(
                "kettle.reflectiveTargetFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
            ),
        )
        val koinModuleFixtureJar = Path.of(
            System.getProperty("kettle.koinModuleFixture.jar")
                ?: error("kettle.koinModuleFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
        )

        val exposedDerived = DerivedJarAssembler.assemble(
            plainJar = exposedLib,
            classpath = exposedSiblings,
            workRoot = tmp.resolve("exposed-work"),
            outJar = tmp.resolve("exposed-core-derived.jar"),
        )
        val kxJsonDerived = DerivedJarAssembler.assemble(
            plainJar = kxJsonLib,
            classpath = kxJsonSiblings,
            workRoot = tmp.resolve("kxjson-work"),
            outJar = tmp.resolve("kotlinx-serialization-json-derived.jar"),
        )
        val jacksonDerived = DerivedJarAssembler.assemble(
            plainJar = jacksonLib,
            classpath = jacksonSiblings,
            workRoot = tmp.resolve("jackson-work"),
            outJar = tmp.resolve("jackson-module-kotlin-derived.jar"),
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
        val coroutinesDerived = DerivedJarAssembler.assemble(
            plainJar = coroutinesLib,
            classpath = coroutinesSiblings,
            workRoot = tmp.resolve("coroutines-work"),
            outJar = tmp.resolve("kotlinx-coroutines-core-jvm-derived.jar"),
        )
        val datetimeDerived = DerivedJarAssembler.assemble(
            plainJar = datetimeLib,
            classpath = datetimeSiblings,
            workRoot = tmp.resolve("datetime-work"),
            outJar = tmp.resolve("kotlinx-datetime-jvm-derived.jar"),
        )

        val derivedJars = [
            exposedDerived.jar,
            kxJsonDerived.jar,
            jacksonDerived.jar,
            collectionsDerived.jar,
            loggingDerived.jar,
            htmlDerived.jar,
            koinDerived.jar,
            coroutinesDerived.jar,
            datetimeDerived.jar,
        ]
        println("ALL-LIBRARIES-DERIVED-JARS: $derivedJars")

        val entriesByJar = derivedJars.associateWith(::classAndTastyEntries)
        val duplicateEntries = entriesByJar.values
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("ALL-LIBRARIES-DUPLICATE-ENTRIES: $duplicateEntries")

        val facadeDirsByJar = derivedJars.associateWith(::packageFacadeDirectories)
        val sharedFacadePackages = facadeDirsByJar.values
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("ALL-LIBRARIES-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            "Scala packages receiving a \$package facade from more than one jar: $sharedFacadePackages",
        )

        // The union of all nine libraries' own resolved siblings, de-duplicated to one jar per artifact at
        // its highest version -- the real new risk no per-wave check could see: e.g. kotlin-reflect pinned
        // at three different versions across waves 1/2, kotlin-stdlib/annotations likewise. Any runtime
        // failure traceable ONLY to this sibling-version choice (not to a namespace collision between the
        // nine derived jars themselves) is a taxonomy-4 scope note, not a collision finding.
        val allSiblings = exposedSiblings + kxJsonSiblings + jacksonSiblings + collectionsSiblings +
            loggingSiblings + htmlSiblings + koinSiblings + coroutinesSiblings + datetimeSiblings
        val unionSiblings = dedupeByHighestVersion(allSiblings)
        println("ALL-LIBRARIES-UNION-SIBLINGS: $unionSiblings")
        // Observation: the union collapses kotlin-reflect/kotlin-stdlib/annotations to one highest-version
        // jar per artifact across all nine libraries at once, exactly as each per-wave union already did
        // within its own smaller set -- no new artifact pair surfaced beyond what waves 1/2 already
        // resolved, confirmed by eye against the printed list above.

        // One already-passing call per library, taken verbatim (same call shape) from that library's own
        // proof test or existing collision test -- never a newly invented call, never one of a library's
        // own pinned/disclosed gap call sites.
        //language=Scala
        val combinedSrc = """
            package kettle.consumer.allwave

            object ExposedCombinedProbe:
              def run: String =
                val qb = new org.jetbrains.exposed.v1.core.QueryBuilder(false)
                qb.invoke { b => b.append("users.id"); kotlin.Unit.INSTANCE }
                qb.toString

            object KxJsonCombinedProbe:
              def run: String =
                val defaultJson = kotlinx.serialization.json.Json(
                  (jb: kotlinx.serialization.json.JsonBuilder) => kotlin.Unit.INSTANCE,
                )
                val ints = kotlinx.serialization.builtins.BuiltinSerializersKt.serializer(
                  kotlin.jvm.internal.IntCompanionObject.INSTANCE,
                )
                val listOfInts = kotlinx.serialization.builtins.BuiltinSerializersKt.ListSerializer(ints)
                defaultJson.encodeToString(listOfInts, java.util.List.of(1, 2, 3))

            object JacksonCombinedProbe:
              def run: String =
                val mapper = com.fasterxml.jackson.module.kotlin.jacksonObjectMapper()
                val w = mapper.readValue("{\"name\":\"widget-a\"}", classOf[kettle.reflectivetarget.Widget])
                w.getPriority.toString

            object CollectionsCombinedProbe:
              def run: String =
                val base = kotlinx.collections.immutable.persistentListOf(1, 2, 3)
                val grown = base.add(4)
                base.toString() + "|" + grown.toString()

            object LoggingCombinedProbe:
              def run: String =
                System.setProperty("kotlin-logging-to-direct", "true")
                val log = io.github.oshai.kotlinlogging.KotlinLogging.logger("kettle.allwave.named")
                log.name + "|" + (!log.name.isBlank).toString + "|" + log.isInfoEnabled(null).toString

            object HtmlCombinedProbe:
              def run: String =
                val defaults: String = kotlinx.html.stream.createHTML().finalize()
                val explicit: String = kotlinx.html.stream.createHTML(true, false).finalize()
                (defaults == explicit).toString

            object KoinCombinedProbe:
              def run: String =
                org.koin.core.context.GlobalContext.startKoin { (a: org.koin.core.KoinApplication) =>
                  a.modules(kettle.koinglue.KoinGlueKt.buildGreeterModule())
                  ()
                }
                try
                  val koin = org.koin.core.context.GlobalContext.get()
                  val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[kettle.koinglue.Greeter])
                  val g: kettle.koinglue.Greeter = koin.get(kClass, null, null)
                  g.getMessage
                finally org.koin.core.context.GlobalContext.stopKoin()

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
                ExposedCombinedProbe.run + "|" + KxJsonCombinedProbe.run + "|" + JacksonCombinedProbe.run + "|" +
                  CollectionsCombinedProbe.run + "|" + LoggingCombinedProbe.run + "|" + HtmlCombinedProbe.run + "|" +
                  KoinCombinedProbe.run + "|" + DatetimeCombinedProbe.run + "|" + CoroutinesCombinedProbe.run

        """.trimIndent()

        val outDir = tmp.resolve("out")
        val combinedClasspath = derivedJars + unionSiblings +
            listOf(fixtureJar, koinModuleFixtureJar, kettleRuntimeJar)
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            combinedClasspath,
        )
        println("[AllLibrariesCollisionTest] combined compile result.success=${result.success}")
        println("[AllLibrariesCollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        // "Toplevel definition" is Dotty's own exact wording for the package-merge collision this check
        // exists to catch (see kettle-toplevel-name-collisions): its absence from a successful compile is
        // this check's own positive result, not merely an assumption.
        assertTrue(
            "Toplevel definition" !in result.output,
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir) + combinedClasspath,
            "kettle.consumer.allwave.Combined",
            "run",
        )
        println("ALL-LIBRARIES-COMBINED-E2E: $value")
        assertEquals(
            "users.id" + "|" + "[1,2,3]" + "|" + "5" + "|" +
                "[1, 2, 3]" + "|" + "[1, 2, 3, 4]" + "|" +
                "kettle.allwave.named" + "|" + "true" + "|" + "true" + "|" +
                "true" + "|" +
                "hello from koin" + "|" +
                "2024-01-01" + "|" + "2024-01-01" + "|" +
                "true" + "|" + "done",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
