package dev.kettle.plugin.fixture

import dev.kettle.testkit.FixtureDescription
import dev.kettle.testkit.discoverFixtureDirs
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.Timeout
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.name

/**
 * Discovers every folder under `src/test/resources/pluginDeriveFixtures/` and runs it through
 * [PluginDeriveFixtureRunner], one real compiler-plugin-derive (or derived-jar-mode derive) + compile
 * (+ run) round trip per folder -- the folder-per-test replacement for a hand-written acceptance test with
 * its Scala consumer embedded as a Kotlin triple-quoted string. See `pluginDeriveFixtures/README.md` for
 * the folder contract.
 */
class PluginDeriveFixtureFactoryTest {
    @TestFactory
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `plugin derive fixtures`(): List<DynamicTest> {
        val root = javaClass.classLoader
            .getResource("pluginDeriveFixtures")
            ?.let { Path.of(it.toURI()) }
            ?: error("pluginDeriveFixtures resource directory not found on the test runtime classpath")
        val fixtures = discoverFixtureDirs(root)
        check(fixtures.isNotEmpty()) { "no fixture folders found under $root" }
        return fixtures.map { dir ->
            val spec = PluginDeriveFixtureSpec.parse(dir.resolve("setup.properties"))
            val description = spec.description
            val displayName = FixtureDescription.displayName(dir.name, description)
            DynamicTest.dynamicTest(displayName) {
                val line = System.getProperty("kettle.kotlinLine")
                Assumptions.assumeFalse(line != null && line in spec.skipKotlinLines, "skipped on Kotlin line $line")
                val tmp = Files.createTempDirectory("kettle-plugin-derive-fixture-${dir.name}")
                val result = PluginDeriveFixtureRunner.run(dir, tmp)
                // Print BEFORE asserting -- a red run must never destroy its own evidence.
                println(result.diagnostics)
                check(result.passed) { result.failureMessage }
            }
        }
    }
}
