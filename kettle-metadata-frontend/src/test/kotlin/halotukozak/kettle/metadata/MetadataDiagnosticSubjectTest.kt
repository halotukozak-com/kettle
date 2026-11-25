package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class MetadataDiagnosticSubjectTest {
    @Test
    fun `a blank subject is rejected before it can reach a diagnostic`() {
        shouldThrow<IllegalArgumentException> { NES("") }
        shouldThrow<IllegalArgumentException> { NES("   ") }
    }

    @Test
    fun `every subject shape the extractors emit is accepted and kept verbatim`() {
        val diagnostics = MetadataDiagnostics()
        val subjects = listOf("kettle/core/Point", "errorOrNull", "<module>", "type-parameter id 3")

        context(KSourceLocation.UNKNOWN) { subjects.forEach { diagnostics.skip(NES(it), "reason") } }

        diagnostics.all.map { it.subject } shouldEqual subjects.map(::NES)
    }

    @Test
    fun `the subject is a NonEmptyString and equals one built from the same text`() {
        val diagnostic = MetadataDiagnostic(NES("kettle/core/A"), "reason", KSourceLocation.UNKNOWN)

        val subject: NonEmptyString = diagnostic.subject

        subject shouldEqual NES("kettle/core/A")
        subject.toString() shouldEqual "kettle/core/A"
    }
}
