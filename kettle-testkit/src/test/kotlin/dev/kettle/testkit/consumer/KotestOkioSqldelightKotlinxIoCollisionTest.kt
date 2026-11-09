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

/** The artifact identity of a jar file name, with its trailing `-<version>.jar` suffix stripped. */
private fun artifactKey(fileName: String): String {
    val withoutExt = fileName.removeSuffix(".jar")
    val match = Regex("^(.*?)-\\d.*$").matchEntire(withoutExt)
    return match?.groupValues?.get(1) ?: withoutExt
}

/** De-duplicates [paths] to one entry per [artifactKey], keeping the lexicographically highest file name. */
private fun dedupeByHighestVersion(paths: List<Path>): List<Path> = paths
    .distinct()
    .groupBy { artifactKey(it.fileName.toString()) }
    .map { [_, group] -> group.maxByOrNull { it.fileName.toString() }!! }

/**
 * Checks the headline jars of Kotest assertions, Okio, SQLDelight runtime and kotlinx-io together, something
 * no single-library proof test can show on its own: whether deriving all four into separate jars and loading
 * them on ONE shared classpath makes Scala 3 merge two pickled `$package` facades that each contribute the
 * same top-level name to one package (Dotty's "Toplevel definition ... is defined in ... and also in ..."
 * package-merge limit), or makes two jars ship the very same `.class`/`.tasty` entry path and shadow each
 * other.
 *
 * Scope: only these four libraries are combined here. A broader check that adds the libraries of the
 * neighbouring sweep wave is a separate, later job and is deliberately not attempted by this class.
 */
class KotestOkioSqldelightKotlinxIoCollisionTest {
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
        val kotestFiles = filesFor("kettle.kotestAssertionsCoreJvm.files")
        val kotestLib = selectHeadline(kotestFiles, "kotest-assertions-core-jvm-6.2.6.jar")
        val kotestSiblings = kotestFiles.filterNot { it == kotestLib }

        val okioFiles = filesFor("kettle.okioJvm.files")
        val okioLib = selectHeadline(okioFiles, "okio-jvm-3.18.2.jar")
        val okioSiblings = okioFiles.filterNot { it == okioLib }

        val sqldelightFiles = filesFor("kettle.sqldelightRuntimeJvm.files")
        val sqldelightLib = selectHeadline(sqldelightFiles, "runtime-jvm-2.4.1.jar")
        val sqldelightSiblings = sqldelightFiles.filterNot { it == sqldelightLib }

        val kotlinxIoFiles = filesFor("kettle.kotlinxIoCoreJvm.files")
        val kotlinxIoLib = selectHeadline(kotlinxIoFiles, "kotlinx-io-core-jvm-0.9.2.jar")
        val kotlinxIoSiblings = kotlinxIoFiles.filterNot { it == kotlinxIoLib }

        val kotestDerived = DerivedJarAssembler.assemble(
            plainJar = kotestLib,
            classpath = kotestSiblings,
            workRoot = tmp.resolve("kotest-work"),
            outJar = tmp.resolve("kotest-derived.jar"),
        )
        val okioDerived = DerivedJarAssembler.assemble(
            plainJar = okioLib,
            classpath = okioSiblings,
            workRoot = tmp.resolve("okio-work"),
            outJar = tmp.resolve("okio-derived.jar"),
        )
        val sqldelightDerived = DerivedJarAssembler.assemble(
            plainJar = sqldelightLib,
            classpath = sqldelightSiblings,
            workRoot = tmp.resolve("sqldelight-work"),
            outJar = tmp.resolve("sqldelight-derived.jar"),
        )
        val kotlinxIoDerived = DerivedJarAssembler.assemble(
            plainJar = kotlinxIoLib,
            classpath = kotlinxIoSiblings,
            workRoot = tmp.resolve("kotlinx-io-work"),
            outJar = tmp.resolve("kotlinx-io-derived.jar"),
        )

        val derivedJars = [kotestDerived.jar, okioDerived.jar, sqldelightDerived.jar, kotlinxIoDerived.jar]
        println("WAVE2IO-DERIVED-JARS: $derivedJars")

        val duplicateEntries = derivedJars.map(::classAndTastyEntries)
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE2IO-DUPLICATE-ENTRIES: $duplicateEntries")

        val sharedFacadePackages = derivedJars.map(::packageFacadeDirectories)
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE2IO-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            $$"Scala packages receiving a $package facade from more than one jar: $$sharedFacadePackages",
        )

        // The union of every library's own siblings, de-duplicated to one jar per artifact at its highest
        // version. A runtime failure traceable only to this sibling-version choice would be a
        // transitive-dependency scope note, not a namespace collision between the derived jars.
        val unionSiblings = dedupeByHighestVersion(
            kotestSiblings + okioSiblings + sqldelightSiblings + kotlinxIoSiblings,
        )
        println("WAVE2IO-UNION-SIBLINGS: $unionSiblings")

        // One already-passing call per library, taken from that library's own proof test. SQLDelight uses
        // the EnumColumnAdapter round-trip, never the interface-stub direction.
        //language=Scala
        val combinedSrc = """
            package kettle.consumer.wave2io

            enum Suit extends java.lang.Enum[Suit]:
              case Hearts, Spades

            object KotestCombinedProbe:
              def run: String =
                import io.kotest.matchers.*
                import io.kotest.matchers.string.*
                val base = "alpha"
                val r1 = base.shouldBe("alpha")
                val r2 = base.shouldContain("lph")
                r1 + "," + r2

            object OkioCombinedProbe:
              def run: String =
                val b = new okio.Buffer()
                b.writeUtf8("hello")
                val size = b.size
                val text = b.readUtf8()
                size.toString + "," + text

            object SqldelightCombinedProbe:
              def run: String =
                val adapter = new app.cash.sqldelight.EnumColumnAdapter[Suit](Array(Suit.Hearts, Suit.Spades))
                val encoded = adapter.encode(Suit.Hearts)
                val decoded = adapter.decode("Spades")
                encoded + "," + decoded.name()

            object KotlinxIoCombinedProbe:
              def run: String =
                val buf = kotlinx.io.Buffer()
                buf.writeByte(65)
                val b = buf.readByte()
                val empty = buf.exhausted()
                b.toInt.toString + "," + empty.toString

            object Combined:
              def run: String =
                KotestCombinedProbe.run + "|" + OkioCombinedProbe.run + "|" +
                  SqldelightCombinedProbe.run + "|" + KotlinxIoCombinedProbe.run
        """.trimIndent()

        val outDir = tmp.resolve("out")
        val combinedClasspath = derivedJars + unionSiblings
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            combinedClasspath,
        )
        println("[KotestOkioSqldelightKotlinxIoCollisionTest] combined compile result.success=${result.success}")
        println("[KotestOkioSqldelightKotlinxIoCollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        // "Toplevel definition" is Dotty's own wording for the package-merge collision this check exists to
        // catch; its absence from a successful compile is the positive result.
        assertTrue(
            "Toplevel definition" !in result.output,
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir) + derivedJars + unionSiblings,
            "kettle.consumer.wave2io.Combined",
            "run",
        )
        println("WAVE2IO-COMBINED-E2E: $value")
        assertEquals(
            "alpha,alpha|5,hello|Hearts,Spades|65,true",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
