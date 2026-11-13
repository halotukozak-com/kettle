package halotukozak.kettle.emitter.fixture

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
 * Discovers every folder under `src/test/resources/tastyDumpFixtures/` and runs it through
 * [TastyDumpFixtureRunner], one real compile/derive + TASTY-AST-golden-dump round trip per folder -- the
 * folder-per-test replacement for a hand-written structural assertion over `AstDecoder`/`TastyDump` nodes.
 * See `tastyDumpFixtures/README.md` for the folder contract.
 */
class TastyDumpFixtureFactoryTest {
    @TestFactory
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `tasty dump fixtures`(): List<DynamicTest> {
        val root = withClue("tastyDumpFixtures resource directory not found on the test runtime classpath") {
            javaClass.classLoader
                .getResource("tastyDumpFixtures")
                ?.let { Path.of(it.toURI()) }
                .shouldNotBeNull()
        }
        val fixtures = TastyDumpFixtureRunner.discover(root)
        withClue("no fixture folders found under $root") { fixtures.shouldNotBeEmpty() }
        return fixtures.map { dir ->
            val description = TastyDumpFixtureSpec.parse(dir.resolve("setup.properties")).description
            val displayName = FixtureDescription.displayName(dir.name, description)
            DynamicTest.dynamicTest(displayName) {
                val tmp = Files.createTempDirectory("kettle-tasty-dump-fixture-${dir.name}")
                val result = TastyDumpFixtureRunner.run(dir, tmp)
                // Print BEFORE asserting -- a red run must never destroy its own evidence.
                println(result.diagnostics)
                withClue(result.failureMessage) { result.passed.shouldBeTrue() }
            }
        }
    }
}
