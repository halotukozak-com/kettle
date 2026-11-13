package halotukozak.kettle.testkit.testing

import halotukozak.kettle.testkit.ScalaCompileResult
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

/** The Scala compilation reported success. A failure message carries the error count and the compiler output. */
fun compileSuccessfully(): Matcher<ScalaCompileResult> = Matcher { result ->
    MatcherResult(
        result.success,
        { "compilation should have succeeded but failed with ${result.errorCount} errors:\n${result.output}" },
        { "compilation should have failed but succeeded:\n${result.output}" },
    )
}

/** Asserts the Scala compilation succeeded. */
@IgnorableReturnValue
fun ScalaCompileResult.shouldCompile(): ScalaCompileResult = apply { this should compileSuccessfully() }

/** Asserts the Scala compilation was rejected. */
@IgnorableReturnValue
fun ScalaCompileResult.shouldNotCompile(): ScalaCompileResult = apply { this shouldNot compileSuccessfully() }
