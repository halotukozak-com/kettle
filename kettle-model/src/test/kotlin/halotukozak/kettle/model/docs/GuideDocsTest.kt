package halotukozak.kettle.model.docs

import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readLines
import kotlin.io.path.readText

/**
 * Pins the claims of the user guide and `COMPATIBILITY.md` to the code, fixtures and ledgers they describe.
 * Every test reads the pages as published, so a stale row fails here before it reaches a reader.
 */
class GuideDocsTest {
    private val repo = Path.of("..")
    private val docs = repo.resolve("docs")
    private val fixtures = repo.resolve("kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures")
    private val pages = docs.resolve("guide").listDirectoryEntries("*.md") + listOf(docs.resolve("COMPATIBILITY.md"))

    private fun page(name: String) = docs.resolve("guide/$name").readText()

    private fun fixtureNames(filter: (Map<String, String>) -> Boolean): List<String> = fixtures
        .listDirectoryEntries()
        .filter { dir ->
            val setup = dir.resolve("setup.properties")
            setup.exists() &&
                filter(
                    setup.readLines().filter { "=" in it }.associate {
                        it.substringBefore('=') to
                            it.substringAfter('=')
                    },
                )
        }.map { it.name }
        .sorted()

    private fun ledgerCount(line: Int, category: String): Int = repo
        .resolve("kettle-compiler-plugin/kotlin-line-exclusions/kt$line.txt")
        .readLines()
        .count { !it.startsWith("#") && " | $category | " in it }

    private fun compatibilityRows() =
        docs.resolve("COMPATIBILITY.md").readLines().filter { it.startsWith("| `") && "kctfork" in it }

    @Test
    fun `every repository path named in backticks on a guide page exists`() {
        val pathToken = Regex("`([A-Za-z0-9_./-]+/[A-Za-z0-9_.-]+\\.(?:kt|kts|scala|md|txt|properties|toml|yml|sh))`")
        val missing = pages.flatMap { doc ->
            pathToken
                .findAll(doc.readText())
                .map { it.groupValues[1] }
                .distinct()
                .filter {
                    repo.resolve(it.substringBefore('/')).exists() ||
                        doc.parent.resolve(it.substringBefore('/')).exists()
                }.filter { !repo.resolve(it).exists() && !doc.parent.resolve(it).exists() }
                .map { "${doc.name}: $it" }
        }
        withClue("missing: $missing") { missing.shouldBeEmpty() }
    }

    @Test
    fun `every fixture group named with a wildcard on a guide page has fixtures`() {
        val group = Regex("pluginDeriveFixtures/([a-z0-9]+)-\\*")
        val prefixes = fixtures.listDirectoryEntries().map { it.name.substringBefore('-') }.toSet()
        val missing = pages.flatMap { doc ->
            group
                .findAll(doc.readText())
                .map { it.groupValues[1] }
                .filter {
                    it !in
                        prefixes
                }.toList()
        }
        withClue("no fixtures for: $missing") { missing.shouldBeEmpty() }
    }

    @Test
    fun `the unsupported constructs summary lists every category once, under the right count`() {
        val summary = page(
            "unsupported-constructs.md",
        ).substringAfter("## Summary").substringBefore("## Why each construct")
        summary shouldContain "The enum has ${UnsupportedConstruct.entries.size} categories."
        val rows = summary.lines().filter { it.startsWith("| Refused") || it.startsWith("| Partly refused") }
        val category = Regex("`([A-Z_]+)`")
        val listed = rows.flatMap { row -> category.findAll(row).map { it.groupValues[1] }.toList() }
        listed.sorted() shouldBe UnsupportedConstruct.entries.map { it.name }.sorted()
        rows.forAll { row -> row.split("|")[2].trim().toInt() shouldBe category.findAll(row).count() }
    }

    @Test
    fun `the reified lane is described the same way on every page`() {
        val supported = page("supported.md")
        val permanent = supported
            .substringAfter(
                "## Not supported — permanent boundary",
            ).substringBefore("## Not supported yet")
        permanent shouldNotContain "Reified"
        supported shouldContain "using ClassTag"
        val section = page(
            "unsupported-constructs.md",
        ).substringAfter("### Reified type parameter").substringBefore("### Type alias")
        val statedOnFixtures = mapOf(
            "default-valued parameters" to "reified-default-parameters",
            "multi-file facades" to "unsup151-65-multifile-reified",
            "`typeOf`" to "reified-a-reified-function-is-genuinely-absent-from",
        )
        statedOnFixtures.forEach { (claim, fixture) ->
            section shouldContain claim
            withClue(fixture) { fixtures.resolve(fixture).resolve("expected.check").exists() shouldBe true }
        }
    }

