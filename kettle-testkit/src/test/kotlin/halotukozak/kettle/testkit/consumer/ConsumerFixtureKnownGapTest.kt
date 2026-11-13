package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.testkit.FixtureKnownGap
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

class ConsumerFixtureKnownGapTest {
    @Test
    fun `every consumer fixture whose description claims a gap carries knownGapReason`() {
        val root = javaClass.classLoader
            .getResource("consumerFixtures")
            ?.let { Path.of(it.toURI()) }
            .shouldNotBeNull()
        withClue("add `knownGapReason=<reason>; flips when <condition>` to these fixtures' setup.properties") {
            FixtureKnownGap.unmarkedGapFixtures(root).shouldBeEmpty()
        }
    }
}
