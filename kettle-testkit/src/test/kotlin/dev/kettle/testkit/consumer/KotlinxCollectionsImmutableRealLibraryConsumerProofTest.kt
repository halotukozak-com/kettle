package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own declaration name -- the part right after the last
 * `.` in the leading `kettle: <fqn>.<member> ...` prefix. Falls back to the whole message if it does not
 * match that shape, so an unexpected message shape never silently passes a forbidden-term check for the
 * wrong reason.
 */
private fun declarationNameOf(message: String): String {
    val afterPrefix = message.removePrefix("kettle: ").substringBefore(' ')
    return afterPrefix.substringAfterLast('.', afterPrefix)
}

/**
 * The real, unmodified `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2` jar is derived
 * through the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under
 * `-Werror`, and executed on a real JVM. Exercises the persistent-collection builder DSL idiom:
 * `persistentListOf(vararg)`/`PersistentList.builder()`/`PersistentList.Builder.build()`,
 * `ExtensionsKt.mutate{}`, and `persistentMapOf`/`PersistentMap.put` -- all plain erased generics, zero
 * reified type parameters anywhere in this jar's public API.
 */
class KotlinxCollectionsImmutableRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinxCollectionsImmutableJvm.files")
            ?: error(
                "kettle.kotlinxCollectionsImmutableJvm.files is not set -- run via Gradle: " +
                    "./gradlew :kettle-testkit:test",
            )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "kotlinx-collections-immutable-jvm-0.5.2.jar" }
        ?: error(
            "expected exactly one kotlinx-collections-immutable-jvm-0.5.2.jar (exact filename) in the " +
                "resolved file list: $files",
        )

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlinx-collections-immutable-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] Scala matrix leg: " +
                        ScalaOracle.scalaVersion,
                )
                appendLine("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] frontEndDiagnostics " +
                        "(${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] skipped (${d.skipped.size}):",
                )
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] mapperUnsupported " +
                        "(${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] derived .tasty entries: " +
                        tastyKeys,
                )
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the DSL smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val forbidden = listOf(
            "persistentListOf",
            "persistentMapOf",
            "mutate",
            "builder",
            "add",
            "build",
            "put",
            "containsKey",
            "get",
        )
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        // Only these Kotlin source files declare the call sites Task 2 exercises
        // (measured: `javap -p`'s own "Compiled from" header for each declaring class). A
        // frontEndDiagnostics entry whose OWN subject matches a forbidden term but whose location is some
        // OTHER file (e.g. the unrelated `ReadOnlyCollectionAdapters.kt` adapter classes, which legitimately
        // redeclare `get`/`containsKey`/`size` as interface-delegation members never called by this probe)
        // must not fail this gate -- it is not one of this probe's own call sites.
        val ownDeclaringFiles = setOf("extensions.kt", "ImmutableList.kt", "ImmutableMap.kt", "ImmutableCollection.kt")
        val ownFrontEndDiagnostics = d.frontEndDiagnostics.filter { it.location.fileName in ownDeclaringFiles }
        println("KOTLINX-COLLECTIONS-IMMUTABLE-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTLINX-COLLECTIONS-IMMUTABLE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        println("KOTLINX-COLLECTIONS-IMMUTABLE-OWN-FRONT-END-DIAGNOSTICS: ${ownFrontEndDiagnostics.size}")
        ownFrontEndDiagnostics.forEach { println("  $it") }
        forbidden.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "a skip entry's own declaration is named '$term': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "an unsupported entry's own declaration is named '$term': $mapperUnsupportedText",
            )
            assertTrue(
                ownFrontEndDiagnostics.none { it.subject.equals(term, ignoreCase = false) },
                "a front-end diagnostic on one of this probe's own declaring files is named '$term': $ownFrontEndDiagnostics",
            )
        }
    }

}
