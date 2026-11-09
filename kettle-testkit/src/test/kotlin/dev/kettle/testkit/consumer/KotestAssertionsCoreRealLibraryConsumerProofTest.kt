package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * A `skipped` message's own owner.member declaration -- the leading `kettle: <owner>.<member>` prefix
 * before the first space. Falls back to the whole message if it does not match that shape, so an
 * unexpected message shape never silently passes a forbidden-term check for the wrong reason.
 */
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * The real, unmodified `io.kotest:kotest-assertions-core-jvm:6.2.6` jar is derived through the REAL
 * production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and
 * executed on a real JVM. Scope is the non-reified matcher DSL only (`shouldBe`, `shouldContain`,
 * `shouldHaveSize`, `shouldBeEmpty`/`shouldBeBlank`, and the `KClass`-taking `shouldBeInstanceOf`
 * overload) -- no `Spec` class hierarchy, no `kotest-runner-junit5`, no `kotest-framework-engine` (those
 * are JUnit5-`TestEngine`-discovered, not `ConsumerJarOracle`-callable).
 *
 * `shouldBeInstanceOf`/`shouldBeTypeOf` in `io.kotest.matchers.types` each carry a plain, non-inline
 * `KClass<T>`-taking overload (the real entry point called here) next to an `inline fun <reified T>` no-arg
 * overload under the identical report name `Matchers.shouldBeInstanceOf`. The report cannot tell those
 * overloads apart, so the gate below asserts the reified refusal PRESENT rather than the name absent, and
 * leaves the KClass-taking overload to a real `-Werror` compile and JVM execution.
 *
 * Kotlin's `Any?` extension receiver surfaces in the derived TASTY as `Object`, so the Scala probes type
 * their receiver as `AnyRef`; a Scala `Any` (which also admits `AnyVal`) does not conform.
 */
class KotestAssertionsCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotestAssertionsCoreJvm.files")
            ?: error("kettle.kotestAssertionsCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "kotest-assertions-core-jvm-6.2.6.jar" }
        ?: error("expected exactly one kotest-assertions-core-jvm-6.2.6.jar (exact filename) in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotest-assertions-core-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotestAssertionsCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotestAssertionsCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the non-reified matcher smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTEST-ASSERTIONS-CORE-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTEST-ASSERTIONS-CORE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }

        // The report names a top-level function `<file facade>.<member>` (e.g. `Should.shouldBe`), and a
        // runtime-backing skip `<jvm package path>/<facade>$package$.<member>`. `Matchers.` is shared by the
        // string and types packages, so the mapperUnsupported check is deliberately over-strict for the
        // string matchers.
        val calledMembers = [
            Triple("io/kotest/matchers", "Should", "shouldBe"),
            Triple("io/kotest/matchers/collections", "Size", "shouldHaveSize"),
            Triple("io/kotest/matchers/string", "Matchers", "shouldContain"),
            Triple("io/kotest/matchers/string", "Matchers", "shouldBeEmpty"),
            Triple("io/kotest/matchers/string", "Matchers", "shouldBeBlank"),
        ]
        for ((packagePath, facade, member) in calledMembers) {
            assertTrue(
                d.mapperUnsupported.none { it.declarationName.toString() == "$facade.$member" },
                "an unsupported entry's own declaration is '$facade.$member': $mapperUnsupportedText",
            )
            assertTrue(
                d.skipped.none { declarationNameOf(it) == $$"$$packagePath/$$facade$package$.$$member" },
                "a skip entry's own declaration is $packagePath/$facade.$member: ${d.skipped}",
            )
            assertTrue(
                d.frontEndDiagnostics.none { it.subject == member },
                "a frontEndDiagnostics entry's own subject is '$member': ${d.frontEndDiagnostics}",
            )
        }

        // The reified no-arg overloads sharing the KClass-taking overload's report name are refused as the
        // expected, permanent reified boundary -- asserted present, not absent.
        for (name in ["Matchers.shouldBeInstanceOf", "Matchers.shouldBeTypeOf"]) {
            assertTrue(
                d.mapperUnsupported.any {
                    it.declarationName.toString() == name && it.construct == UnsupportedConstruct.REIFIED_TYPE_PARAMETER
                },
                "expected a REIFIED_TYPE_PARAMETER refusal named '$name': $mapperUnsupportedText",
            )
        }
    }
}
