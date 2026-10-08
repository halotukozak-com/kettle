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
 * `.` in the leading `kettle: <fqn>.<member> ...` prefix (e.g. `"kettle: a/b/C$package$.foo expected ..."`
 * -> `"foo"`). Falls back to the whole message if it does not match that shape, so an unexpected message
 * shape never silently passes a forbidden-term check for the wrong reason.
 */
private fun declarationNameOf(message: String): String {
    val afterPrefix = message.removePrefix("kettle: ").substringBefore(' ')
    return afterPrefix.substringAfterLast('.', afterPrefix)
}

/**
 * KMP-06, real library 1/3: the real, unmodified `org.jetbrains.kotlinx:atomicfu-jvm:0.33.0` jar is derived
 * through the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under
 * `-Werror`, and executed on a real JVM. Exercises `actual class` (`AtomicInt`/`AtomicLong`/
 * `AtomicBoolean`/`AtomicRef`), `actual fun` (`atomic(...)`), `actual var` (`value`), two monomorphic
 * `actual typealias` declarations (`locks.ReentrantLock`, `locks.SynchronizedObject`) and a member of the
 * dotted `AtomicFU.common.kt` facade (`atomicArrayOfNulls`) -- the dotted-facade fix 72-02 landed is a
 * direct dependency of this derivation succeeding at all.
 *
 * `atomicfu-jvm:0.33.0` no longer has a generic platform-class `actual typealias` (`AtomicRef<T>` is today
 * a genuine standalone class, not an alias to `java.util.concurrent.atomic.AtomicReference<T>`) -- this
 * proof deliberately does not claim to exercise KMP-05's generic-alias-preservation mechanism; see the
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
        listOf(
            "kotlinx/atomicfu/AtomicFU\$package.tasty",
            "kotlinx/atomicfu/AtomicFU_common\$package.tasty",
            "kotlinx/atomicfu/locks/Synchronized\$package.tasty",
        ).forEach { key ->
            assertTrue(key in tastyKeys, "expected $key among the derived .tasty entries; actual: $tastyKeys")
        }

        val forbidden = listOf(
            "AtomicInt",
            "AtomicLong",
            "AtomicBoolean",
            "AtomicRef",
            "atomic",
            "atomicArrayOfNulls",
            "ReentrantLock",
            "SynchronizedObject",
        )
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KMP-06-ATOMICFU-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KMP-06-ATOMICFU-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        // The forbidden-term check is scoped to each entry's OWN declaration name (the thing actually
        // skipped/unsupported), not the whole free-text message -- a skip about an unrelated member (e.g.
        // `loop`) legitimately mentions `AtomicInt` as one of ITS OWN parameter types without `AtomicInt`
        // itself being the skipped declaration.
        forbidden.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "a skip entry's own declaration is named '$term': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "an unsupported entry's own declaration is named '$term': $mapperUnsupportedText",
            )
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer exercises actual class, fun, var and typealias on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.atomicfu
            object AtomicfuProbe:
              def run: String =
                val i: kotlinx.atomicfu.AtomicInt = kotlinx.atomicfu.atomic(5)
                val before = i.getAndIncrement()
                val cas = i.compareAndSet(6, 10)
                i.value = i.value + 1
                val r: kotlinx.atomicfu.AtomicRef[String] = kotlinx.atomicfu.atomic("a")
                r.value = "b"
                val b: kotlinx.atomicfu.AtomicBoolean = kotlinx.atomicfu.atomic(false)
                b.compareAndSet(false, true)
                val l: kotlinx.atomicfu.AtomicLong = kotlinx.atomicfu.atomic(7L)
                val arr = kotlinx.atomicfu.atomicArrayOfNulls[String](3)
                val lock: kotlinx.atomicfu.locks.ReentrantLock = new java.util.concurrent.locks.ReentrantLock()
                val sync: kotlinx.atomicfu.locks.SynchronizedObject = new Object()
                s"${'$'}before|${'$'}cas|${'$'}{i.value}|${'$'}{r.value}|${'$'}{b.value}|${'$'}{l.incrementAndGet()}|${'$'}{arr.size}|${'$'}{lock.isLocked}"
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("AtomicfuProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[AtomicfuRealLibraryConsumerProofTest] compile result.success=${result.success}")
        println("[AtomicfuRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.atomicfu.AtomicfuProbe",
            "run",
        )
        println("KMP-06-ATOMICFU-E2E: $value")
        assertEquals("5|true|11|b|true|8|3|false", value)
    }
}
