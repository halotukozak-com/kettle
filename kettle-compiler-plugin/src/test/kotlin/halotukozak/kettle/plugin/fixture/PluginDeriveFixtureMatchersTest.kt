package halotukozak.kettle.plugin.fixture

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PluginDeriveFixtureMatchersTest {
    @Test
    fun `shouldHavePassed accepts a passing run`() {
        PluginDeriveFixtureResult(passed = true, failureMessage = "", diagnostics = "").shouldHavePassed()
    }

    @Test
    fun `shouldHavePassed fails with the failure message`() {
        val failure = shouldThrow<AssertionError> {
            PluginDeriveFixtureResult(
                passed = false,
                failureMessage = "scalac exit 1",
                diagnostics = "",
            ).shouldHavePassed()
        }
        failure.message shouldBe "fixture run failed:\nscalac exit 1"
    }
}
