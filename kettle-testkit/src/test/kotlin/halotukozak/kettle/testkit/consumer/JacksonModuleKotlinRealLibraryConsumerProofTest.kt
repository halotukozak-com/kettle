package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4` jar is derived through
 * the real production [DerivedJarAssembler] (headline jar only; `jackson-databind`/`jackson-core`/
 * `jackson-annotations` and `kotlin-reflect`/`kotlin-stdlib` are classpath-only siblings), then exercised
 * from a real Scala 3 consumer. The headline mechanism -- reflection-driven, default-argument-aware Kotlin
 * data class construction -- is reached through the plain Java `ObjectMapper.readValue(String, Class<T>)`
 * overload inherited unmodified from `jackson-databind`, never through any `readValue<T>` reified
 * extension: every one of this jar's own `readValue`/`readValues`/`treeToValue`/`convertValue`/
 * `addMixIn`/`configOverride` extensions and `jacksonTypeRef<T>()` is `inline fun <reified ...>`. The
 * `readValue`-family extensions stay behind Kettle's `REIFIED_TYPE_PARAMETER` boundary and are never called
 * from this Scala consumer; `addMixIn` is called through its ClassTag variant.
 */
class JacksonModuleKotlinRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.jacksonModuleKotlinJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.jacksonModuleKotlinJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path =
        withClue({ "expected exactly one jackson-module-kotlin-2.22.4.jar in the resolved file list: $files" }) {
            files.singleOrNull { it.fileName.toString() == "jackson-module-kotlin-2.22.4.jar" }.shouldNotBeNull()
        }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("jackson-module-kotlin-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[JacksonModuleKotlinRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}",
                )
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[JacksonModuleKotlinRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[JacksonModuleKotlinRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }

        val reifiedSuffixes = [
            ".readValue", ".readValues", ".treeToValue", ".convertValue", ".addMixIn", ".configOverride",
            ".jacksonTypeRef",
        ]
        val reifiedLines = (d.skipped + d.frontEndDiagnostics.map { it.toString() } + mapperUnsupportedText)
            .filter { line -> reifiedSuffixes.any { it in line } || "REIFIED" in line }
        println("JACKSON-MODULE-KOTLIN-REIFIED: ${reifiedLines.size}")
        reifiedLines.forEach { println("  $it") }

        println("JACKSON-MODULE-KOTLIN-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("JACKSON-MODULE-KOTLIN-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }

        // Every headline-jar member Task 2 calls: the `KotlinModule.Builder` nested class, its `enable`/
        // `isEnabled`/`build` members, and the `KotlinFeature.NullIsSameAsDefault` enum entry. Measured:
        // zero skip/frontEndDiagnostics/mapperUnsupported entries mention `KotlinModule` or `KotlinFeature`
        // at all -- every one of the 22 mapperUnsupported entries' own declaration is on `Extensions`
        // (the `jacksonObjectMapper()`/`readValue<T>`/... facade file), never on `KotlinModule.kt`. A
        // nested class's own members are pickled inside their enclosing top-level class's single `.tasty`
        // entry (confirmed: no separate `KotlinModule$Builder.tasty` key exists in the derived jar's own
        // tasty listing above, only `KotlinModule.tasty`), so a Builder-specific skip would still show up
        // as a declaration on `KotlinModule`, not a bare member name match.
        d.skipped.filter { "KotlinModule" in it || "KotlinFeature" in it }.shouldBeEmpty()
        d.mapperUnsupported
            .filter {
                // Match the declaration's OWNER only (text before the first '.'), never a bare substring:
                // `Extensions.registerKotlinModule` itself contains the substring "KotlinModule" in its
                // OWN member name, which a plain `.contains("KotlinModule")` would wrongly flag.
                val owner = it.declarationName.toString().substringBefore('.')
                owner == "KotlinModule" || owner == "KotlinFeature"
            }.shouldBeEmpty()
        d.frontEndDiagnostics
            .filter { "KotlinModule" in it.subject || "KotlinFeature" in it.subject }
            .shouldBeEmpty()

        // The `jacksonObjectMapper` facade member: measured exactly one, ambiguously-named
        // "Extensions.jacksonObjectMapper" mapperUnsupported entry, but its own reason text names it as
        // the ONE-ARG `jacksonObjectMapper(initializer: KotlinModule.Builder.() -> Unit = {})` overload's
        // own default-elided forwarder -- dropping that overload's defaulted parameter would synthesize a
        // zero-arg `jacksonObjectMapper()` signature that collides with the REAL, already-existing
        // zero-arg overload, so only that one forwarder is skipped. It is not a refusal of the real
        // zero-arg `jacksonObjectMapper()` function Task 2 calls (a distinct, always-present JVM method,
        // untouched by this skip) -- Task 2's own real `-Werror` compile + JVM execution of that exact
        // spelling is the authoritative confirmation, not this string match alone.
        val jacksonObjectMapperEntries = d.mapperUnsupported.filter {
            it.declarationName == NES("Extensions.jacksonObjectMapper")
        }
        println("JACKSON-MODULE-KOTLIN-FACADE-FIDELITY: ${jacksonObjectMapperEntries.size}")
        jacksonObjectMapperEntries.forEach { println("  ${it.render()}") }
        withClue("unexpected jacksonObjectMapper mapperUnsupported shape: $mapperUnsupportedText") {
            jacksonObjectMapperEntries.size shouldBeLessThanOrEqual 1
            jacksonObjectMapperEntries.forAll { it.reason.toString() shouldContain "omitting its defaulted parameter" }
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `addMixIn and configOverride get a ClassTag variant even though they call into jackson-databind`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val variants = ClassTagVariantScan.variants(d.jar)
        println("JACKSON-MODULE-KOTLIN-CLASSTAG-VARIANTS: ${variants.size} $variants")
        withClue("skips: ${d.skipped}") {
            variants.count { it.endsWith(".addMixIn") } shouldEqual 3
            variants.count { it.endsWith(".configOverride") } shouldEqual 2
            variants shouldHaveSize 5
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived ObjectMapper addMixIn applies the mixin on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.jackson
            import com.fasterxml.jackson.databind.ObjectMapper
            import com.fasterxml.jackson.module.kotlin.*

            class MixTarget
            abstract class MixSource

            object MixInProbe {
              def run: String = {
                val mapper = new ObjectMapper()
                val returned = addMixIn[MixTarget, MixSource](mapper)()
                returned.findMixInClassFor(classOf[MixTarget]).getName
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-mixin")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("MixInProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[JacksonModuleKotlinRealLibraryConsumerProofTest] MixInProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.jackson.MixInProbe",
            "run",
        )
        println("JACKSON-MODULE-KOTLIN-E2E-MIXIN: $value")
        value shouldEqual "kettle.consumer.jackson.MixSource"
    }
}
