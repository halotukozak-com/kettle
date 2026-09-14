package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowSourceFixture
import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * **What this proves:** the pinned, vendored subset of REAL Arrow source (`ARROW-PIN.md`) is complete and
 * compiles under the pinned real kotlinc, from disk, through the same real-pipeline test harness
 * (`KettleCompilation`) every prior phase's acceptance tests already used — the load-bearing fixture asset
 * every other Phase 8 plan depends on existing.
 *
 * **What this does NOT prove:** anything about Kettle's TASTY output being correct, complete, or
 * runtime-executable for Arrow's declarations — 08-08 through 08-11 cover that. This class only proves the
 * vendored source is real, pinned, and survives the real compiler-plus-plugin pipeline without aborting.
 */
class ArrowSourceFixtureTest {
    @Test
    fun `the vendored arrow subset is non-empty and pinned`() {
        val sources = ArrowSourceFixture.sources()
        assertTrue(sources.size >= 4, "expected at least 4 vendored files, got ${sources.size}")
        assertTrue(sources.any { it.endsWith("Either.kt") }, "Either.kt missing from: $sources")
        assertTrue(sources.any { it.endsWith("Option.kt") }, "Option.kt missing from: $sources")
        assertTrue(sources.any { it.endsWith("Ior.kt") }, "Ior.kt missing from: $sources")
        val pin = ArrowSourceFixture.root.resolve("ARROW-PIN.md")
        assertTrue(Files.exists(pin), "ARROW-PIN.md missing next to the vendored tree: $pin")
        val pinText = Files.readString(pin)
        assertTrue(
            pinText.contains(ArrowSourceFixture.ARROW_TAG),
            "ARROW-PIN.md does not mention the pinned tag ${ArrowSourceFixture.ARROW_TAG}",
        )
    }

    @Test
    fun `the vendored arrow subset compiles under a real kotlinc from disk`(
        @TempDir tmp: Path,
    ) {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compileFiles(
                ArrowSourceFixture.sources(),
                workingDir = tmp.toFile(),
                outputDir = classesDir.toFile(),
            )
        assertTrue(
            result.success,
            "vendored Arrow source did not compile — fix the vendored subset (add the missing upstream " +
                "file to src/test/resources/arrow/ and record it in ARROW-PIN.md), not this assertion:\n" +
                result.messages,
        )
        assertTrue(
            Files.exists(classesDir.resolve("arrow/core/Either.class")),
            "expected a real Either.class under $classesDir",
        )
    }

    @Test
    fun `real arrow declarations reached kettle's IR extractor`(
        @TempDir tmp: Path,
    ) {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compileFiles(
                ArrowSourceFixture.sources(),
                workingDir = tmp.toFile(),
                outputDir = classesDir.toFile(),
            )
        assertTrue(result.success, "vendored Arrow source did not compile:\n" + result.messages)
        assertTrue(result.extractedModules.isNotEmpty(), "expected at least one extracted module")
        val files = result.extractedModules.flatMap { it.files }
        val eitherFile = files.singleOrNull { it.fileName == "Either.kt" }
        assertTrue(eitherFile != null, "Either.kt was not found among extracted files: ${files.map { it.fileName }}")
        val eitherClass = eitherFile!!.classes.singleOrNull { it.simpleName == "Either" }
        assertTrue(
            eitherClass != null,
            "Either class was not found among Either.kt's extracted classes: ${
                eitherFile.classes.map {
                    it.simpleName
                }
            }",
        )
        assertTrue(eitherClass!!.isSealed, "expected the real Kotlin Either to extract as sealed")
    }
}
