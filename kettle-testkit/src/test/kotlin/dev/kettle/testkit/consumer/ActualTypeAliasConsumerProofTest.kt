package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.testkit.toKotlinList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import tastyquery.Symbols
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * KMP-05, end to end: the real `actualTypeAliasFixture` jar (71-02, a genuine `-Xmulti-platform
 * -Xcommon-sources` kotlinc compile) is derived through the REAL production [DerivedJarAssembler], compiled
 * against by a real Scala 3 consumer under `-Werror`, executed on a real JVM, and its derived TASTY read
 * back with tasty-query to confirm the facade names the ALIAS (`AtomicRef`/`Lock`), not its expansion -- the
 * one fact execution alone cannot show, since a Scala 3 alias is transparent to the typer.
 */
class ActualTypeAliasConsumerProofTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.actualTypeAliasFixture.jar")
            ?: error("kettle.actualTypeAliasFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    /** Drives the fixture jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = fixtureJar,
            classpath = emptyList(),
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

        val forbidden = listOf("AtomicRef", "Lock", "newRef", "readRef", "jvmRef", "newLock")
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
            $$"kettle/aliasfix/Atomics$package.tasty" in tastyKeys,
            "expected an Atomics\$package.tasty entry; actual: $tastyKeys",
        )
        assertTrue(
            $$"kettle/aliasfix/AtomicsJvm$package.tasty" in tastyKeys,
            "expected an AtomicsJvm\$package.tasty entry; actual: $tastyKeys",
        )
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
            object AliasProbe:
              def run: String =
                val r: kettle.aliasfix.AtomicRef[String] = kettle.aliasfix.newRef("a")
                r.set("b")
                val j: kettle.aliasfix.AtomicRef[String] = kettle.aliasfix.jvmRef("c")
                val l: kettle.aliasfix.Lock = kettle.aliasfix.newLock()
                kettle.aliasfix.readRef(r) + "|" + j.get() + "|" + l.isLocked() + "|" + kettle.aliasfix.labelOf(7) + "|" + kettle.aliasfix.names().size()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(mapOf("AliasProbe.scala" to src), outDir, listOf(d.jar))
        println("[ActualTypeAliasConsumerProofTest] compile result.success=${result.success}")
        println("[ActualTypeAliasConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped),
            outDir,
            "kettle.consumer.aliasfix.AliasProbe",
            "run",
        )
        println("KMP-05-E2E: $value")
        assertEquals("b|c|false|user-7|2", value)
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

        fun declaredTypeOf(moduleFqn: String, memberName: String): String {
            val module = inspector.moduleClass(moduleFqn)
            val member = module.declarations(inspector.context).toKotlinList()
                .filterIsInstance<Symbols.TermSymbol>()
                .first { it.name().toString() == memberName }
            return member.declaredType().toString()
        }

        val jvmRefType = declaredTypeOf($$"kettle.aliasfix.AtomicsJvm$package", "jvmRef")
        val newLockType = declaredTypeOf($$"kettle.aliasfix.AtomicsJvm$package", "newLock")
        val newRefType = declaredTypeOf($$"kettle.aliasfix.Atomics$package", "newRef")
        val labelOfType = declaredTypeOf($$"kettle.aliasfix.Atomics$package", "labelOf")
        val namesType = declaredTypeOf($$"kettle.aliasfix.Atomics$package", "names")

        println("KMP-05-ALIAS-NAME: jvmRef=$jvmRefType newRef=$newRefType newLock=$newLockType")

        assertTrue(jvmRefType.contains("AtomicRef"), "jvmRef declared type must name the alias: $jvmRefType")
        assertTrue(newLockType.contains("Lock"), "newLock declared type must name the alias: $newLockType")
        assertTrue(newRefType.contains("AtomicRef"), "newRef declared type must name the alias: $newRefType")

        // Negative controls: an ordinary Kotlin-target alias (Label) and a stdlib-declared alias (ArrayList,
        // declared outside this jar) must never pick up alias-name preservation.
        assertFalse(labelOfType.contains("Label"), "labelOf declared type must stay String, not Label: $labelOfType")
        assertFalse(
            namesType.contains("kotlin.collections.ArrayList"),
            "names declared type must not mention kotlin.collections.ArrayList: $namesType",
        )
    }
}
