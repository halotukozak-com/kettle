package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class MetadataDiagnosticTextTest {
    @Test
    fun `a diagnostic reads as its subject, reason and location`() {
        val diagnostic = MetadataDiagnostic(NES("Box.of"), "unknown classifier", KSourceLocation(NES("Box.kt"), 3))

        "$diagnostic" shouldEqual "Box.of: unknown classifier [at Box.kt:3]"
    }
}
