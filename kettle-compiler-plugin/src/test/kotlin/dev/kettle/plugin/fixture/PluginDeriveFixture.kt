package dev.kettle.plugin.fixture

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.ArrowEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedClasspath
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
) {
    companion {
        /** Parses a fixture folder's `setup.properties`. Required keys: `mode`
         *  (`new-plugin-derive`/`new-plugin-derive(derived-jar-mode)`), `expect`
         *  (`success`/`compile-error`/`crash`/`runtime-error`, case-insensitive). `entryPoint`
         *  (`fully.qualified.Object.method` -- split at the LAST `.`) is required unless `expect` is
         *  `compile-error`/`crash`. Optional: `scalaOptions` (space-separated, defaults to `-Werror`; a
         *  present-but-blank value parses to an empty list), `arrowCore` (`true`/`false`, defaults false).
         *  Also required: `description` (free text, one line). */
        fun parse(setupFile: Path): PluginDeriveFixtureSpec {
            val props = Properties()
            Files.newBufferedReader(setupFile).use(props::load)

            fun require(key: String): String = props.getProperty(key)?.trim()?.ifBlank { null }
                ?: error("$setupFile is missing required key '$key'")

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
    private fun deriveFor(dir: Path, spec: PluginDeriveFixtureSpec, tmp: Path): Path {
        if (spec.arrowCore) {
            return ArrowEmittedClasspath.output.classesDir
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
                out.classesDir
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
                derived.jar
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

        val derivedMain = deriveFor(dir, spec, tmp)
        log("[${dir.name}] derived classpath entry: $derivedMain")
        // Every pilot site needs real kotlin-stdlib on the classpath -- dotc forces full completion of a
        // referenced Kotlin stdlib type even without a direct call.
        val classpath = [derivedMain, ConsumerJarOracle.kotlinStdlibJar]
        val outDir = tmp.resolve("out")

        fun fail(message: String) = PluginDeriveFixtureResult(false, message, diagnostics.toString())

        fun pass() = PluginDeriveFixtureResult(true, "", diagnostics.toString())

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
