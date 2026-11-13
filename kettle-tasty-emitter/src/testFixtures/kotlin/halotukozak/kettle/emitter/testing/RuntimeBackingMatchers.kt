package halotukozak.kettle.emitter.testing

import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import java.nio.file.Files
import java.nio.file.Path

/** The pass rewrote exactly [count] class files; the failure text carries the whole report. */
fun haveBackedCount(count: Int): Matcher<RuntimeBackingPass.Report> = Matcher { report ->
    MatcherResult(
        report.backed.size == count,
        { "expected $count backed class file(s) but ${report.backed.size} were backed, report was: $report" },
        { "expected the backed class file count to differ from $count, report was: $report" },
    )
}

/** Asserts the pass rewrote exactly [count] class files. */
@IgnorableReturnValue
infix fun RuntimeBackingPass.Report.shouldHaveBackedCount(count: Int): RuntimeBackingPass.Report =
    apply { this should haveBackedCount(count) }

/** The file exists after the writer ran; the failure text carries the paths the writer reported. */
fun existAfterWrite(written: Collection<Path>): Matcher<Path> = Matcher { path ->
    MatcherResult(
        Files.exists(path),
        { "expected $path to exist after the write, written was: $written" },
        { "expected $path not to exist after the write, written was: $written" },
    )
}

/** Asserts the sidecar exists on disk after the writer returned [written]. */
@IgnorableReturnValue
infix fun Path.shouldExistAfterWrite(written: Collection<Path>): Path = apply { this should existAfterWrite(written) }
