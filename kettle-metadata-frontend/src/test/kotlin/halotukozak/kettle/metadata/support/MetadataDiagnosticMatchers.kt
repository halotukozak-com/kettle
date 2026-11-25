package halotukozak.kettle.metadata.support

import halotukozak.kettle.metadata.MetadataDiagnostic
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private fun Iterable<MetadataDiagnostic>.rendered(): List<String> = map { "${it.subject}: ${it.reason}" }

/** Exactly one diagnostic is present. */
fun haveSingleDiagnostic(): Matcher<Iterable<MetadataDiagnostic>> = Matcher { diagnostics ->
    val rendered = diagnostics.rendered()
    MatcherResult(
        rendered.size == 1,
        { "expected exactly one metadata diagnostic but found ${rendered.size}:\n${rendered.joinToString("\n")}" },
        { "expected other than exactly one metadata diagnostic:\n${rendered.joinToString("\n")}" },
    )
}

/** No diagnostic is present. */
fun haveNoDiagnostics(): Matcher<Iterable<MetadataDiagnostic>> = Matcher { diagnostics ->
    val rendered = diagnostics.rendered()
    MatcherResult(
        rendered.isEmpty(),
        { "expected no metadata diagnostics but found ${rendered.size}:\n${rendered.joinToString("\n")}" },
        { "expected at least one metadata diagnostic but there were none" },
    )
}

/** The diagnostic's subject equals [subject]. */
fun haveSubject(subject: String): Matcher<MetadataDiagnostic> = Matcher { diagnostic ->
    MatcherResult(
        diagnostic.subject.toString() == subject,
        { "diagnostic subject should be $subject but was ${diagnostic.subject}" },
        { "diagnostic subject should not be $subject" },
    )
}

/** The diagnostic's reason contains [fragment]. */
fun haveReasonContaining(fragment: String): Matcher<MetadataDiagnostic> = Matcher { diagnostic ->
    MatcherResult(
        fragment in diagnostic.reason,
        { "diagnostic reason should contain $fragment but was ${diagnostic.reason}" },
        { "diagnostic reason should not contain $fragment but was ${diagnostic.reason}" },
    )
}

/** Asserts exactly one diagnostic is present and returns it. */
@IgnorableReturnValue
fun Iterable<MetadataDiagnostic>.shouldHaveSingleDiagnostic(): MetadataDiagnostic {
    this should haveSingleDiagnostic()
    return single()
}

/** Asserts there are no diagnostics. */
fun Iterable<MetadataDiagnostic>.shouldHaveNoDiagnostics() {
    this should haveNoDiagnostics()
}

/** Asserts the diagnostic's subject equals [subject]. */
@IgnorableReturnValue
infix fun MetadataDiagnostic.shouldHaveSubject(subject: String): MetadataDiagnostic =
    apply { this should haveSubject(subject) }

/** Asserts the diagnostic's reason contains [fragment]. */
@IgnorableReturnValue
infix fun MetadataDiagnostic.shouldHaveReasonContaining(fragment: String): MetadataDiagnostic =
    apply { this should haveReasonContaining(fragment) }