    @Test
    fun `data classes are described as case classes with their generated members on both pages`() {
        listOf(page("supported.md"), page("feature-parity.md")).forAll { text ->
            text shouldContain "case class"
            text shouldContain "hashCode"
            text shouldContain "Mirror.Product"
        }
        page("unsupported-constructs.md") shouldContain "An inner data class"
    }

    @Test
    fun `the multiplatform sections name the JVM actual target and the Kotlin 1_9 fixtures are not applicable`() {
        listOf(page("supported.md"), page("feature-parity.md")).forAll { it shouldContain "JVM `actual` target only" }
        val onlyLine19 = fixtureNames { it["skipKotlinLines"] == "19" }
        onlyLine19.forAll { (it.startsWith("actual") || it.startsWith("expectactual")) shouldBe true }
        fixtureNames { it["skipKotlinLines"] == "19" && it["gateKind"] != "not-applicable" } shouldBe emptyList()
        docs.resolve("COMPATIBILITY.md").readText() shouldContain "the ${onlyLine19.size} expect/actual fixtures"
    }

    @Test
    fun `the files not compiled counts in the compatibility table match the API-ABSENT ledger entries`() {
        val rows = compatibilityRows()
        val lines = mapOf(
            "1.9.25" to 19,
            "2.0.21" to 20,
            "2.1.21" to 21,
            "2.2.21" to 22,
            "2.3.21" to 23,
            "2.4.21" to 24,
        )
        lines.forEach { (version, kt) ->
            val row = rows.single { it.startsWith("| `$version`") }
            val count = Regex("(\\d+) files? not (?:applicable|compiled)")
                .find(row)
                ?.groupValues
                ?.get(1)
                ?.toInt()
            withClue(version) { count shouldBe ledgerCount(kt, "API-ABSENT") }
        }
    }

    @Test
    fun `the K1 behavioural counts of the 2_0 to 2_2 lines match their ledgers`() {
        val rows = compatibilityRows()
        mapOf("2.0.21" to 20, "2.1.21" to 21, "2.2.21" to 22).forEach { (version, kt) ->
            val row = rows.single { it.startsWith("| `$version`") }
            withClue(
                version,
            ) { row shouldContain "${ledgerCount(kt, "K1-BEHAVIOURAL")} not supported (K1 behavioural)" }
        }
    }

    private val exampleReadmes = repo.resolve("examples").let { examples ->
        val perExample = examples.listDirectoryEntries().map { it.resolve("README.md") }.filter { it.exists() }
        listOf(examples.resolve("README.md")) + perExample
    }

    @Test
    fun `every repository path named in backticks on an examples README exists`() {
        val pathToken = Regex("`([A-Za-z0-9_./-]+/[A-Za-z0-9_.-]+\\.(?:kt|kts|scala|md|txt|properties|toml|yml|sh))`")
        val missing = exampleReadmes.flatMap { readme ->
            pathToken
                .findAll(readme.readText())
                .map { it.groupValues[1] }
                .distinct()
                .filter { !repo.resolve(it).exists() && !readme.parent.resolve(it).exists() }
                .map { "${readme.parent.name}/README.md: $it" }
        }
        withClue("missing: $missing") { missing.shouldBeEmpty() }
    }

    @Test
    fun `the feature showcase describes unsigned, generic-constructor and reified rows as the fixtures show`() {
        val rows = repo
            .resolve("examples/feature-showcase/README.md")
            .readLines()
            .filter { it.startsWith("| ") }
        val reified = rows.single { "`reified`" in it }
        reified shouldContain "using ClassTag"
        reified shouldContain "`typeOf`"
        reified shouldNotContain "Out of scope"
        val unsigned = rows.single { "Unsigned primitives" in it }
        unsigned shouldContain "unsignedarith-*"
        unsigned shouldNotContain "permanently out of scope"
        val genericCtor = rows.single { "GENERIC class's constructor" in it }
        genericCtor shouldContain "genctor-*"
        genericCtor shouldNotContain "Deferred"
        genericCtor shouldNotContain "broken"
        listOf("unsignedarith", "genctor", "unsup151-36").forAll { prefix ->
            fixtures.listDirectoryEntries().count { it.name.startsWith("$prefix-") } shouldBeGreaterThan 0
        }
        fixtureNames { it["gateKind"] == null && it["entryPoint"]?.contains("genericctor") == true }
            .filter { it.startsWith("genctor-") }
            .forAll { fixtures.resolve(it).resolve("setup.properties").readText() shouldContain "expect=success" }
        page("supported.md") shouldContain "Generic-constructor type inference"
    }
}
