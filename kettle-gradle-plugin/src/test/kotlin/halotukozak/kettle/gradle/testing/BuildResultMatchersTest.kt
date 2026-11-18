package halotukozak.kettle.gradle.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.BuildTask
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import java.io.BufferedReader
import java.io.StringReader

class BuildResultMatchersTest {
    private fun buildOf(vararg outcomes: Pair<String, TaskOutcome>): BuildResult = object : BuildResult {
        private val tasks: List<BuildTask> = outcomes.map { (path, outcome) ->
            object : BuildTask {
                override fun getPath(): String = path

                override fun getOutcome(): TaskOutcome = outcome
            }
        }

        override fun getOutput(): String = "BUILD OUTPUT MARKER"

        override fun getOutputReader(): BufferedReader = BufferedReader(StringReader(output))

        override fun getTasks(): List<BuildTask> = tasks

        override fun tasks(outcome: TaskOutcome): List<BuildTask> = tasks.filter { it.outcome == outcome }

        override fun taskPaths(outcome: TaskOutcome): List<String> = tasks(outcome).map { it.path }

        override fun task(path: String): BuildTask? = tasks.firstOrNull { it.path == path }
    }

    @Test
    fun `shouldHaveSucceeded returns the build when the task succeeded`() {
        val build = buildOf(":compileScala" to TaskOutcome.SUCCESS)

        build shouldHaveSucceeded ":compileScala" shouldEqual build
    }

    @Test
    fun `shouldHaveSucceeded fails naming the task, the actual outcome and the build output`() {
        val build = buildOf(":compileScala" to TaskOutcome.FAILED)

        val error = shouldThrow<AssertionError> { build shouldHaveSucceeded ":compileScala" }

        error.message.orEmpty() shouldContain
            "task :compileScala should have outcome SUCCESS but was FAILED\nbuild output:\nBUILD OUTPUT MARKER"
    }

    @Test
    fun `shouldHaveSucceeded fails when the task is absent from the build`() {
        val build = buildOf(":compileKotlin" to TaskOutcome.SUCCESS)

        val error = shouldThrow<AssertionError> { build shouldHaveSucceeded ":compileScala" }

        error.message.orEmpty() shouldContain
            "task :compileScala should have outcome SUCCESS but was absent from the build"
    }

    @Test
    fun `shouldBeUpToDate accepts UP_TO_DATE and rejects SUCCESS`() {
        val build = buildOf(":a" to TaskOutcome.UP_TO_DATE, ":b" to TaskOutcome.SUCCESS)

        build shouldBeUpToDate ":a" shouldEqual build

        val error = shouldThrow<AssertionError> { build shouldBeUpToDate ":b" }

        error.message.orEmpty() shouldContain "task :b should have outcome UP_TO_DATE but was SUCCESS"
    }

    @Test
    fun `shouldHaveFailedAt accepts FAILED and rejects SUCCESS`() {
        val build = buildOf(":a" to TaskOutcome.FAILED, ":b" to TaskOutcome.SUCCESS)

        build shouldHaveFailedAt ":a" shouldEqual build

        val error = shouldThrow<AssertionError> { build shouldHaveFailedAt ":b" }

        error.message.orEmpty() shouldContain "task :b should have outcome FAILED but was SUCCESS"
    }

    @Test
    fun `shouldHaveTaskOutcome accepts any named outcome`() {
        val build = buildOf(":a" to TaskOutcome.FROM_CACHE)

        build.shouldHaveTaskOutcome(":a", TaskOutcome.FROM_CACHE) shouldEqual build
    }
}
