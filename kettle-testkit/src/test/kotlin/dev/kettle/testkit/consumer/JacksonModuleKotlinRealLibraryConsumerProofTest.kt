package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

// A `skipped`/rendered-`mapperUnsupported` message's own fully-qualified owner.member declaration -- the
// leading `kettle: <fqn>.<member>` prefix before the first space. Falls back to the whole message if it
// does not match that shape. Copied (not imported, file-private per this project's own convention).
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * The real, unmodified `com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4` jar is derived through
 * the real production [DerivedJarAssembler] (headline jar only; `jackson-databind`/`jackson-core`/
 * `jackson-annotations` and `kotlin-reflect`/`kotlin-stdlib` are classpath-only siblings), then exercised
 * from a real Scala 3 consumer. The headline mechanism -- reflection-driven, default-argument-aware Kotlin
 * data class construction -- is reached through the plain Java `ObjectMapper.readValue(String, Class<T>)`
 * overload inherited unmodified from `jackson-databind`, never through any `readValue<T>` reified
 * extension: every one of this jar's own `readValue`/`readValues`/`treeToValue`/`convertValue`/
 * `addMixIn`/`configOverride` extensions and `jacksonTypeRef<T>()` is `inline fun <reified ...>`, Kettle's
 * permanent `REIFIED_TYPE_PARAMETER` boundary, and is never called from this Scala consumer.
 */
class JacksonModuleKotlinRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.jacksonModuleKotlinJvm.files")
            ?: error(
                "kettle.jacksonModuleKotlinJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
            )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull {
        it.fileName.toString() == "jackson-module-kotlin-2.22.4.jar"
    } ?: error("expected exactly one jackson-module-kotlin-2.22.4.jar in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.reflectiveTargetFixture.jar")
            ?: error("kettle.reflectiveTargetFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs. The fixture jar is never passed to [DerivedJarAssembler.assemble] -- it is a
     *  classpath-only sibling for the Scala consumer's own [kettle.reflectivetarget.Widget] target type. */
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
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[JacksonModuleKotlinRealLibraryConsumerProofTest] fixture jar: $fixtureJar")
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

        val reifiedSuffixes = listOf(
            ".readValue", ".readValues", ".treeToValue", ".convertValue", ".addMixIn", ".configOverride",
            ".jacksonTypeRef",
        )
        val reifiedLines = (d.skipped + d.frontEndDiagnostics.map { it.toString() } + mapperUnsupportedText)
            .filter { line -> reifiedSuffixes.any { line.contains(it) } || line.contains("REIFIED") }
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
        assertTrue(
            d.skipped.none { it.contains("KotlinModule") || it.contains("KotlinFeature") },
            "a skip entry mentions KotlinModule/KotlinFeature: ${d.skipped}",
        )
        assertTrue(
            d.mapperUnsupported.none {
                // Match the declaration's OWNER only (text before the first '.'), never a bare substring:
                // `Extensions.registerKotlinModule` itself contains the substring "KotlinModule" in its
                // OWN member name, which a plain `.contains("KotlinModule")` would wrongly flag.
                val owner = it.declarationName.substringBefore('.')
                owner == "KotlinModule" || owner == "KotlinFeature"
            },
            "a mapperUnsupported entry's owner is KotlinModule/KotlinFeature: $mapperUnsupportedText",
        )
        assertTrue(
            d.frontEndDiagnostics.none { it.subject.contains("KotlinModule") || it.subject.contains("KotlinFeature") },
            "a frontEndDiagnostics entry mentions KotlinModule/KotlinFeature: ${d.frontEndDiagnostics}",
        )

        // The `jacksonObjectMapper` facade member: measured exactly one, ambiguously-named
        // "Extensions.jacksonObjectMapper" mapperUnsupported entry, but its own reason text names it as
        // the ONE-ARG `jacksonObjectMapper(initializer: KotlinModule.Builder.() -> Unit = {})` overload's
        // own default-elided forwarder -- dropping that overload's defaulted parameter would synthesize a
        // zero-arg `jacksonObjectMapper()` signature that collides with the REAL, already-existing
        // zero-arg overload, so only that one forwarder is skipped. It is not a refusal of the real
        // zero-arg `jacksonObjectMapper()` function Task 2 calls (a distinct, always-present JVM method,
        // untouched by this skip) -- Task 2's own real `-Werror` compile + JVM execution of that exact
        // spelling is the authoritative confirmation, not this string match alone.
        val jacksonObjectMapperEntries = d.mapperUnsupported.filter { it.declarationName == "Extensions.jacksonObjectMapper" }
        println("JACKSON-MODULE-KOTLIN-FACADE-FIDELITY: ${jacksonObjectMapperEntries.size}")
        jacksonObjectMapperEntries.forEach { println("  ${it.render()}") }
        assertTrue(
            jacksonObjectMapperEntries.size <= 1 &&
                jacksonObjectMapperEntries.all { it.reason.contains("omitting its defaulted parameter") },
            "unexpected jacksonObjectMapper mapperUnsupported shape: $mapperUnsupportedText",
        )
    }
}
