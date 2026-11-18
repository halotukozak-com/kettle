package halotukozak.kettle.plugin.fixture

import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class FixtureFilterTest {
    @Test
    fun `an unset or blank filter keeps every folder`() {
        matchesFixtureFilter("ext-a", null) shouldEqual true
        matchesFixtureFilter("ext-a", "") shouldEqual true
        matchesFixtureFilter("ext-a", "  ") shouldEqual true
    }

    @Test
    fun `a filter selects folders containing it as a substring`() {
        matchesFixtureFilter("extprop-generic-var", "extprop") shouldEqual true
        matchesFixtureFilter("my-extprop-x", "extprop") shouldEqual true
        matchesFixtureFilter("ext-a", "extprop") shouldEqual false
    }

    @Test
    fun `matching is case sensitive`() {
        matchesFixtureFilter("extprop-a", "EXTPROP") shouldEqual false
    }
}
