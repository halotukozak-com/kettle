package halotukozak.kettle.plugin.support

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

/** The in-process kotlinc run exited OK; the failure text carries the compiler messages. */
fun compileSuccessfully(): Matcher<KettleCompilationResult> = Matcher { result ->
    MatcherResult(
        result.success,
        { "kotlinc rejected the sources (exit code ${result.result.exitCode}), messages:\n${result.messages}" },
        { "kotlinc should have rejected the sources but they compiled, messages:\n${result.messages}" },
    )
}

/** Asserts kotlinc accepted the sources. */
@IgnorableReturnValue
fun KettleCompilationResult.shouldCompile(): KettleCompilationResult = apply { this should compileSuccessfully() }
