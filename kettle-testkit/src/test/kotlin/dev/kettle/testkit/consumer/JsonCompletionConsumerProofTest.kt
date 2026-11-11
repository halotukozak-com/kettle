@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Drives the real, unmodified `org.http4k:http4k-format-jackson:6.58.0.0` closure through the real
 * production `DerivedJarAssembler`. A json-free control probe proves the derive/compile/run infrastructure
 * works on the unmodified engine; three permanent RED tests lock in the any-candidate-completion crash for
 * `Jackson.json(WsMessage.Companion)`, `Jackson.json(Body.Companion, ...)` and bare `.Companion` value access.
 * Each test derives all four jars fresh under its OWN method-level `@TempDir` (mirroring
 * `Http4kConsumerProofTest`'s own per-test `derive(tmp)` pattern) rather than sharing one class-level
 * derivation across methods -- a shared `@TempDir` instance field does not outlive the first test method
 * that triggers its lazy derivation, even under `PER_CLASS` lifecycle.
 */
class JsonCompletionConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.http4kFormatJackson.files")
            ?: error(
                "kettle.http4kFormatJackson.files is not set -- the test task must inject the resolved " +
                    "http4k-format-jackson file list",
            )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private fun single(prefix: String): Path = files.singleOrNull { it.fileName.toString().startsWith(prefix) }
        ?: error("expected exactly one $prefix*.jar in the resolved file list: $files")

    /** The four real http4k jars under test, keyed by their own prefix without a trailing `-`. */
    private val http4kJars: Map<String, Path> = [
        "http4k-core",
        "http4k-realtime-core",
        "http4k-format-core",
        "http4k-format-jackson",
    ].associateWith(::single)

    /** jackson-databind, jackson-module-kotlin, kotlin-stdlib, ... -- resolve-only, never derived. */
    private val siblingJars: List<Path> = files - http4kJars.values.toSet()

    /** Derives all four real http4k jars fresh under [tmp]. */
    private fun deriveAll(tmp: Path): Map<String, DerivedJarAssembler.DerivedJar> =
        http4kJars.mapValues { [name, jar] ->
            DerivedJarAssembler.assemble(
                plainJar = jar,
                classpath = files.minusElement(jar),
                workRoot = tmp.resolve("work-$name"),
                outJar = tmp.resolve("$name-derived.jar"),
            )
        }

    /**
     * Derives all four http4k jars under [tmp], compiles [src] (named `$name.scala`) against them, and, only
     * on success, executes `kettle.consumer.json.$name.go()` on a real JVM inside `runCatching`. Prints a
     * `JSONCOMPLETION-MEASUREMENT` block before returning, so a red run never loses its own evidence.
     */
    private fun probe(
        tmp: Path,
        name: String,
        src: String,
    ): Pair<ScalaCompileResult, Result<Any?>?> {
        val derived = deriveAll(tmp)
        val consumerClasspath = derived.values.map { it.jar } + siblingJars
        val outDir = tmp.resolve("out-$name")
        val result = ConsumerJarOracle.compileAgainst(mapOf("$name.scala" to src), outDir, consumerClasspath)

        val formatJackson = derived.getValue("http4k-format-jackson")
        val extraRuntimeJars = derived.filterKeys { it != "http4k-format-jackson" }.values.map { it.jar } + siblingJars

        val outcome = ifOrNull(result.success) {
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(formatJackson.jar, formatJackson.skipped, extraRuntimeJars),
                    outDir,
                    "kettle.consumer.json.$name",
                    "go",
                )
            }
        }

        println(
            buildString {
                appendLine("JSONCOMPLETION-MEASUREMENT $name")
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                derived.forEach { (jarName, d) ->
                    val relevant = d.skipped.filter {
                        "Companion" in it || "WsMessage" in it || "Body" in it ||
                            "json" in it
                    }
                    appendLine("  $jarName: skipped.size=${d.skipped.size} relevant=$relevant")
                }
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("compile result.success = ${result.success}")
                appendLine("compile result.errorCount = ${result.errorCount}")
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
                appendLine()
                appendLine("execution outcome:")
                if (outcome == null) {
                    appendLine("  (not executed -- compile failed)")
                } else {
                    outcome.fold(
                        onSuccess = { value -> appendLine("  SUCCEEDED: $value") },
                        onFailure = { e ->
                            appendLine("  THREW ${e::class.qualifiedName}: ${e.message}")
                            appendLine(e.stackTraceToString())
                        },
                    )
                }
            },
        )

        return result to outcome
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the four derived http4k jars support a Jackson-free control call on a real JVM`(
        @TempDir tmp: Path,
    ) {
        // Deliberately does NOT reference org.http4k.format.Jackson/AutoMarshallingJson/Json at all --
        // measured (this test, first attempt) that merely calling Jackson.parse(...) already forces dotc to
        // complete every sibling member of the Json interface Jackson implements, including the broken
        // json(WsMessage.Companion)/json(Body.Companion, ...) overloads -- crashing a plain parse call too.
        // This control proves the derive/compile/run infrastructure itself works on the unmodified engine,
        // using only unrelated real http4k types.
        val src = $$"""
            package kettle.consumer.json

            object ControlProbe {
              def go(): String = {
                val req = org.http4k.core.Request(org.http4k.core.Method.POST, "/", "HTTP/1.1")
                val cn = org.http4k.lens.ContentNegotiation.None
                val ct = org.http4k.core.ContentType.APPLICATION_JSON
                s"control:${req.method.toString}|${ct.toString}"
              }
            }
        """.trimIndent()
        val [result, outcome] = probe(tmp, "ControlProbe", src)
        withClue("expected the Jackson-free control probe to compile -Werror\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "control:POST|ContentType(value=application/json, directives=[(charset, utf-8)])",
            outcome?.getOrNull(),
            "control probe outcome: $outcome",
        )
        withClue("anti-vacuity: control must reference real http4k types") {
            src shouldContain "ContentNegotiation.None"
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Jackson json of WsMessage Companion resolves and round-trips a JsonNode on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val src = $$"""
            package kettle.consumer.json

            object WsJsonProbe {
              def go(): String = {
                val node = org.http4k.format.Jackson.parse("{\"a\":1}")
                val lens = org.http4k.format.Jackson.json(org.http4k.websocket.WsMessage.Companion)().toLens()
                s"ws=${lens.extract(lens.create(node)).toString}"
              }
            }
        """.trimIndent()
        val [result, outcome] = probe(tmp, "WsJsonProbe", src)
        withClue("expected json(WsMessage.Companion) to compile -Werror\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals("ws={\"a\":1}", outcome?.getOrNull(), "WsJsonProbe outcome: $outcome")
        withClue("expected the any-candidate-completion crash to be gone\n\n${result.output}") {
            result.output shouldNotContain "Cannot resolve reference to type"
        }
        withClue("anti-vacuity: must reference WsMessage.Companion") {
            src shouldContain "WsMessage.Companion"
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Jackson json of Body Companion builds a body lens that round-trips a JsonNode on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val src = $$"""
            package kettle.consumer.json

            object BodyJsonProbe {
              def go(): String = {
                val node = org.http4k.format.Jackson.parse("{\"a\":1}")
                val lens = org.http4k.format.Jackson.json(org.http4k.core.Body.Companion)(
                  "", org.http4k.lens.ContentNegotiation.None, org.http4k.core.ContentType.APPLICATION_JSON).toLens()
                val req = lens.inject(node, org.http4k.core.Request(org.http4k.core.Method.POST, "/", "HTTP/1.1"))
                s"body=${lens.extract(req).toString}"
              }
            }
        """.trimIndent()
        val [result, outcome] = probe(tmp, "BodyJsonProbe", src)
        withClue("expected json(Body.Companion, ...) to compile -Werror\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals("body={\"a\":1}", outcome?.getOrNull(), "BodyJsonProbe outcome: $outcome")
        withClue("anti-vacuity: must reference Body.Companion") {
            src shouldContain "Body.Companion"
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `WsMessage Companion and Body Companion resolve as plain values to the real Kotlin companion instances`(
        @TempDir tmp: Path,
    ) {
        val src = $$"""
            package kettle.consumer.json

            object CompanionValueProbe {
              def go(): String = {
                val realWs = Class.forName("org.http4k.websocket.WsMessage").getField("Companion").get(null)
                val realBody = Class.forName("org.http4k.core.Body").getField("Companion").get(null)
                s"ws=${org.http4k.websocket.WsMessage.Companion eq realWs}|body=${org.http4k.core.Body.Companion eq realBody}"
              }
            }
        """.trimIndent()
        val [result, outcome] = probe(tmp, "CompanionValueProbe", src)
        withClue("expected bare .Companion value access to compile -Werror\n\n${result.output}") {
            result.success.shouldBeTrue()
        }
        assertEquals("ws=true|body=true", outcome?.getOrNull(), "CompanionValueProbe outcome: $outcome")
        withClue("anti-vacuity: must reference both WsMessage.Companion and Body.Companion") {
            src shouldContain "WsMessage.Companion"
            src shouldContain "Body.Companion"
        }
    }
}
