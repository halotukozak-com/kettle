package halotukozak.kettle.plugin.fixture

import halotukozak.kettle.testkit.FixtureKnownGap
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

class PluginDeriveFixtureKnownGapTest {
    @Test
    fun `every plugin derive fixture whose description claims a gap carries knownGapReason`() {
        val root = javaClass.classLoader
            .getResource(
                "pluginDeriveFixtures",
            )?.let { Path.of(it.toURI()) }
            .shouldNotBeNull()
        withClue("add `knownGapReason=<reason>; flips when <condition>` to these fixtures' setup.properties") {
            FixtureKnownGap.unmarkedGapFixtures(root).shouldBeEmpty()
        }
    }
}
