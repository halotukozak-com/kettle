package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.ArrowSourceFixture
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveAtLeastSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * **What this proves:** the pinned subset of REAL Arrow source (`arrow-sources.manifest`) is complete and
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
    fun `the pinned arrow subset is non-empty`() {
        val sources = ArrowSourceFixture.sources()
        sources shouldHaveAtLeastSize 4
        sources.shouldExist { it.endsWith("Either.kt") }
        sources.shouldExist { it.endsWith("Option.kt") }
        sources.shouldExist { it.endsWith("Ior.kt") }
    }

    @Test
    fun `the generated file set equals the manifest`() {
        val generated = ArrowSourceFixture.sources().map {
            ArrowSourceFixture.root
                .relativize(it)
                .toString()
                .replace('\\', '/')
        }
        generated.sorted() shouldEqual ArrowSourceFixture.manifestPaths().sorted()
    }

    @Test
    fun `the pin tag is recorded in the generated provenance file`() {
        val provenance = ArrowSourceFixture.root.resolve("PROVENANCE.txt")
        withClue("provenance file missing: $provenance") { Files.exists(provenance).shouldBeTrue() }
        Files.readString(provenance) shouldContain "tag: ${ArrowSourceFixture.ARROW_TAG}"
    }

    @Test
    fun `a manifest row without a generated file is reported by name`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("arrow/core"))
        Files.writeString(tmp.resolve("arrow/core/Either.kt"), "")
        val failure = shouldThrow<IllegalStateException> {
            ArrowSourceFixture.verifyRows(tmp, listOf("arrow/core/Either.kt", "arrow/core/Missing.kt"))
        }
        failure.message shouldContain "arrow/core/Missing.kt"
    }

    @Test
    fun `a missing system property fails and names the gradle task`() {
        val failure =
            shouldThrow<IllegalStateException> { ArrowSourceFixture.requiredProperty("kettle.noSuchProperty") }
        failure.message shouldContain ":kettle-compiler-plugin:prepareArrowSources"
    }

    @Test
    fun `the pinned arrow subset compiles under a real kotlinc from disk`(
        @TempDir tmp: Path,
    ) {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compileFiles(
            ArrowSourceFixture.sources(),
            workingDir = tmp.toFile(),
            outputDir = classesDir.toFile(),
        )
        withClue(
            "pinned Arrow source did not compile — fix the subset (add the missing upstream " +
                "file to arrow-sources.manifest), not this assertion:\n" +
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
        result.shouldCompile()
        result.extractedModules.shouldNotBeEmpty()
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
        eitherClass.isSealed.shouldBeTrue()
    }
}
