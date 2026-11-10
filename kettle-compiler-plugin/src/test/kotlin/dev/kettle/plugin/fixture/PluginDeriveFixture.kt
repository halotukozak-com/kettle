package dev.kettle.plugin.fixture

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.ArrowEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.plugin.support.compilePlainFixtureJar
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.FixtureDescription
import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test fixture for deriving literal, inline Kotlin source through the real Kettle
 * compiler-plugin pipeline (IR-plugin mode) or the production [DerivedJarAssembler] metadata path
 * (derived-jar mode), compiling a real `.scala` consumer in the same folder against the result, and
 * comparing it against the folder's own `expected.check` -- the sibling of `ConsumerFixture`
 * (`kettle-testkit`) for the shape neither it nor `TastyDumpFixture` can express: the Kotlin SOURCE
 * itself, not a pre-built library jar, is what must be derived.
 */
enum class PluginDeriveMode { IR_PLUGIN, DERIVED_JAR }

enum class PluginDeriveExpect {
    /** Compiles and runs clean; the entry point's return value (via `toString()`) must equal `expected.check`'s content. */
    SUCCESS,

    /** Compilation itself must fail (a plain `-Werror` diagnostic, not a compiler crash); `expected.check`'s
     *  content must appear as a substring of the compiler's diagnostic output. */
    COMPILE_ERROR,

    /** Compilation must throw (a real scalac internal-compiler-assertion crash); `expected.check`'s content
     *  must appear as a substring of `"<cause class>: <cause message>"`. */
    CRASH,

    /** Compiles clean, but invoking the entry point throws; `expected.check`'s content must appear as a
     *  substring of the thrown exception's own full cause chain, rendered as `"<class>: <message>"` entries
     *  joined by `" <- "`. Distinct from [CRASH], which is scalac itself throwing during compilation. */
    RUNTIME_ERROR,
}

