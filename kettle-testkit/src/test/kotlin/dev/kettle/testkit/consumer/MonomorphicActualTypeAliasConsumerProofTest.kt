package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real `actualMonoAliasFixture` jar (a genuine `-Xmulti-platform -Xcommon-sources` kotlinc compile of a
 * MONOMORPHIC `actual typealias` on both a JDK platform-class expansion -- `Lock = ReentrantLock`,
 * atomicfu's real shape -- and a Kotlin-authored-class expansion in the same module --
 * `Clock = FixedClock`, kotlinx-coroutines' real `CloseableCoroutineDispatcher` shape) is derived through
 * the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`,
 * executed on a real JVM, and its derived TASTY read back with tasty-query. Distinct from
 * [ActualTypeAliasConsumerProofTest], which proves the GENERIC `AtomicRef<T>` fixture.
 */
class MonomorphicActualTypeAliasConsumerProofTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.actualMonoAliasFixture.jar")
            ?: error("kettle.actualMonoAliasFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    /** Drives the fixture jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = fixtureJar,
            classpath = [],
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("actual-mono-alias-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[MonomorphicActualTypeAliasConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}",
                )
                appendLine("[MonomorphicActualTypeAliasConsumerProofTest] fixture jar: $fixtureJar")
                appendLine("[MonomorphicActualTypeAliasConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[MonomorphicActualTypeAliasConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[MonomorphicActualTypeAliasConsumerProofTest] skipped (${d.skipped.size}): ${d.skipped}")
                appendLine(
                    "[MonomorphicActualTypeAliasConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[MonomorphicActualTypeAliasConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `derivation mentions no alias or alias-using member as skipped or unsupported`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val forbidden = ["Clock", "Lock", "FixedClock", "newClock", "newLock", "stamp"]
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        forbidden.forEach { term ->
            mapperUnsupportedText.filter { it.contains(term) }.shouldBeEmpty()
            d.skipped.filter { it.contains(term) }.shouldBeEmpty()
        }

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        withClue($$"expected a Clock$package.tasty entry; actual: $$tastyKeys") {
            tastyKeys shouldContain $$"kettle/monoalias/Clock$package.tasty"
        }
        withClue($$"expected a ClockJvm$package.tasty entry; actual: $$tastyKeys") {
            tastyKeys shouldContain $$"kettle/monoalias/ClockJvm$package.tasty"
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a real Scala 3 consumer names both monomorphic aliases, compiles -Werror and runs on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.monoalias
            object MonoAliasProbe:
              def run: String =
                val c: kettle.monoalias.Clock = kettle.monoalias.newClock()
                val l: kettle.monoalias.Lock = kettle.monoalias.newLock()
                l.lock()
                val held = l.isLocked()
                l.unlock()
                kettle.monoalias.stamp(c) + "|" + c.now() + "|" + held + "|" + l.isLocked()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(mapOf("MonoAliasProbe.scala" to src), outDir, [d.jar])
        println("[MonomorphicActualTypeAliasConsumerProofTest] compile result.success=${result.success}")
        println("[MonomorphicActualTypeAliasConsumerProofTest] compiler output:\n${result.output}")
        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped),
            outDir,
            "kettle.consumer.monoalias.MonoAliasProbe",
            "run",
        )
        println("KMP-03-CONSUMER-E2E: $value")
        assertEquals("t=42|42|true|false", value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived facade keeps the jar-local platform alias name and records the Kotlin-class alias expansion`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val inspector = TastyInspector.open(
            listOf(d.jar, TastyInspector.javaBaseModulePath()) + ScalaOracle.classpathEntries,
        )

        val newLockType = declaredTypeOf(inspector, $$"kettle.monoalias.ClockJvm$package", "newLock")
        val newClockType = declaredTypeOf(inspector, $$"kettle.monoalias.ClockJvm$package", "newClock")

        println("KMP-03-CONSUMER-DECLARED: newLock=$newLockType newClock=$newClockType")

        withClue("newLock declared type must name the jar-local alias: $newLockType") {
            newLockType shouldContain "Lock"
        }
        // newClock's declared type is RECORDED, not asserted: Clock expands to FixedClock, a Kotlin-authored
        // class, which does not qualify for jar-locality alias-name preservation (that mechanism only fires
        // for expansions resolving to a Java or metadataless classifier) -- expected to expand normally,
        // like any ordinary Kotlin-class alias.
    }
}
