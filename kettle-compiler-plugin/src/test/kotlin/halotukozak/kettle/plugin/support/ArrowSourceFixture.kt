package halotukozak.kettle.plugin.support

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The pinned, vendored subset of REAL arrow-core source (Arrow tag 2.2.3) every Arrow test compiles.
 * Provenance and per-file upstream paths are recorded in `src/test/resources/arrow/ARROW-PIN.md`.
 *
 * This is the first non-synthetic Kotlin source this project has ever compiled: every earlier fixture was a
 * hand-written inline string.
 */
object ArrowSourceFixture {
    const val ARROW_TAG: String = "2.2.3"

    /** The vendored tree's root, resolved from the test classpath so it works from any working directory. */
    val root: Path = Paths.get(
        withClue("src/test/resources/arrow was not found on the test classpath") {
            ArrowSourceFixture::class.java.getResource("/arrow").shouldNotBeNull()
        }.toURI(),
    )

    /** Every vendored `.kt` file, sorted by path — the argument list for `KettleCompilation.compileFiles`. */
    fun sources(): List<Path> = Files.walk(root).use { stream ->
        stream
            .filter { it.toString().endsWith(".kt") }
            .sorted()
            .toList()
    }

    /** The vendored files whose path starts with `arrow/core/raise/` — the excluded Raise package. */
    fun raiseSources(): List<Path> = sources().filter {
        root
            .relativize(it)
            .toString()
            .replace('\\', '/')
            .startsWith("arrow/core/raise/")
    }

    /** [sources] minus [raiseSources] — used only for assertions about what SHOULD emit TASTY. */
    fun nonRaiseSources(): List<Path> = sources() - raiseSources().toSet()
}