data class PluginDeriveFixtureSpec(
    val mode: PluginDeriveMode,
    val entryPointFqn: String?,
    val entryPointMethod: String?,
    val expect: PluginDeriveExpect,
    val scalaOptions: List<String>,
    /** When true, the derivation step is skipped entirely and [ArrowEmittedClasspath.output]'s
     *  JVM-lifetime-cached real arrow-core derivation is used instead -- re-deriving real arrow-core per
     *  fixture folder would make the slowest operation in the test suite scale per-folder. */
    val arrowCore: Boolean,
    val description: String,
    val emitChecks: EmitChecks,
) {
    companion {
        private val KNOWN_KEYS = [
            "mode", "expect", "entryPoint", "scalaOptions", "arrowCore", "description",
            "emitChecks", "runtimeBackingSkipScope", "noWarningsMentioning", "expectClassWithoutTasty",
        ]

        /** Parses a fixture folder's `setup.properties`. Required keys: `mode`
         *  (`new-plugin-derive`/`new-plugin-derive(derived-jar-mode)`), `expect`
         *  (`success`/`compile-error`/`crash`/`runtime-error`, case-insensitive). `entryPoint`
         *  (`fully.qualified.Object.method` -- split at the LAST `.`) is required unless `expect` is
         *  `compile-error`/`crash`. Optional: `scalaOptions` (space-separated, defaults to `-Werror`; a
         *  present-but-blank value parses to an empty list), `arrowCore` (`true`/`false`, defaults false).
         *  Also required: `description` (free text, one line). Optional emit-time checks: see [EmitChecks]. */
        fun parse(setupFile: Path): PluginDeriveFixtureSpec {
            val props = Properties()
            Files.newBufferedReader(setupFile).use(props::load)

            fun require(key: String): String = props.getProperty(key)?.trim()?.ifBlank { null }
                ?: error("$setupFile is missing required key '$key'")

            val unknownKeys = props.stringPropertyNames() - KNOWN_KEYS.toSet()
            check(unknownKeys.isEmpty()) { "$setupFile has unknown key(s) $unknownKeys; known keys: $KNOWN_KEYS" }

            val mode = when (require("mode")) {
                "new-plugin-derive" -> PluginDeriveMode.IR_PLUGIN
                "new-plugin-derive(derived-jar-mode)" -> PluginDeriveMode.DERIVED_JAR
                else -> error(
                    "$setupFile's mode must be 'new-plugin-derive' or 'new-plugin-derive(derived-jar-mode)'",
                )
            }
            val expect = when (require("expect").lowercase()) {
                "success" -> PluginDeriveExpect.SUCCESS
                "compile-error" -> PluginDeriveExpect.COMPILE_ERROR
                "crash" -> PluginDeriveExpect.CRASH
                "runtime-error" -> PluginDeriveExpect.RUNTIME_ERROR
                else -> error("$setupFile's expect must be success|compile-error|crash|runtime-error")
            }
            val entryPoint = props.getProperty("entryPoint")?.trim()?.ifBlank { null }
            val [entryPointFqn, entryPointMethod] = if (entryPoint != null) {
                val lastDot = entryPoint.lastIndexOf('.')
                check(lastDot > 0) { "$setupFile's entryPoint '$entryPoint' must be 'fully.qualified.Object.method'" }
                entryPoint.substring(0, lastDot) to entryPoint.substring(lastDot + 1)
            } else {
                check(expect == PluginDeriveExpect.COMPILE_ERROR || expect == PluginDeriveExpect.CRASH) {
                    "$setupFile is missing required key 'entryPoint' (only optional when expect is compile-error/crash)"
                }
                null to null
            }

            return PluginDeriveFixtureSpec(
                mode = mode,
                entryPointFqn = entryPointFqn,
                entryPointMethod = entryPointMethod,
                expect = expect,
                scalaOptions = props
                    .getProperty("scalaOptions")
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    ?.filter { it.isNotBlank() } ?: ["-Werror"],
                arrowCore = props.getProperty("arrowCore")?.trim()?.toBoolean() ?: false,
                description = FixtureDescription.parse(props, setupFile),
                emitChecks = EmitChecks.parse(props, setupFile),
            )
        }
    }
}

/** What a derivation produced, as far as emit-time checks can observe it; a `null` channel is not observable
 *  in that mode and any check that needs it fails loudly instead of passing vacuously. */
data class EmitObservation(
    /** Kettle's own diagnostics (compiler messages containing `Kettle:`). */
    val kettleWarnings: List<String>?,
    /** Runtime-backing skip entries from the attribution pass. */
    val runtimeBackingSkips: List<String>,
    /** Relative paths of every emitted file, e.g. `p/Anno.class`. */
    val files: List<String>?,
)

/**
 * The opt-in, per-fixture emit-time checks a `setup.properties` can declare (plus an optional
 * `expected.warnings` sibling file), restoring the assertions on the derivation step itself that a
 * hand-written acceptance test made right after emitting and before compiling any consumer.
 */
