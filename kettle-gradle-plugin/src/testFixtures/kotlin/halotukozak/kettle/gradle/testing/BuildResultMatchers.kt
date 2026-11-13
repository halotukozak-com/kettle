package halotukozak.kettle.gradle.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.TaskOutcome

private fun BuildResult.describeOutcomeOf(path: String): String =
    task(path)?.outcome?.let { "was $it" } ?: "was absent from the build"

private fun BuildResult.outputBlock(): String = "build output:\n$output"

/** The build ran the task at [path] and it finished with [expected]; an absent task never matches. */
fun haveTaskOutcome(path: String, expected: TaskOutcome): Matcher<BuildResult> = Matcher { result ->
    MatcherResult(
        result.task(path)?.outcome == expected,
        { "task $path should have outcome $expected but ${result.describeOutcomeOf(path)}\n${result.outputBlock()}" },
        { "task $path should not have outcome $expected\n${result.outputBlock()}" },
    )
}

/** Asserts the task at [path] finished with [outcome]. */
@IgnorableReturnValue
fun BuildResult.shouldHaveTaskOutcome(path: String, outcome: TaskOutcome): BuildResult =
    apply { this should haveTaskOutcome(path, outcome) }

/** Asserts the task at [path] finished with [TaskOutcome.SUCCESS]. */
@IgnorableReturnValue
infix fun BuildResult.shouldHaveSucceeded(path: String): BuildResult = shouldHaveTaskOutcome(path, TaskOutcome.SUCCESS)

/** Asserts the task at [path] finished with [TaskOutcome.UP_TO_DATE]. */
@IgnorableReturnValue
infix fun BuildResult.shouldBeUpToDate(path: String): BuildResult = shouldHaveTaskOutcome(path, TaskOutcome.UP_TO_DATE)

/** Asserts the task at [path] finished with [TaskOutcome.FAILED]. */
@IgnorableReturnValue
infix fun BuildResult.shouldHaveFailedAt(path: String): BuildResult = shouldHaveTaskOutcome(path, TaskOutcome.FAILED)
