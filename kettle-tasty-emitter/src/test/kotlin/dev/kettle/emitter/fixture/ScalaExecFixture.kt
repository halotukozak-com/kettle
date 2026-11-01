package dev.kettle.emitter.fixture

import dev.kettle.testkit.FixtureDescription
import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test pure-Scala execution fixture: the folder's one `*.scala` file is compiled through
 * [ScalaOracle.compile] (real dotc, no Kettle derivation involved at all) and its entry point is invoked on a
 * real JVM; the returned value's `toString()` is compared against the folder's own `expected.check`. Covers
 * the handful of ground-truth tests that are neither AST-dump shaped ([TastyDumpFixture]) nor a Kotlin-library
 * consumer shaped (`ConsumerFixture` in `kettle-testkit`) -- a plain "real scalac accepts and executes this
 * native Scala construct" sanity check, e.g. confirming the compiler itself handles an f-bounded generic or
 * an opaque type the way a ground-truth measurement elsewhere in this module assumes.
 */
data class ScalaExecFixtureSpec(
    val entryPointFqn: String,
    val entryPointMethod: String,
    val scalaOptions: List<String>,
    /** Required free-text explanation of what this fixture proves -- the folder-fixture replacement for
     *  the KDoc a hand-written `@Test` method used to carry. Printed in diagnostics and the test's own
     *  display name; never parsed or matched against. */
    val description: String,
) {
    companion object {
        /** Parses a fixture folder's `setup.properties`. Required: `entryPoint`
         *  (`fully.qualified.Object.method` -- split at the LAST `.`), `description` (free text). Optional:
         *  `scalaOptions` (space-separated, defaults to `-Werror`). */
        fun parse(setupFile: Path): ScalaExecFixtureSpec {
            val props = Properties()
            Files.newBufferedReader(setupFile).use(props::load)

            fun require(key: String): String = props.getProperty(key)?.trim()?.ifBlank { null }
                ?: error("$setupFile is missing required key '$key'")

            val entryPoint = require("entryPoint")
            val lastDot = entryPoint.lastIndexOf('.')
            check(lastDot > 0) { "$setupFile's entryPoint '$entryPoint' must be 'fully.qualified.Object.method'" }

            return ScalaExecFixtureSpec(
                entryPointFqn = entryPoint.substring(0, lastDot),
                entryPointMethod = entryPoint.substring(lastDot + 1),
                scalaOptions = props
                    .getProperty("scalaOptions")
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    ?.filter { it.isNotBlank() } ?: ["-Werror"],
                description = FixtureDescription.parse(props, setupFile),
            )
        }
    }
}

data class ScalaExecFixtureResult(
    val passed: Boolean,
    val failureMessage: String,
    val diagnostics: String,
)

object ScalaExecFixtureRunner {
    /** Runs the fixture folder at [dir] (one `setup.properties`, exactly one `*.scala` file, and one
     *  `expected.check`) and returns the outcome. */
    fun run(dir: Path, tmp: Path): ScalaExecFixtureResult {
        val spec = ScalaExecFixtureSpec.parse(dir.resolve("setup.properties"))
        val expectedCheck = dir.resolve("expected.check").readText().trim()
        val scalaSources = Files.list(dir).use { stream ->
            stream.filter { it.extension == "scala" }.toList().associate { it.name to it.readText() }
        }
        check(scalaSources.size == 1) {
            "$dir must have exactly one .scala file, found ${scalaSources.keys}"
        }

        val diagnostics = StringBuilder()

        fun log(line: String) {
            diagnostics.appendLine(line)
        }

        fun fail(message: String) = ScalaExecFixtureResult(false, message, diagnostics.toString())

        fun pass() = ScalaExecFixtureResult(true, "", diagnostics.toString())
        log("[${dir.name}] description: ${spec.description}")

        val out = tmp.resolve("out")
        val compileResult = ScalaOracle.compile(scalaSources, out, options = spec.scalaOptions)
        log("[${dir.name}] compile success=${compileResult.success}")
        log("[${dir.name}] compile output:\n${compileResult.output}")
        if (!compileResult.success) {
            return fail("expected the fixture source to compile but it failed:\n${compileResult.output}")
        }

        val actual = ScalaOracle.invokeObjectMethod([out], spec.entryPointFqn, spec.entryPointMethod).toString()
        log("[${dir.name}] actual: $actual")
        log("[${dir.name}] expected: $expectedCheck")
        return if (actual != expectedCheck) {
            fail("actual output did not match expected.check.\nexpected: $expectedCheck\nactual:   $actual")
        } else {
            pass()
        }
    }

    /** Lists every fixture subdirectory directly under [root] (one level, each containing its own
     *  `setup.properties`), sorted by name for stable test-report ordering. */
    fun discover(root: Path): List<Path> {
        if (!Files.isDirectory(root)) return []
        return Files.list(root).use { stream ->
            stream
                .filter { Files.isDirectory(it) && Files.exists(it.resolve("setup.properties")) }
                .sorted(compareBy { it.name })
                .toList()
        }
    }
}
