package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.testkit.toKotlinList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import tastyquery.Symbols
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
            assertTrue(
                mapperUnsupportedText.none { it.contains(term) },
                "mapperUnsupported mentions '$term': $mapperUnsupportedText",
            )
            assertTrue(
                d.skipped.none { it.contains(term) },
                "skipped mentions '$term': ${d.skipped}",
            )
        }

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        assertTrue(
            $$"kettle/monoalias/Clock$package.tasty" in tastyKeys,
            $$"expected a Clock$package.tasty entry; actual: $$tastyKeys",
        )
        assertTrue(
            $$"kettle/monoalias/ClockJvm$package.tasty" in tastyKeys,
            $$"expected a ClockJvm$package.tasty entry; actual: $$tastyKeys",
        )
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
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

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

        fun declaredTypeOf(moduleFqn: String, memberName: String): String {
            val module = inspector.moduleClass(moduleFqn)
            val member = module
                .declarations(inspector.context)
                .toKotlinList()
                .filterIsInstance<Symbols.TermSymbol>()
                .first { it.name().toString() == memberName }
            return member.declaredType().toString()
        }

        val newLockType = declaredTypeOf($$"kettle.monoalias.ClockJvm$package", "newLock")
        val newClockType = declaredTypeOf($$"kettle.monoalias.ClockJvm$package", "newClock")

        println("KMP-03-CONSUMER-DECLARED: newLock=$newLockType newClock=$newClockType")

        assertTrue(newLockType.contains("Lock"), "newLock declared type must name the jar-local alias: $newLockType")
        // newClock's declared type is RECORDED, not asserted: Clock expands to FixedClock, a Kotlin-authored
        // class, which does not qualify for jar-locality alias-name preservation (that mechanism only fires
        // for expansions resolving to a Java or metadataless classifier) -- expected to expand normally,
        // like any ordinary Kotlin-class alias.
    }
}
