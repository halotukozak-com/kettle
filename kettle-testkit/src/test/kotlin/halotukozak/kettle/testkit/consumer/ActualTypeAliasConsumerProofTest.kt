package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import halotukozak.kettle.testkit.testing.shouldCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * End to end: the real `actualTypeAliasFixture` jar (a genuine `-Xmulti-platform
 * -Xcommon-sources` kotlinc compile) is derived through the REAL production [DerivedJarAssembler], compiled
 * against by a real Scala 3 consumer under `-Werror`, executed on a real JVM, and its derived TASTY read
 * back with tasty-query to confirm the facade names the ALIAS (`AtomicRef`/`Lock`), not its expansion -- the
 * one fact execution alone cannot show, since a Scala 3 alias is transparent to the typer.
 */
class ActualTypeAliasConsumerProofTest {
    private val fixtureJar: Path = Path.of(
        withClue(
            "kettle.actualTypeAliasFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.actualTypeAliasFixture.jar").shouldNotBeNull()
        },
    )

    /** Drives the fixture jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = fixtureJar,
            classpath = [],
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("actual-typealias-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[ActualTypeAliasConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[ActualTypeAliasConsumerProofTest] fixture jar: $fixtureJar")
                appendLine("[ActualTypeAliasConsumerProofTest] derived jar: ${d.jar}")
                appendLine("[ActualTypeAliasConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[ActualTypeAliasConsumerProofTest] skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("[ActualTypeAliasConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[ActualTypeAliasConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `derivation mentions no alias name as an unsupported or skipped entry, and both facades carry tasty`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val forbidden = ["AtomicRef", "Lock", "newRef", "readRef", "jvmRef", "newLock"]
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        forbidden.forAll { term ->
            mapperUnsupportedText.filter { term in it }.shouldBeEmpty()
            d.skipped.filter { term in it }.shouldBeEmpty()
        }

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        tastyKeys shouldContain $$"kettle/aliasfix/Atomics$package.tasty"
        tastyKeys shouldContain $$"kettle/aliasfix/AtomicsJvm$package.tasty"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a real Scala 3 consumer compiles -Werror against the derived facade and executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.aliasfix
            object AliasProbe {
              def run: String = {
                val r: kettle.aliasfix.AtomicRef[String] = kettle.aliasfix.newRef("a")
                r.set("b")
                val j: kettle.aliasfix.AtomicRef[String] = kettle.aliasfix.jvmRef("c")
                val l: kettle.aliasfix.Lock = kettle.aliasfix.newLock()
                kettle.aliasfix.readRef(r) + "|" + j.get() + "|" + l.isLocked() + "|" + kettle.aliasfix.labelOf(7) + "|" + kettle.aliasfix.names().size()
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(mapOf("AliasProbe.scala" to src), outDir, [d.jar])
        println("[ActualTypeAliasConsumerProofTest] compile result.success=${result.success}")
        println("[ActualTypeAliasConsumerProofTest] compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped),
            outDir,
            "kettle.consumer.aliasfix.AliasProbe",
            "run",
        )
        println("KMP-05-E2E: $value")
        value shouldEqual "b|c|false|user-7|2"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived facade names the alias, not its expansion, confirmed by reading the real TASTY back`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val inspector = TastyInspector.open(
            listOf(d.jar, TastyInspector.javaBaseModulePath()) + ScalaOracle.classpathEntries,
        )

        val jvmRefType = declaredTypeOf(inspector, $$"kettle.aliasfix.AtomicsJvm$package", "jvmRef")
        val newLockType = declaredTypeOf(inspector, $$"kettle.aliasfix.AtomicsJvm$package", "newLock")
        val newRefType = declaredTypeOf(inspector, $$"kettle.aliasfix.Atomics$package", "newRef")
        val labelOfType = declaredTypeOf(inspector, $$"kettle.aliasfix.Atomics$package", "labelOf")
        val namesType = declaredTypeOf(inspector, $$"kettle.aliasfix.Atomics$package", "names")

        println("KMP-05-ALIAS-NAME: jvmRef=$jvmRefType newRef=$newRefType newLock=$newLockType")

        jvmRefType shouldContain "AtomicRef"
        newLockType shouldContain "Lock"
        newRefType shouldContain "AtomicRef"

        // Negative controls: an ordinary Kotlin-target alias (Label) and a stdlib-declared alias (ArrayList,
        // declared outside this jar) must never pick up alias-name preservation.
        labelOfType shouldNotContain "Label"
        namesType shouldNotContain "kotlin.collections.ArrayList"
    }
}
