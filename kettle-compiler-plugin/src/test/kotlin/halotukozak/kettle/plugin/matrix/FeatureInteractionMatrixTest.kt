package halotukozak.kettle.plugin.matrix

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.plugin.fixture.PluginDeriveFixtureRunner
import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.compilePlainFixtureJar
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.ScalaCompileResult
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldNotBeEmpty
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Derives a three-way covering set of Kotlin declarations that cross several features, runs the same calls from
 * Kotlin and from Scala and compares the results. Every call that does not behave like Kotlin must be listed in
 * `interactionMatrix/known-failures.txt`; a new or a vanished entry fails. Every member the derived TASTy declares
 * must also have a class file, in both modes.
 */
class FeatureInteractionMatrixTest {
    private class Failure(val outcome: String, val detail: String) {
        /** A compiler error is identified by its code: Scala versions word the same error differently. */
        fun matches(actual: Failure): Boolean = outcome == actual.outcome &&
            if (outcome == "scalac") errorCode == actual.errorCode else detail in actual.detail

        private val errorCode: String get() = detail.substringBefore(']')
    }

    private class Derived(val classpath: List<Path>, val diagnostics: List<String>)

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `every covered feature triple behaves in Scala as in Kotlin or is a listed failure`(
        @TempDir tmp: Path
    ) {
        Assumptions.assumeTrue(
            System.getProperty("kettle.kotlinLine") == null,
            "the known failures are measured on the default Kotlin line",
        )
        val cases = InteractionAxes.covering(STRENGTH)
        val sources = cases.map { InteractionSources.fileName(it) to InteractionSources.declaration(it) } +
            ("Support.kt" to InteractionSources.support) +
            ("Driver.kt" to InteractionSources.driver(cases))

        val plainJar = compilePlainFixtureJar(Files.createDirectories(tmp.resolve("plain")), sources)
        val kotlin = kotlinResults(plainJar)
        kotlin.shouldNotBeEmpty()

        val failures = sortedMapOf<String, Failure>()
        val misses = mutableListOf<String>()
        for ([mode, derived] in listOf(MODES[0] to deriveJar(tmp, plainJar), MODES[1] to derivePlugin(tmp, sources))) {
            misses += PluginDeriveFixtureRunner
                .missingMembers(derived.classpath.single(), [], Files.createDirectories(tmp.resolve("members-$mode")))
                .map { "$mode|$it" }
            runScala(tmp.resolve("scala-$mode"), cases, derived, kotlin).forEach { [call, failure] ->
                failures["$mode|$call"] = failure
            }
        }

        println("interaction matrix: ${cases.size} cases, ${kotlin.size} calls per mode, ${failures.size} failures")
        // Printed in the format of known-failures.txt, so that a changed list can be copied from the output.
        lines(failures).forEach(::println)
        val expected = knownFailures()
        val unexpected = failures.filter { [key, failure] ->
            expected[key]?.matches(failure) != true
        }
        withClue("the TASTy declares members that no class file provides") {
            misses.shouldBeEmpty()
        }
        withClue("new or changed failures") {
            lines(unexpected).shouldBeEmpty()
        }
        withClue("listed failures that no longer happen; delete their lines") {
            (expected.keys - failures.keys).toList().shouldBeEmpty()
        }
    }

    /** One line per failure; a failure that is the same in both modes is written once with the mode `*`. */
    private fun lines(failures: Map<String, Failure>): List<String> = failures.entries
        .groupBy { [key, failure] -> "${key.substringAfter('|')}|${failure.outcome}|${failure.detail}" }
        .flatMap { [rest, entries] ->
            val modes = entries.map { it.key.substringBefore('|') }
            (if (modes.size == MODES.size) listOf("*") else modes).map { "$it|$rest" }
        }.sorted()

    private fun knownFailures(): Map<String, Failure> {
        val text = checkNotNull(javaClass.getResource("/interactionMatrix/known-failures.txt")) {
            "known-failures.txt is missing"
        }.readText()
        return text
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .flatMap { line ->
                val [mode, call, outcome, detail] = line.split('|', limit = 4)
                (if (mode == "*") MODES else listOf(mode)).map { "$it|$call" to Failure(outcome, detail) }
            }.toMap()
    }

    private fun kotlinResults(plainJar: Path): Map<String, String> {
        val urls = listOf(plainJar, ConsumerJarOracle.kotlinStdlibJar).map { it.toUri().toURL() }.toTypedArray()
        val output = URLClassLoader(urls, ClassLoader.getPlatformClassLoader()).use { loader ->
            val driver = loader.loadClass(InteractionSources.DRIVER)
            driver.getMethod("run").invoke(driver.getField("INSTANCE").get(null)) as String
        }
        return output.lines().filter { it.isNotBlank() }.associate {
            it.substringBefore('=') to it.substringAfter('=')
        }
    }

