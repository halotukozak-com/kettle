package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Real library 1/3: the real, unmodified `org.jetbrains.kotlinx:atomicfu-jvm:0.33.0` jar is derived
 * through the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under
 * `-Werror`, and executed on a real JVM. Exercises `actual class` (`AtomicInt`/`AtomicLong`/
 * `AtomicBoolean`/`AtomicRef`), `actual fun` (`atomic(...)`), `actual var` (`value`), two monomorphic
 * `actual typealias` declarations (`locks.ReentrantLock`, `locks.SynchronizedObject`) and a member of the
 * dotted `AtomicFU.common.kt` facade (`atomicArrayOfNulls`) -- the dotted-facade fix is a
 * direct dependency of this derivation succeeding at all.
 *
 * `atomicfu-jvm:0.33.0` no longer has a generic platform-class `actual typealias` (`AtomicRef<T>` is today
 * a genuine standalone class, not an alias to `java.util.concurrent.atomic.AtomicReference<T>`) -- this
 * proof deliberately does not claim to exercise the generic-alias-preservation mechanism; see the
 * evidence file's own "honest scope" note.
 */
class AtomicfuRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.atomicfuJvm.files")
            ?: error("kettle.atomicfuJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString().startsWith("atomicfu-jvm") }
        ?: error("expected exactly one atomicfu-jvm-*.jar in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("atomicfu-jvm-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[AtomicfuRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[AtomicfuRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[AtomicfuRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[AtomicfuRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[AtomicfuRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[AtomicfuRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("[AtomicfuRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[AtomicfuRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives with every targeted actual declaration present`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        for (key in [
            $$"kotlinx/atomicfu/AtomicFU$package.tasty",
            $$"kotlinx/atomicfu/AtomicFU_common$package.tasty",
            $$"kotlinx/atomicfu/locks/Synchronized$package.tasty",
        ]) {
            tastyKeys shouldContain key
        }

        val forbidden = [
            "AtomicInt",
            "AtomicLong",
            "AtomicBoolean",
            "AtomicRef",
            "atomic",
            "atomicArrayOfNulls",
            "ReentrantLock",
            "SynchronizedObject",
        ]
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KMP-06-ATOMICFU-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KMP-06-ATOMICFU-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        // The forbidden-term check is scoped to each entry's OWN declaration name (the thing actually
        // skipped/unsupported), not the whole free-text message -- a skip about an unrelated member (e.g.
        // `loop`) legitimately mentions `AtomicInt` as one of ITS OWN parameter types without `AtomicInt`
        // itself being the skipped declaration.
        for (term in forbidden) {
            withClue("a skip entry's own declaration is named '$term'") {
                d.skipped.filter { declarationMemberNameOf(it).equals(term, ignoreCase = false) }.shouldBeEmpty()
            }
            withClue("an unsupported entry's own declaration is named '$term'") {
                mapperUnsupportedText
                    .filter { declarationMemberNameOf(it).equals(term, ignoreCase = false) }
                    .shouldBeEmpty()
            }
        }
    }
}
