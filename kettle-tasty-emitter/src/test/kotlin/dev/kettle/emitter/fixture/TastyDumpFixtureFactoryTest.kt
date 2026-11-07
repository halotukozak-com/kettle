package dev.kettle.emitter.fixture

import dev.kettle.testkit.FixtureDescription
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
        val root = javaClass.classLoader
            .getResource("tastyDumpFixtures")
            ?.let { Path.of(it.toURI()) }
            ?: error("tastyDumpFixtures resource directory not found on the test runtime classpath")
        val fixtures = TastyDumpFixtureRunner.discover(root)
        check(fixtures.isNotEmpty()) { "no fixture folders found under $root" }
        return fixtures.map { dir ->
            val description = TastyDumpFixtureSpec.parse(dir.resolve("setup.properties")).description
            val displayName = FixtureDescription.displayName(dir.name, description)
            DynamicTest.dynamicTest(displayName) {
                val tmp = Files.createTempDirectory("kettle-tasty-dump-fixture-${dir.name}")
                val result = TastyDumpFixtureRunner.run(dir, tmp)
                // Print BEFORE asserting -- a red run must never destroy its own evidence.
                println(result.diagnostics)
                check(result.passed) { result.failureMessage }
            }
        }
    }
}
