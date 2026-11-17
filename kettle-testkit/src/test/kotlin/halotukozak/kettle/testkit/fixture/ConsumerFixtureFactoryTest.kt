package halotukozak.kettle.testkit.fixture

import halotukozak.kettle.testkit.FixtureDescription
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.Timeout
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.name

/**
 * Discovers every folder under `src/test/resources/consumerFixtures/` and runs it through
 * [ConsumerFixtureRunner], one real-library derive + compile (+ run) round trip per folder -- the
 * folder-per-test replacement for a hand-written `ConsumerProofTest` method with its Scala consumer
 * embedded as a Kotlin triple-quoted string. See `consumerFixtures/README.md` for the folder contract.
 */
class ConsumerFixtureFactoryTest {
    @TestFactory
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `consumer fixtures`(): List<DynamicTest> {
        val root = withClue("consumerFixtures resource directory not found on the test runtime classpath") {
            javaClass.classLoader
                .getResource("consumerFixtures")
                ?.let { Path.of(it.toURI()) }
                .shouldNotBeNull()
        }
        val allFixtures = ConsumerFixtureRunner.discover(root)
        withClue({ "no fixture folders found under $root" }) { allFixtures.shouldNotBeEmpty() }
        val filter = System.getProperty(FIXTURE_FILTER_PROPERTY)
        val fixtures = allFixtures.filter { matchesFixtureFilter(it.name, filter) }
        withClue({ "$FIXTURE_FILTER_PROPERTY='$filter' matched no fixture folder under $root" }) {
            fixtures.shouldNotBeEmpty()
        }
        return fixtures.map { dir ->
            val description = ConsumerFixtureSpec.parse(dir.resolve("setup.properties")).description
            val displayName = FixtureDescription.displayName(dir.name, description)
            DynamicTest.dynamicTest(displayName) {
                val tmp = Files.createTempDirectory("kettle-consumer-fixture-${dir.name}")
                val result = ConsumerFixtureRunner.run(dir, tmp)
                // Print BEFORE asserting -- a red run must never destroy its own evidence.
                println(result.diagnostics)
                withClue({ result.failureMessage }) { result.passed.shouldBeTrue() }
            }
        }
    }
}

/** System property naming a case-sensitive substring that selects fixture folders; unset or blank selects all. */
const val FIXTURE_FILTER_PROPERTY = "kettle.fixtureFilter"

/** True when [folderName] contains [filter], or when [filter] is null or blank. */
fun matchesFixtureFilter(folderName: String, filter: String?): Boolean =
    filter.isNullOrBlank() || filter in folderName
