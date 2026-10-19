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

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the jacksonObjectMapper facade constructs a Kotlin data class applying its constructor default`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.jackson
            object FacadeProbe:
              def run: String =
                val mapper = com.fasterxml.jackson.module.kotlin.jacksonObjectMapper()
                val w = mapper.readValue("{\"name\":\"widget-a\"}", classOf[kettle.reflectivetarget.Widget])
                w.getPriority.toString + "|" + w.getName + "|" +
                  mapper.writeValueAsString(new kettle.reflectivetarget.Widget("w", 9)) + "|" +
                  mapper.getRegisteredModuleIds.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("FacadeProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[JacksonModuleKotlinRealLibraryConsumerProofTest] FacadeProbe compile result.success=${result.success}")
        println("[JacksonModuleKotlinRealLibraryConsumerProofTest] FacadeProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.jackson.FacadeProbe",
            "run",
        )
        println("JACKSON-MODULE-KOTLIN-E2E-1: $value")
        val parts = (value as String).split("|")
        assertEquals(4, parts.size, "expected 4 pipe-joined segments: $value")
        assertEquals("5", parts[0], "defaulted priority (JSON omits it)")
        assertEquals("widget-a", parts[1], "name")
        assertEquals("{\"name\":\"w\",\"priority\":9}", parts[2], "writeValueAsString round trip")
        assertEquals("[com.fasterxml.jackson.module.kotlin.KotlinModule]", parts[3], "registered module ids (measured)")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a KotlinModule built from its Builder honours an enabled KotlinFeature on a plain ObjectMapper`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.jackson
            object BuilderProbe:
              def run: String =
                val builder = new com.fasterxml.jackson.module.kotlin.KotlinModule.Builder()
                  .enable(com.fasterxml.jackson.module.kotlin.KotlinFeature.NullIsSameAsDefault)
                val module = builder.build()
                val mapper = new com.fasterxml.jackson.databind.ObjectMapper().registerModule(module)
                val w = mapper.readValue("{\"name\":\"n\",\"priority\":null}", classOf[kettle.reflectivetarget.Widget])
                builder.isEnabled(com.fasterxml.jackson.module.kotlin.KotlinFeature.NullIsSameAsDefault).toString + "|" +
                  w.getPriority + "|" +
                  (w == new kettle.reflectivetarget.Widget("n", 0)) + "|" +
                  module.getModuleName
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BuilderProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[JacksonModuleKotlinRealLibraryConsumerProofTest] BuilderProbe compile result.success=${result.success}")
        println("[JacksonModuleKotlinRealLibraryConsumerProofTest] BuilderProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.jackson.BuilderProbe",
            "run",
        )
        println("JACKSON-MODULE-KOTLIN-E2E-2: $value")
        val parts = (value as String).split("|")
        assertEquals(4, parts.size, "expected 4 pipe-joined segments: $value")
        assertEquals("true", parts[0], "builder.isEnabled(NullIsSameAsDefault)")
        // Measured (both here and via a plain jshell probe against the real jars, bypassing Kettle/Scala
        // entirely): an explicit JSON `null` for a non-nullable primitive `Int` parameter is NOT treated as
        // "missing" by NullIsSameAsDefault -- plain jackson-databind's own null-to-primitive coercion (0)
        // applies first. This is real jackson-module-kotlin behavior, not a Kettle derivation gap; the
        // Kotlin constructor default IS exercised (and asserted) via the omitted-field case in the facade
        // probe above.
        assertEquals("0", parts[1], "priority: explicit JSON null coerces to the primitive Int default (measured)")
        assertEquals("true", parts[2], "data-class structural equality (against the same measured priority)")
        assertEquals("com.fasterxml.jackson.module.kotlin.KotlinModule", parts[3], "module name (measured)")
    }
}