    private fun deriveJar(tmp: Path, plainJar: Path): Derived {
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = listOf(ConsumerJarOracle.kotlinStdlibJar),
            workRoot = tmp.resolve("derive"),
            outJar = tmp.resolve("derived.jar"),
            features = FEATURES,
        )
        return Derived(listOf(derived.jar), derived.mapperUnsupported.map { it.render() } + derived.skipped)
    }

    private fun derivePlugin(tmp: Path, sources: List<Pair<String, String>>): Derived {
        val dir = Files.createDirectories(tmp.resolve("plugin"))
        val files = sources.map { [name, text] -> Files.writeString(dir.resolve(name), text) }
        val out = KettleEmittedClasspath.fromFiles(dir, files, FEATURES)
        return Derived(listOf(out.classesDir), out.kettleWarnings + out.attribution.runtimeBacking.skipped)
    }

    /** Compiles all probes together, dropping the ones scalac rejects until the rest compile, then runs those. */
    private fun runScala(
        work: Path,
        cases: List<InteractionCase>,
        derived: Derived,
        kotlin: Map<String, String>,
    ): Map<String, Failure> {
        val runtime = Path.of(
            Class
                .forName("halotukozak.kettle.runtime.FutureContinuation")
                .protectionDomain.codeSource.location
                .toURI(),
        )
        // The suspend bridge of kettle-runtime reads `EmptyCoroutineContext` from the derived stdlib.
        val derivedStdlib = checkNotNull(System.getProperty("kettle.runtime.derivedStdlibJar"))
        val classpath = derived.classpath +
            listOf(ConsumerJarOracle.kotlinStdlibJar, runtime) +
            derivedStdlib.split(File.pathSeparator).map(Path::of)
        val probes = cases.flatMap { case ->
            InteractionSources.forms(case).map { form -> Triple(case, form, InteractionSources.probeName(case, form)) }
        }
        val pending = probes
            .associate { [case, form, probe] -> probe to InteractionSources.probe(case, form) }
            .toMutableMap()
        val rejected = mutableMapOf<String, String>()
        var round = 0
        var compiled: ScalaCompileResult
        while (true) {
            compiled =
                ScalaOracle.compile(pending.mapKeys { "${it.key}.scala" }, work.resolve("out${round++}"), classpath)
            if (compiled.success) break
            val errors = errorsByProbe(compiled.output)
            check(errors.isNotEmpty()) { "scalac failed without naming a probe:\n${compiled.output}" }
            errors.forEach { [probe, message] ->
                rejected[probe] = message
                pending.remove(probe)
            }
        }

        val failures = mutableMapOf<String, Failure>()
        for ([case, form, probe] in probes) {
            val call = "${case.name}/$form"
            val message = rejected[probe]
            if (message != null) {
                val refusal = derived.diagnostics.firstOrNull { case.name in it }
                failures[call] = if (refusal != null) {
                    Failure(
                        "refused",
                        refusal
                            .substringAfter(case.name)
                            .replace('|', '/')
                            .take(DETAIL)
                            .firstLine(),
                    )
                } else {
                    Failure("scalac", message)
                }
                continue
            }
            val result =
                runCatching { ScalaOracle.invokeObjectMethod(listOf(compiled.outDir) + classpath, probe, "run") }
            result.fold(
                onSuccess = { value ->
                    val expected = kotlin.getValue(call)
                    if (value != expected) failures[call] = Failure("mismatch", "Kotlin '$expected' Scala '$value'")
                },
                onFailure = { thrown ->
                    val cause = generateSequence(thrown) { it.cause }.last()
                    failures[call] =
                        Failure("runtime", "${cause.javaClass.simpleName}: ${cause.message}".take(DETAIL).firstLine())
                },
            )
        }
        return failures
    }

    /** A known-failures entry is one line; a trailing separator left by truncation is dropped. */
    private fun String.firstLine(): String = lineSequence().first().trimEnd(',', ' ')

    private fun errorsByProbe(output: String): Map<String, String> = output
        .split(Regex("(?m)^(?=-- )"))
        .mapNotNull { block ->
            val header = ERROR_HEADER.find(block) ?: return@mapNotNull null
            val message = block
                .lines()
                .dropWhile { '^' !in it }
                .drop(1)
                .map { it.substringAfter('|').trim() }
                .filter { it.isNotEmpty() && !it.startsWith("longer explanation") && !it.startsWith("----") }
                .joinToString(" ")
                .replace('|', '/')
                .replace(ERROR_COUNT, "")
            header.groupValues[2] to "${header.groupValues[1].trim()} $message".trim().take(DETAIL).firstLine()
        }.distinctBy { it.first }
        .toMap()

    private companion object {
        /** Every optional feature on, so that the matrix crosses them with the rest. */
        private val FEATURES = KettleFeatures(curriedInline = true)

        const val STRENGTH = 3
        const val DETAIL = 160
        val MODES = listOf("jar", "plugin")
        val ERROR_COUNT = Regex(" \\d+ errors? found$")
        val ERROR_HEADER = Regex("^-- (.*?)Error: \\S*?(Probe_[A-Za-z0-9_]+)\\.scala:\\d+")
    }
}
