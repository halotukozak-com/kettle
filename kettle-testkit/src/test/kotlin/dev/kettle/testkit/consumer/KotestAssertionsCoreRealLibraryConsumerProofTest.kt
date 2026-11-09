package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `shouldBe, shouldContain, shouldBeEmpty and shouldBeBlank return the real matched value against a real String fixture`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.*
            import io.kotest.matchers.string.*

            object StringProbe:
              def run: String =
                val base = "alpha"
                val r1 = base.shouldBe("alpha")
                val r2 = base.shouldContain("lph")
                val r3 = "".shouldBeEmpty()
                val r4 = "   ".shouldBeBlank()
                r1 + "|" + r2 + "|" + r3 + "|" + r4
        """.trimIndent()
        val outDir = tmp.resolve("out-string")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("StringProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] StringProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.StringProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-1: $value")
        val parts = (value as String).split("|")
        assertEquals("alpha", parts[0], "shouldBe(\"alpha\") returns the real matched receiver value")
        assertEquals("alpha", parts[1], "shouldContain(\"lph\") returns the real receiver String")
        assertEquals("", parts[2], "shouldBeEmpty() returns the real (empty) receiver String")
        assertEquals("   ", parts[3], "shouldBeBlank() returns the real (blank) receiver String")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `shouldHaveSize returns the real receiver collection against a real List fixture`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.collections.*

            object SizeProbe:
              def run: String =
                val xs: java.util.List[Integer] = java.util.Arrays.asList(1, 2, 3)
                val sized = xs.shouldHaveSize(3)
                val buf = new StringBuilder()
                val it = sized.iterator()
                while it.hasNext do
                  buf.append(it.next())
                  if it.hasNext then buf.append(",")
                buf.toString
        """.trimIndent()
        val outDir = tmp.resolve("out-size")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SizeProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] SizeProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.SizeProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-2: $value")
        assertEquals("1,2,3", value, "shouldHaveSize(3) returns the real receiver List[1,2,3]")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the KClass-taking shouldBeInstanceOf is the real, callable, non-reified entry point`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.types.*

            object InstanceOfProbe:
              def run: String =
                val any: AnyRef = "alpha"
                val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[String])
                val typed = any.shouldBeInstanceOf(kClass)
                typed
        """.trimIndent()
        val outDir = tmp.resolve("out-instanceof")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("InstanceOfProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotestAssertionsCoreRealLibraryConsumerProofTest] InstanceOfProbe compiler output:\n${result.output}",
        )
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.InstanceOfProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-3: $value")
        assertEquals("alpha", value, "the KClass-taking shouldBeInstanceOf returns the real matched value")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the reified no-arg shouldBeInstanceOf spelling confirms the expected permanent reified boundary, not a defect`(
        @TempDir tmp: Path,
    ) {
        // Confirming an expected boundary, never a "make it pass" call site: the no-arg spelling is
        // `inline fun <reified T : Any> Any?.shouldBeInstanceOf(...)` per the official Kotest source at the
        // pinned v6.2.6 tag, so Kettle's own mapper refuses it before it ever reaches TASTY -- the derived
        // surface exposes only the KClass-taking overloads, confirmed working in the method above.
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.types.*

            object BoundaryProbe:
              def run: String =
                val any: AnyRef = "alpha"
                any.shouldBeInstanceOf[String]()
        """.trimIndent()
        val outDir = tmp.resolve("out-boundary")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BoundaryProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotestAssertionsCoreRealLibraryConsumerProofTest] BoundaryProbe compiler output:\n${result.output}",
        )
        // Refused before TASTY, so the only visible overloads all take a KClass argument.
        assertFalse(result.success, "expected the reified no-arg spelling to fail -Werror compile\n\n${result.output}")
        assertTrue(
            result.output.contains("value shouldBeInstanceOf is not a member of AnyRef") &&
                result.output.contains(
                    "<overloaded io.kotest.matchers.types.shouldBeInstanceOf> does not take parameters",
                ),
            "expected the measured not-a-member / overloaded-alternatives error\n\n${result.output}",
        )
    }
}
