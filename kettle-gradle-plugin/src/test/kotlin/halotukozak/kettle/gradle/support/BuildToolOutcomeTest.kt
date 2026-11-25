package halotukozak.kettle.gradle.support

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.opentest4j.TestAbortedException
import java.nio.file.Files
import java.nio.file.Path

class BuildToolOutcomeTest {
    private fun lines(
        dir: Path,
        tool: String,
        artifact: String
    ): List<String> = Files.readAllLines(dir.resolve("$tool-$artifact.tsv"))

    @Test
    fun `a body that succeeds writes one ok line per artifact and returns the body value`(
        @TempDir dir: Path
    ) {
        val value = BuildToolOutcome.record("gradle", ["arrow-core", "arrow-fx-coroutines"], "2.3.0", dir) { 42 }

        value shouldEqual 42
        lines(dir, "gradle", "arrow-core") shouldContainExactly ["gradle\tarrow-core\t2.3.0\tok\t-\t-"]
        lines(dir, "gradle", "arrow-fx-coroutines") shouldContainExactly
            ["gradle\tarrow-fx-coroutines\t2.3.0\tok\t-\t-"]
    }

    @Test
    fun `a throwing body writes one failed line before the original exception is rethrown unchanged`(
        @TempDir dir: Path,
    ) {
        val original = AssertionError("sbt run failed (exit=1)\nsecond line")

        val thrown = shouldThrow<AssertionError> {
            BuildToolOutcome.record("sbt", ["arrow-core"], "2.3.0", dir) { throw original }
        }

        (thrown === original) shouldEqual true
        lines(dir, "sbt", "arrow-core") shouldContainExactly
            ["sbt\tarrow-core\t2.3.0\tfailed\trun\tsbt run failed (exit=1)"]
    }

    @Test
    fun `the cause comes from the closed list and defaults to other with the first message line as detail`(
        @TempDir dir: Path,
    ) {
        val messages = mapOf(
            "Could not resolve io.arrow-kt:arrow-fx-coroutines:2.3.0" to "resolve",
            "[error] (update) sbt.librarymanagement.ResolveException: unresolved dependency: io.arrow-kt#x;2.3.0" to
                "resolve",
            "Failed to transform arrow-core-jvm-2.3.0.jar to match attributes" to "derive",
            "Kettle derive failed for arrow-core" to "derive",
            "Execution failed for task ':compileScala'." to "scala-compile",
            "sbt compile failed (exit=1)" to "scala-compile",
            "sbt run failed (exit=1)" to "run",
            "expected 'KETTLE-SBT-ARROW-SECOND=x' in the run output" to "run",
            "mill probe.run failed (exit=1, timedOut=true)" to "timeout",
            "something nobody anticipated" to "other",
        )

        for ([message, cause] in messages) {
            val artifact = "a-$cause-${message.hashCode()}"
            shouldThrow<IllegalStateException> {
                BuildToolOutcome.record("mill", [artifact], "2.3.0", dir) { throw IllegalStateException(message) }
            }
            lines(dir, "mill", artifact) shouldContainExactly
                ["mill\t$artifact\t2.3.0\tfailed\t$cause\t${message.lines().first()}"]
        }
    }

    @Test
    fun `every cause label comes from the closed list`() {
        BuildToolOutcome.CAUSES shouldContainExactly
            ["resolve", "derive", "scala-compile", "run", "timeout", "other"]
    }

    @Test
    fun `an absent launcher writes launcher-missing and aborts the test as an assumption failure`(
        @TempDir dir: Path,
    ) {
        shouldThrow<TestAbortedException> {
            BuildToolOutcome
                .launcherMissing("sbt", ["arrow-core", "arrow-fx-coroutines"], "2.3.0", dir, "kettle.sbtLauncher")
        }

        lines(dir, "sbt", "arrow-core") shouldContainExactly
            ["sbt\tarrow-core\t2.3.0\tlauncher-missing\t-\tkettle.sbtLauncher"]
        lines(dir, "sbt", "arrow-fx-coroutines") shouldContainExactly
            ["sbt\tarrow-fx-coroutines\t2.3.0\tlauncher-missing\t-\tkettle.sbtLauncher"]
    }

    @Test
    fun `a tab or newline inside the detail never splits the line`(
        @TempDir dir: Path
    ) {
        shouldThrow<RuntimeException> {
            BuildToolOutcome.record("gradle", ["arrow-core"], "2.3.0", dir) { throw RuntimeException("a\tb\nc") }
        }

        lines(dir, "gradle", "arrow-core") shouldContainExactly ["gradle\tarrow-core\t2.3.0\tfailed\tother\ta b"]
    }
}
