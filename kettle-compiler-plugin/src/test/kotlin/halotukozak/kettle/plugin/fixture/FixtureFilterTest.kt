package halotukozak.kettle.plugin.fixture

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FixtureFilterTest {
    @Test
    fun `an unset or blank filter keeps every folder`() {
        matchesFixtureFilter("ext-a", null) shouldBe true
        matchesFixtureFilter("ext-a", "") shouldBe true
        matchesFixtureFilter("ext-a", "  ") shouldBe true
    }

    @Test
    fun `a filter selects folders containing it as a substring`() {
        matchesFixtureFilter("extprop-generic-var", "extprop") shouldBe true
        matchesFixtureFilter("my-extprop-x", "extprop") shouldBe true
        matchesFixtureFilter("ext-a", "extprop") shouldBe false
    }

    @Test
    fun `matching is case sensitive`() {
        matchesFixtureFilter("extprop-a", "EXTPROP") shouldBe false
    }
}