data class EmitChecks(
    val noKettleWarnings: Boolean,
    val noRuntimeBackingSkips: Boolean,
    /** When set, [noRuntimeBackingSkips] only considers skip entries containing this text. */
    val runtimeBackingSkipScope: String?,
    /** No Kettle warning may contain any of these texts. */
    val noWarningsMentioning: List<String>,
    /** Fully-qualified class names whose `.class` must be emitted and whose `.tasty` must not. */
    val classesWithoutTasty: List<String>,
    /** One entry per expected Kettle warning; every text in an entry must appear in exactly one distinct warning. */
    val expectedWarnings: List<List<String>>,
) {
    fun violations(observation: EmitObservation): List<String> {
        val found = mutableListOf<String>()
        val needsWarnings = noKettleWarnings || noWarningsMentioning.isNotEmpty() || expectedWarnings.isNotEmpty()
        val warnings = if (needsWarnings) {
            checkNotNull(observation.kettleWarnings) { "this fixture's mode does not expose Kettle warnings" }
        } else {
            []
        }
        if (noKettleWarnings && warnings.isNotEmpty()) {
            found += "expected no Kettle warnings; got: $warnings"
        }
        if (noRuntimeBackingSkips) {
            val skips = observation.runtimeBackingSkips.filter { runtimeBackingSkipScope == null || runtimeBackingSkipScope in it }
            if (skips.isNotEmpty()) found += "expected no runtime-backing skips; got: $skips"
        }
        for (text in noWarningsMentioning) {
            val mentioning = warnings.filter { text in it }
            if (mentioning.isNotEmpty()) found += "'$text' must not be mentioned by a Kettle warning; got: $mentioning"
        }
        if (classesWithoutTasty.isNotEmpty()) {
            val files = checkNotNull(observation.files) { "this fixture's mode does not expose emitted files" }
            for (fqn in classesWithoutTasty) {
                val path = fqn.replace('.', '/')
                if ("$path.class" !in files) found += "expected $path.class to be emitted; got: $files"
                if ("$path.tasty" in files) found += "expected no $path.tasty; got: $files"
            }
        }
        if (expectedWarnings.isNotEmpty()) {
            if (warnings.size != expectedWarnings.size) {
                found += "expected exactly ${expectedWarnings.size} Kettle warning(s); got ${warnings.size}: $warnings"
            }
            val matchedIndices = mutableSetOf<Int>()
            for (expected in expectedWarnings) {
                val matches = warnings.indices.filter { index -> expected.all { it in warnings[index] } }
                if (matches.size == 1) {
                    matchedIndices += matches.single()
                } else {
                    found += "expected exactly one Kettle warning containing all of $expected; ${matches.size} matched in: $warnings"
                }
            }
            if (matchedIndices.size != expectedWarnings.size && found.none { "exactly one Kettle warning containing" in it }) {
                found += "two expected-warning entries matched the same Kettle warning: $warnings"
            }
        }
        return found
    }

    companion {
        val NONE = EmitChecks(false, false, null, [], [], [])

        private val CHECK_TOKENS = ["no-kettle-warnings", "no-runtime-backing-skips"]

        /** Parses the optional emit keys of [props] (read from [setupFile]) and the sibling `expected.warnings`
         *  file, if present (blank-line separated paragraphs, one per expected warning, one required text per
         *  line). Unknown `emitChecks` tokens fail fast. */
        fun parse(props: Properties, setupFile: Path): EmitChecks {
            fun list(key: String): List<String> = props.getProperty(key)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() } ?: []

            val tokens = list("emitChecks")
            val unknown = tokens - CHECK_TOKENS.toSet()
            check(unknown.isEmpty()) { "$setupFile's emitChecks has unknown token(s) $unknown; known: $CHECK_TOKENS" }
            val scope = props.getProperty("runtimeBackingSkipScope")?.trim()?.ifBlank { null }
            check(scope == null || "no-runtime-backing-skips" in tokens) {
                "$setupFile sets runtimeBackingSkipScope without emitChecks=no-runtime-backing-skips"
            }
            val warningsFile = setupFile.resolveSibling("expected.warnings")
            val expectedWarnings = if (Files.exists(warningsFile)) {
                warningsFile
                    .readText()
                    .split(Regex("\\R\\s*\\R"))
                    .map { paragraph -> paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() } }
                    .filter { it.isNotEmpty() }
            } else {
                []
            }
            check(expectedWarnings.isEmpty() || "no-kettle-warnings" !in tokens) {
                "$setupFile combines emitChecks=no-kettle-warnings with an expected.warnings file"
            }
            return EmitChecks(
                noKettleWarnings = "no-kettle-warnings" in tokens,
                noRuntimeBackingSkips = "no-runtime-backing-skips" in tokens,
                runtimeBackingSkipScope = scope,
                noWarningsMentioning = list("noWarningsMentioning"),
                classesWithoutTasty = list("expectClassWithoutTasty"),
                expectedWarnings = expectedWarnings,
            )
        }
    }
}

