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
 *  differently-versioned releases of the SAME artifact (`kotlin-reflect-2.3.20.jar` /
 *  `kotlin-reflect-2.1.21.jar` / `kotlin-reflect-1.8.21.jar`) group together while two DIFFERENT artifacts
 *  that merely share a prefix (`kotlin-stdlib-2.4.20.jar` / `kotlin-stdlib-jdk7-1.8.21.jar`) do not. */
private fun artifactKey(fileName: String): String {
    val withoutExt = fileName.removeSuffix(".jar")
    val match = Regex("^(.*?)-\\d.*$").matchEntire(withoutExt)
    return match?.groupValues?.get(1) ?: withoutExt
}

/** De-duplicates [paths] to one entry per [artifactKey], keeping the lexicographically highest file name
 *  (for every artifact actually observed across this wave's four sibling lists, a plain string comparison
 *  of the version suffix already orders highest-first: `2.3.20` > `2.1.21` > `1.8.21`, `23.0.0` > `13.0`). */
private fun dedupeByHighestVersion(paths: List<Path>): List<Path> = paths
    .distinct()
    .groupBy { artifactKey(it.fileName.toString()) }
    .map { (_, group) -> group.maxByOrNull { it.fileName.toString() }!! }

/**
 * Checks the four wave-1 headline jars together, something no single-library proof test can show on its
 * own: whether deriving all four into separate jars and loading them on ONE shared classpath ever makes
 * Scala 3 merge two pickled `$package` facades that each contribute the same top-level name to the same
 * package (Dotty's own "Toplevel definition ... is defined in ... and also in ..." package-merge limit),
 * or makes two of the jars ship the very same `.class`/`.tasty` entry path and silently shadow each other.
 * Flat class, no base class, its own small file-private jar-selection/entry-inspection helpers above.
 */
class JsonReflectiveLibrariesCollisionTest {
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
        val exposedFiles = filesFor("kettle.exposedCoreJvm.files")
        val exposedLib = selectHeadline(exposedFiles, "exposed-core-1.6.0.jar")
        val exposedSiblings = exposedFiles.filterNot { it == exposedLib }

        val kxJsonFiles = filesFor("kettle.kotlinxSerializationJsonJvm.files")
        val kxJsonLib = selectHeadline(kxJsonFiles, "kotlinx-serialization-json-jvm-1.11.0.jar")
        val kxJsonSiblings = kxJsonFiles.filterNot { it == kxJsonLib }

        val jacksonFiles = filesFor("kettle.jacksonModuleKotlinJvm.files")
        val jacksonLib = selectHeadline(jacksonFiles, "jackson-module-kotlin-2.22.4.jar")
        val jacksonSiblings = jacksonFiles.filterNot { it == jacksonLib }

        val moshiFiles = filesFor("kettle.moshiKotlinJvm.files")
        val moshiLib = selectHeadline(moshiFiles, "moshi-kotlin-1.15.2.jar")
        val moshiSiblings = moshiFiles.filterNot { it == moshiLib }

