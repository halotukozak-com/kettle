package dev.kettle.plugin.support

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotBeEmpty
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * The vendored real Arrow source, compiled ONCE per JVM through the real Kettle pipeline.
 *
 * Compiling real arrow-core source is by far the slowest operation in this repository's test suite, and
 * three Arrow acceptance test classes plus the whole-module smoke test all need the same output.
 * The result is cached in a JVM-lifetime temp directory, which is safe because the pipeline is
 * deterministic and every consumer treats the output as read-only.
 *
 * If [output]'s underlying `KettleEmittedClasspath.fromFiles` call ever throws (its own `check(result.success)`
 * guard firing), the vendored subset under `src/test/resources/arrow/` is incomplete or the pipeline
 * regressed — the fix belongs in the vendored tree / `ARROW-PIN.md`, or in production code, never in an
 * assertion that papers over this property throwing.
 */
object ArrowEmittedClasspath {
    /** JVM-lifetime scratch directory. NOT `@TempDir` — this cache must outlive any single test method. */
    private val tmpRoot = Files.createTempDirectory("kettle-arrow-emitted").also { dir ->
        Runtime.getRuntime().addShutdownHook(
            Thread {
                dir.toFile().deleteRecursively()
            },
        )
    }

    /** The emitted output: `classesDir` for a scalac `-classpath`, plus `files` and `kettleWarnings`. */
    val output: KettleEmittedOutput by lazy {
        KettleEmittedClasspath.fromFiles(tmpRoot, ArrowSourceFixture.sources())
    }

    /** Kettle warnings whose text names [simpleTypeName], e.g. every diagnostic mentioning `Either`. */
    fun warningsMentioning(simpleTypeName: String): List<String> = output.kettleWarnings.filter { simpleTypeName in it }

    /**
     * True when a `.tasty` file whose name is exactly `<name>.tasty` (at any package path) is present in the
     * emitted output — e.g. `emittedTasty("Either")` matches `arrow/core/Either.tasty`. A nested case class
     * (the companion-object-member model) does NOT get its own `.tasty` file — it lives inside its
     * outer's, so `emittedTasty("Left")` for `Either.Left` is deliberately expected to be `false`; see
     * `ArrowEitherAcceptanceTest`'s discovery test for the assertion this implies.
     */
    fun emittedTasty(name: String): Boolean = output.files.any { it.endsWith("/$name.tasty") }
}

/**
 * A single, diagnosable smoke check that the whole pipeline produced SOMETHING before any of the three
 * per-type Arrow acceptance test classes run their own, more specific discovery tests — a total pipeline
 * failure (e.g. a vendoring regression) surfaces here as one clear failure instead of three confusing ones
 * spread across unrelated test classes.
 */
class ArrowEmittedClasspathSmokeTest {
    @Test
    fun `the emitted output is non-empty and contains at least one arrow core tasty file`() {
        val out = ArrowEmittedClasspath.output
        withClue("expected a non-empty emitted output") { out.files.shouldNotBeEmpty() }
        withClue("expected at least one arrow/core/*.tasty file") {
            out.files.shouldExist { it.startsWith("arrow/core/") && it.endsWith(".tasty") }
        }
    }
}