data class PluginDeriveFixtureResult(
    val passed: Boolean,
    /** Human-readable failure explanation, empty when [passed]. */
    val failureMessage: String,
    /** Full diagnostic transcript (compiler output, derivation report, etc.) -- always printed by the
     *  caller, pass or fail, so a red run never destroys its own evidence. */
    val diagnostics: String,
)

object PluginDeriveFixtureRunner {
    /**
     * Derives [dir]'s literal Kotlin source per [spec] and returns the single classpath entry (a
     * `classesDir` for [PluginDeriveMode.IR_PLUGIN]/[arrowCore], a jar for [PluginDeriveMode.DERIVED_JAR]) a
     * real `scalac` can consume.
     */
    private data class Derivation(val classpathEntry: Path, val observation: EmitObservation)

    private fun KettleEmittedOutput.observe() = EmitObservation(kettleWarnings, attribution.runtimeBacking.skipped, files)

    private fun deriveFor(dir: Path, spec: PluginDeriveFixtureSpec, tmp: Path): Derivation {
        if (spec.arrowCore) {
            val output = ArrowEmittedClasspath.output
            return Derivation(output.classesDir, output.observe())
        }
        val ktFiles = Files.list(dir).use { stream ->
            stream.filter { it.extension == "kt" }.sorted(compareBy { it.name }).toList()
        }
        check(ktFiles.isNotEmpty()) { "$dir has no .kt source files" }
        return when (spec.mode) {
            PluginDeriveMode.IR_PLUGIN -> {
                val out = if (ktFiles.size == 1) {
                    val only = ktFiles.single()
                    KettleEmittedClasspath.from(tmp, only.name to only.readText())
                } else {
                    val written = ktFiles.map { file ->
                        val dest = tmp.resolve(file.name)
                        Files.writeString(dest, file.readText())
                        dest
                    }
                    KettleEmittedClasspath.fromFiles(tmp, written)
                }
                Derivation(out.classesDir, out.observe())
            }

            PluginDeriveMode.DERIVED_JAR -> {
                check(ktFiles.size == 1) {
                    "$dir: derived-jar-mode requires exactly one .kt file, found ${ktFiles.map { it.name }}"
                }
                val ktFile = ktFiles.single()
                val plainJar = compilePlainFixtureJar(tmp, ktFile.name, ktFile.readText())
                val derived = DerivedJarAssembler.assemble(
                    plainJar = plainJar,
                    classpath = [ConsumerJarOracle.kotlinStdlibJar],
                    workRoot = tmp.resolve("derive"),
                    outJar = tmp.resolve("derived.jar"),
                )
                Derivation(derived.jar, EmitObservation(null, derived.report.runtimeBacking.skipped, null))
            }
        }
    }

