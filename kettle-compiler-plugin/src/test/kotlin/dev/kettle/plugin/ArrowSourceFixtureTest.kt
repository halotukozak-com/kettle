package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowSourceFixture
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveAtLeastSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * **What this proves:** the pinned, vendored subset of REAL Arrow source (`ARROW-PIN.md`) is complete and
 * compiles under the pinned real kotlinc, from disk, through the same real-pipeline test harness
 * (`KettleCompilation`) every other acceptance test already uses — the load-bearing fixture asset every
 * Arrow-based test depends on existing.
 *
 * **What this does NOT prove:** anything about Kettle's TASTY output being correct, complete, or
 * runtime-executable for Arrow's declarations — other acceptance tests cover that. This class only proves
 * the vendored source is real, pinned, and survives the real compiler-plus-plugin pipeline without
 * aborting.
 */
class ArrowSourceFixtureTest {
    @Test
    fun `the vendored arrow subset is non-empty and pinned`() {
        val sources = ArrowSourceFixture.sources()
        withClue("expected at least 4 vendored files") { sources shouldHaveAtLeastSize 4 }
        withClue("Either.kt missing") { sources.shouldExist { it.endsWith("Either.kt") } }
        withClue("Option.kt missing") { sources.shouldExist { it.endsWith("Option.kt") } }
        withClue("Ior.kt missing") { sources.shouldExist { it.endsWith("Ior.kt") } }
        val pin = ArrowSourceFixture.root.resolve("ARROW-PIN.md")
        withClue("ARROW-PIN.md missing next to the vendored tree: $pin") { Files.exists(pin).shouldBeTrue() }
        val pinText = Files.readString(pin)
        withClue("ARROW-PIN.md does not mention the pinned tag") { pinText shouldContain ArrowSourceFixture.ARROW_TAG }
    }

    @Test
    fun `the vendored arrow subset compiles under a real kotlinc from disk`(
        @TempDir tmp: Path,
    ) {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compileFiles(
            ArrowSourceFixture.sources(),
            workingDir = tmp.toFile(),
            outputDir = classesDir.toFile(),
        )
        withClue(
            "vendored Arrow source did not compile — fix the vendored subset (add the missing upstream " +
                "file to src/test/resources/arrow/ and record it in ARROW-PIN.md), not this assertion:\n" +
                result.messages,
        ) {
            result.success.shouldBeTrue()
        }
        withClue("expected a real Either.class under $classesDir") {
            Files.exists(classesDir.resolve("arrow/core/Either.class")).shouldBeTrue()
        }
    }

    @Test
    fun `real arrow declarations reached kettle's IR extractor`(
        @TempDir tmp: Path,
    ) {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compileFiles(
            ArrowSourceFixture.sources(),
            workingDir = tmp.toFile(),
            outputDir = classesDir.toFile(),
        )
        withClue("vendored Arrow source did not compile:\n" + result.messages) { result.success.shouldBeTrue() }
        withClue("expected at least one extracted module") { result.extractedModules.shouldNotBeEmpty() }
        val files = result.extractedModules.flatMap { it.files }
        val eitherFile = withClue("Either.kt was not found among extracted files: ${files.map { it.fileName }}") {
            files.singleOrNull { it.fileName == NES("Either.kt") }.shouldNotBeNull()
        }
        val eitherClasses = eitherFile.classes
        val eitherClass = withClue(
            "Either class was not found among Either.kt's extracted classes: ${eitherClasses.map { it.simpleName }}",
        ) {
            eitherFile.classes.singleOrNull { it.simpleName == NES("Either") }.shouldNotBeNull()
        }
        withClue("expected the real Kotlin Either to extract as sealed") { eitherClass.isSealed.shouldBeTrue() }
    }
}
