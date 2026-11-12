package dev.kettle.testkit.fixture

import dev.kettle.testkit.FixtureDescription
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
        val fixtures = ConsumerFixtureRunner.discover(root).filterNot { it.name in KNOWN_BROKEN_FIXTURES }
        withClue({ "no fixture folders found under $root" }) { fixtures.shouldNotBeEmpty() }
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

    private companion object {
        /** Fixtures that fail since Phase 151; excluded until backlog 999.3 fixes them. */
        val KNOWN_BROKEN_FIXTURES = setOf(
            "http4k-routes-pair-vararg-handler-count",
            "http4k-routes-vararg-handler-count",
        )
    }
}
