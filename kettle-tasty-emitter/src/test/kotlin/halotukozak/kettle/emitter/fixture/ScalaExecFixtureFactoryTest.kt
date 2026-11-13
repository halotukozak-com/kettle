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
 * Discovers every folder under `src/test/resources/scalaExecFixtures/` and runs it through
 * [ScalaExecFixtureRunner], one real compile + execute + returned-value round trip per folder -- the
 * folder-per-test replacement for a hand-written "real scalac accepts and executes this" sanity check.
 * See `scalaExecFixtures/README.md` for the folder contract.
 */
class ScalaExecFixtureFactoryTest {
    @TestFactory
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    fun `scala exec fixtures`(): List<DynamicTest> {
        val root = withClue("scalaExecFixtures resource directory not found on the test runtime classpath") {
            javaClass.classLoader
                .getResource("scalaExecFixtures")
                ?.let { Path.of(it.toURI()) }
                .shouldNotBeNull()
        }
        val fixtures = ScalaExecFixtureRunner.discover(root)
        withClue("no fixture folders found under $root") { fixtures.shouldNotBeEmpty() }
        return fixtures.map { dir ->
            val description = ScalaExecFixtureSpec.parse(dir.resolve("setup.properties")).description
            val displayName = FixtureDescription.displayName(dir.name, description)
            DynamicTest.dynamicTest(displayName) {
                val tmp = Files.createTempDirectory("kettle-scala-exec-fixture-${dir.name}")
                val result = ScalaExecFixtureRunner.run(dir, tmp)
                // Print BEFORE asserting -- a red run must never destroy its own evidence.
                println(result.diagnostics)
                withClue(result.failureMessage) { result.passed.shouldBeTrue() }
            }
        }
    }
}
