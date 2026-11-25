package halotukozak.kettle.metadata.support

import halotukozak.kettle.metadata.MetadataDiagnostic
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class MetadataDiagnosticMatchersTest {
    private val location = KSourceLocation(NES("Shapes.kt"), 3)
    private val first = MetadataDiagnostic(NES("kettle/core/A"), "first reason", location)
    private val second = MetadataDiagnostic(NES("kettle/core/B"), "second reason", location)

    @Test
    fun `shouldHaveSingleDiagnostic returns the only diagnostic`() {
        (listOf(first).shouldHaveSingleDiagnostic()) shouldEqual first
    }

    @Test
    fun `shouldHaveSingleDiagnostic fails with the count and every subject and reason`() {
        val error = shouldThrow<AssertionError> { listOf(first, second).shouldHaveSingleDiagnostic() }

        error.message.orEmpty() shouldContain "expected exactly one metadata diagnostic but found 2:"
        error.message.orEmpty() shouldContain "kettle/core/A: first reason"
        error.message.orEmpty() shouldContain "kettle/core/B: second reason"
    }

    @Test
    fun `shouldHaveSingleDiagnostic fails with found 0 on an empty list`() {
        val error = shouldThrow<AssertionError> { emptyList<MetadataDiagnostic>().shouldHaveSingleDiagnostic() }

        error.message.orEmpty() shouldContain "expected exactly one metadata diagnostic but found 0:"
    }

    @Test
    fun `shouldHaveNoDiagnostics passes on an empty list`() {
        emptyList<MetadataDiagnostic>().shouldHaveNoDiagnostics()
    }

    @Test
    fun `shouldHaveNoDiagnostics fails with the count and every subject and reason`() {
        val error = shouldThrow<AssertionError> { listOf(first, second).shouldHaveNoDiagnostics() }

        error.message.orEmpty() shouldContain "expected no metadata diagnostics but found 2:"
        error.message.orEmpty() shouldContain "kettle/core/A: first reason"
        error.message.orEmpty() shouldContain "kettle/core/B: second reason"
    }

    @Test
    fun `shouldHaveSubject returns the diagnostic when the subject matches`() {
        (first shouldHaveSubject "kettle/core/A") shouldEqual first
    }

    @Test
    fun `shouldHaveSubject fails with both subjects`() {
        val error = shouldThrow<AssertionError> { first shouldHaveSubject "kettle/core/Z" }

        error.message.orEmpty() shouldContain "diagnostic subject should be kettle/core/Z but was kettle/core/A"
    }

    @Test
    fun `shouldHaveReasonContaining returns the diagnostic when the reason contains the fragment`() {
        (first shouldHaveReasonContaining "first") shouldEqual first
    }

    @Test
    fun `shouldHaveReasonContaining fails with the fragment and the full reason`() {
        val error = shouldThrow<AssertionError> { first shouldHaveReasonContaining "missing" }

        error.message.orEmpty() shouldContain "diagnostic reason should contain missing but was first reason"
    }
}