    /**
     * Runs the fixture folder at [dir] (must contain exactly one `setup.properties`, one or more `*.kt`
     * files -- unless `arrowCore=true` -- one or more `*.scala` files, and one `expected.check`) and
     * returns the outcome. Never throws for an expected [PluginDeriveExpect.CRASH]/[PluginDeriveExpect.RUNTIME_ERROR]
     * fixture -- the throw itself is part of the expected, asserted outcome.
     */
    fun run(dir: Path, tmp: Path): PluginDeriveFixtureResult {
        val spec = PluginDeriveFixtureSpec.parse(dir.resolve("setup.properties"))
        val expectedCheck = dir.resolve("expected.check").readText().trim()
        val scalaSources = Files.list(dir).use { stream ->
            stream.filter { it.extension == "scala" }.toList().associate { it.name to it.readText() }
        }
        check(scalaSources.isNotEmpty()) { "$dir has no .scala source files" }

        val diagnostics = StringBuilder()

        fun log(line: String) {
            diagnostics.appendLine(line)
        }
        log("[${dir.name}] description: ${spec.description}")

        val derivation = deriveFor(dir, spec, tmp)
        val derivedMain = derivation.classpathEntry
        log("[${dir.name}] derived classpath entry: $derivedMain")
        val emitViolations = spec.emitChecks.violations(derivation.observation)
        // Every pilot site needs real kotlin-stdlib on the classpath -- dotc forces full completion of a
        // referenced Kotlin stdlib type even without a direct call.
        val classpath = [derivedMain, ConsumerJarOracle.kotlinStdlibJar]
        val outDir = tmp.resolve("out")

        fun fail(message: String) = PluginDeriveFixtureResult(false, message, diagnostics.toString())

        fun pass() = PluginDeriveFixtureResult(true, "", diagnostics.toString())

        if (emitViolations.isNotEmpty()) {
            return fail("emit-time checks failed:\n" + emitViolations.joinToString("\n"))
        }

        return when (spec.expect) {
            PluginDeriveExpect.SUCCESS -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, classpath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (!compiled.success) {
                    return fail("expected compilation to succeed but it failed:\n${compiled.output}")
                }
                val actual = ScalaOracle
                    .invokeObjectMethod(
                        [outDir] + classpath,
                        requireNotNull(spec.entryPointFqn),
                        requireNotNull(spec.entryPointMethod),
                    ).toString()
                    .trim()
                log("[${dir.name}] actual: $actual")
                log("[${dir.name}] expected: $expectedCheck")
                if (actual != expectedCheck) {
                    fail("actual output did not match expected.check.\nexpected: $expectedCheck\nactual:   $actual")
                } else {
                    pass()
                }
            }

            PluginDeriveExpect.COMPILE_ERROR -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, classpath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (compiled.success) {
                    return fail("expected compilation to fail (a plain diagnostic) but it succeeded")
                }
                if (expectedCheck !in compiled.output) {
                    fail(
                        "compiler diagnostic output did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual output:\n${compiled.output}",
                    )
                } else {
                    pass()
                }
            }

            PluginDeriveExpect.CRASH -> {
                val thrown = runCatching {
                    ScalaOracle.compile(scalaSources, outDir, classpath, spec.scalaOptions)
                }.exceptionOrNull()
                    ?: return fail(
                        "expected compilation to throw (a real scalac internal-compiler-assertion crash) but it returned normally",
                    )
                val cause = thrown.cause ?: thrown
                val actual = "${cause.javaClass.name}: ${cause.message}"
                log("[${dir.name}] thrown: ${thrown.javaClass.name}: ${thrown.message}")
                log("[${dir.name}] cause: $actual")
                if (expectedCheck !in actual) {
                    fail(
                        "crash cause text did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual cause: $actual",
                    )
                } else {
                    pass()
                }
            }

            PluginDeriveExpect.RUNTIME_ERROR -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, classpath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (!compiled.success) {
                    return fail("expected compilation to succeed but it failed:\n${compiled.output}")
                }
                val thrown = runCatching {
                    ScalaOracle.invokeObjectMethod(
                        [outDir] + classpath,
                        requireNotNull(spec.entryPointFqn),
                        requireNotNull(spec.entryPointMethod),
                    )
                }.exceptionOrNull()
                    ?: return fail("expected real JVM execution to throw but it returned normally")
                val chainText = generateSequence(thrown) { it.cause }
                    .joinToString(" <- ") { "${it.javaClass.name}: ${it.message}" }
                log("[${dir.name}] cause chain: $chainText")
                if (expectedCheck !in chainText) {
                    fail(
                        "thrown exception's cause chain did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual chain: $chainText",
                    )
                } else {
                    pass()
                }
            }
        }
    }

    /** Lists every fixture subdirectory directly under [root] (one level, each containing its own
     *  `setup.properties`), sorted by name for stable test-report ordering. */
    fun discover(root: Path): List<Path> =
        if (!Files.isDirectory(root)) []
        else Files.list(root).use { stream ->
            stream
                .filter { Files.isDirectory(it) && Files.exists(it.resolve("setup.properties")) }
                .sorted(compareBy { it.name })
                .toList()
        }
}
