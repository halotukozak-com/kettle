package halotukozak.kettle.plugin.fixture

import halotukozak.kettle.testkit.FixtureDescription
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.testkit.discoverFixtureDirs
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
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
        val root = withClue("pluginDeriveFixtures resource directory not found on the test runtime classpath") {
            javaClass.classLoader
                .getResource("pluginDeriveFixtures")
                ?.let { Path.of(it.toURI()) }
                .shouldNotBeNull()
        }
        val allFixtures = discoverFixtureDirs(root)
        withClue("no fixture folders found under $root") { allFixtures.shouldNotBeEmpty() }
        val filter = System.getProperty(FIXTURE_FILTER_PROPERTY)
        val fixtures = allFixtures.filter { matchesFixtureFilter(it.name, filter) }
        withClue("$FIXTURE_FILTER_PROPERTY='$filter' matched no fixture folder under $root") {
            fixtures.shouldNotBeEmpty()
        }
        val kotlinLine = System.getProperty("kettle.kotlinLine")
        return fixtures
            .map { dir -> dir to PluginDeriveFixtureSpec.parse(dir.resolve("setup.properties")) }
            .map { (dir, spec) ->
                val displayName = FixtureDescription.displayName(dir.name, spec.description)
                val skipped = skipMessage(spec, kotlinLine)
                DynamicTest.dynamicTest(displayName) {
                    Assumptions.assumeTrue(skipped == null, skipped)
                    val tmp = Files.createTempDirectory("kettle-plugin-derive-fixture-${dir.name}")
                    val result = PluginDeriveFixtureRunner.run(dir, tmp)
                    // Print BEFORE asserting -- a red run must never destroy its own evidence.
                    println(result.diagnostics)
                    result.shouldHavePassed()
                }
            }
    }

    /** Why [spec] does not apply to the current Kotlin line / Scala oracle, or null when it does. */
    private fun skipMessage(spec: PluginDeriveFixtureSpec, kotlinLine: String?): String? {
        val kind: PluginDeriveGateKind
        val gate = when {
            kotlinLine != null && kotlinLine in spec.skipKotlinLines -> {
                kind = spec.gateKind ?: error("fixture with skipKotlinLines has no gateKind")
                "Kotlin line $kotlinLine"
            }
            spec.minScalaVersion?.let { !appliesToOracle(it) } == true -> {
                kind = PluginDeriveGateKind.NOT_APPLICABLE
                "Scala ${ScalaOracle.scalaVersion} (needs >= ${spec.minScalaVersion})"
            }
            spec.maxScalaVersion?.let { exceedsOracle(it) } == true -> {
                kind = PluginDeriveGateKind.NOT_APPLICABLE
                "Scala ${ScalaOracle.scalaVersion} (applies up to ${spec.maxScalaVersion})"
            }
            else -> return null
        }
        return gateSkipMessage(kind, gate, spec.skipReason)
    }

    private fun exceedsOracle(maxScalaVersion: String): Boolean {
        val [major, minor] = ScalaVersions.parse(maxScalaVersion)
        return ScalaVersions.atLeast(ScalaOracle.scalaVersion, major, minor + 1)
    }

    private fun appliesToOracle(minScalaVersion: String): Boolean {
        val [major, minor] = ScalaVersions.parse(minScalaVersion)
        return ScalaVersions.atLeast(ScalaOracle.scalaVersion, major, minor)
    }
}

/** System property naming a case-sensitive substring that selects fixture folders; unset or blank selects all. */
const val FIXTURE_FILTER_PROPERTY = "kettle.fixtureFilter"

/** True when [folderName] contains [filter], or when [filter] is null or blank. */
fun matchesFixtureFilter(folderName: String, filter: String?): Boolean =
    filter.isNullOrBlank() || filter in folderName