        val fixtureJar = Path.of(
            System.getProperty("kettle.reflectiveTargetFixture.jar")
                ?: error(
                    "kettle.reflectiveTargetFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
                ),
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

        // moshi-kotlin: already measured, in isolation, to make DerivedJarAssembler.assemble itself throw
        // IllegalStateException before it ever returns a report or a derived jar -- every one of this
        // jar's two classes is a plain class with no constructor property, companion, enum, or
        // default/operator member, so the whole-jar "at least one runtime-backing sidecar must exist"
        // guard aborts before any unit-level attribution happens. There is therefore no moshi-kotlin
        // derived jar this check could even put on a shared classpath; pinning the identical abort here
        // (rather than silently skipping moshi-kotlin out of this check) confirms the abort is still the
        // exact same whole-jar guard, not a new, namespace-collision-flavored failure mode.
        var moshiDerivedJar: Path? = null
        try {
            val d = DerivedJarAssembler.assemble(
                plainJar = moshiLib,
                classpath = moshiSiblings,
                workRoot = tmp.resolve("moshi-work"),
                outJar = tmp.resolve("moshi-kotlin-derived.jar"),
            )
            moshiDerivedJar = d.jar
        } catch (e: IllegalStateException) {
            println("JSON-WAVE-MOSHI-ABORT: ${e.message}")
            assertTrue(
                e.message?.contains("RuntimeBackingPass would silently no-op") == true,
                "expected the exact same pre-existing moshi-kotlin whole-jar guard abort; actual: ${e.message}",
            )
        }

        val derivedJars = listOfNotNull(exposedDerived.jar, kxJsonDerived.jar, jacksonDerived.jar, moshiDerivedJar)
        println("JSON-WAVE-DERIVED-JARS: $derivedJars")

        val entriesByJar = derivedJars.associateWith(::classAndTastyEntries)
        val duplicateEntries = entriesByJar.values
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("JSON-WAVE-DUPLICATE-ENTRIES: $duplicateEntries")

        val facadeDirsByJar = derivedJars.associateWith(::packageFacadeDirectories)
        val sharedFacadePackages = facadeDirsByJar.values
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("JSON-WAVE-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            $$"Scala packages receiving a $package facade from more than one jar: $$sharedFacadePackages",
        )

        // The union of every library's own resolved siblings, de-duplicated to one jar per artifact at its
        // highest version -- most concretely, three different kotlin-reflect releases (exposed-core pins
        // 2.3.20, jackson-module-kotlin pins 2.1.21, moshi-kotlin pins 1.8.21) collapse to the single
        // highest one. Any runtime failure traceable ONLY to this sibling-version choice (not to a
        // namespace collision between the four derived jars themselves) is a taxonomy-4 scope note, not a
        // collision finding -- recorded as such below, never silenced.
        val allSiblings = exposedSiblings + kxJsonSiblings + jacksonSiblings + moshiSiblings
        val unionSiblings = dedupeByHighestVersion(allSiblings)
        val chosenKotlinReflect = unionSiblings.singleOrNull { it.fileName.toString().startsWith("kotlin-reflect-") }
        println("JSON-WAVE-CHOSEN-KOTLIN-REFLECT: $chosenKotlinReflect")

        // One already-passing call per library whose own evidence shows at least one PASS, taken verbatim
        // (same call shape) from that library's own proof test -- exposed-core's QueryBuilder receiver
        // lambda, kotlinx-serialization-json's default-configured Json + ListSerializer(Int) round trip,
        // jackson-module-kotlin's jacksonObjectMapper() facade applying a Kotlin constructor default.
        // moshi-kotlin has no derived jar and no passing assertion (see the pinned whole-jar abort above),
        // so it does not participate in this combined object.
        //language=Scala
        val combinedSrc = """
            package kettle.consumer.jsonwave

            object ExposedCombinedProbe:
              def run: String =
                val qb = new org.jetbrains.exposed.v1.core.QueryBuilder(false)
                qb.invoke(b => { b.append("users.id"); kotlin.Unit.INSTANCE })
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

            object Combined:
              def run: String =
                ExposedCombinedProbe.run + "|" + KxJsonCombinedProbe.run + "|" + JacksonCombinedProbe.run
        """.trimIndent()

        val outDir = tmp.resolve("out")
        val combinedClasspath = listOf(exposedDerived.jar, kxJsonDerived.jar, jacksonDerived.jar) +
            unionSiblings + listOf(fixtureJar)
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            combinedClasspath,
        )
        println("[JsonReflectiveLibrariesCollisionTest] combined compile result.success=${result.success}")
        println("[JsonReflectiveLibrariesCollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        // "Toplevel definition" is Dotty's own exact wording for the package-merge collision this check
        // exists to catch (see kettle-toplevel-name-collisions): its absence from a successful compile is
        // this check's own positive result, not merely an assumption.
        assertTrue(
            !result.output.contains("Toplevel definition"),
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir, exposedDerived.jar, kxJsonDerived.jar, jacksonDerived.jar) +
                unionSiblings + listOf(fixtureJar),
            "kettle.consumer.jsonwave.Combined",
            "run",
        )
        println("JSON-WAVE-COMBINED-E2E: $value")
        assertEquals(
            "users.id" + "|" + "[1,2,3]" + "|" + "5",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
