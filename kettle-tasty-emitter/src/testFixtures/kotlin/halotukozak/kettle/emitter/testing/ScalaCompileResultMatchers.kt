package halotukozak.kettle.emitter.testing

import halotukozak.kettle.testkit.ScalaCompileResult
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

/** The in-process scalac run succeeded; the failure text carries the compiler output. */
fun compileSuccessfully(): Matcher<ScalaCompileResult> = Matcher { result ->
    MatcherResult(
        result.success,
        { "scalac rejected the sources with ${result.errorCount} error(s), output:\n${result.output}" },
        { "scalac should have rejected the sources but they compiled, output:\n${result.output}" },
    )
}

/** Asserts scalac accepted the sources. */
@IgnorableReturnValue
fun ScalaCompileResult.shouldCompile(): ScalaCompileResult = apply { this should compileSuccessfully() }

/** Asserts scalac rejected the sources. */
@IgnorableReturnValue
fun ScalaCompileResult.shouldNotCompile(): ScalaCompileResult = apply { this shouldNot compileSuccessfully() }
