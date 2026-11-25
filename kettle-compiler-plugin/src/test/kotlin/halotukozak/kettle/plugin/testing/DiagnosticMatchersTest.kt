package halotukozak.kettle.plugin.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class DiagnosticMatchersTest {
    private val entries = ["Kettle: a.Foo.bar [at Foo.kt:3]", "Kettle: a.Baz.qux [at Baz.kt:9]"]

    @Test
    fun `shouldHaveEntryContainingAll passes when one entry holds every needle`() {
        entries.shouldHaveEntryContainingAll("Foo.bar", "[at Foo.kt:")
    }

    @Test
    fun `shouldHaveEntryContainingAll fails when the needles are spread over different entries`() {
        val failure = shouldThrow<AssertionError> {
            entries.shouldHaveEntryContainingAll("Foo.bar", "Baz.kt")
        }
        failure.message shouldEqual
            "expected an entry containing [Foo.bar, Baz.kt] but none of 2 entries did:\n" +
            "Kettle: a.Foo.bar [at Foo.kt:3]\nKettle: a.Baz.qux [at Baz.kt:9]"
    }

    @Test
    fun `shouldHaveNoEntryContaining passes when no entry has the needle`() {
        entries shouldHaveNoEntryContaining "greet"
    }

    @Test
    fun `shouldHaveNoEntryContaining fails and lists the offending entries`() {
        val failure = shouldThrow<AssertionError> { entries shouldHaveNoEntryContaining "Baz" }
        failure.message shouldEqual
            "expected no entry containing \"Baz\" but found 1:\nKettle: a.Baz.qux [at Baz.kt:9]"
    }
}
