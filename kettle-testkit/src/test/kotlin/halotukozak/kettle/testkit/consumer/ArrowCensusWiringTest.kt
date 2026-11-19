package halotukozak.kettle.testkit.consumer

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldBeEmpty
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.io.File
import java.util.zip.ZipFile

/**
 * Proves every module of the Arrow census resolves to a class path at the one pinned release: the
 * published jar, its sibling Arrow jars, and `kotlin-stdlib`. The module list and the release come from the
 * Gradle wiring, so a module that does not resolve fails here by name instead of being skipped.
 */
class ArrowCensusWiringTest {
    private val release: String =
        System.getProperty("kettle.arrowCensus.release").shouldNotBeNull().also { it.shouldNotBeBlank() }

    private val modules: List<String> =
        System
            .getProperty("kettle.arrowCensus.modules")
            .shouldNotBeNull()
            .split(',')
            .filter { it.isNotBlank() }

    @Test
    fun `the census lists modules`() {
        modules.shouldNotBeEmpty()
    }

    @Test
    fun `every excluded census entry carries a reason`() {
        val censusFile = System.getProperty("kettle.arrowCensus.file").shouldNotBeNull()
        val excluded = File(censusFile)
            .readLines()
            .map { it.trim().split(' ') }
            .filter { it.size == 3 && it[2].startsWith("excluded") }
        excluded.shouldNotBeEmpty()
        excluded.forEach { (artifact, _, status) ->
            withClue("$artifact has no reason after 'excluded:'") {
                status.substringAfter("excluded:", "").shouldNotBeBlank()
            }
        }
        excluded.map { it[0] } shouldContain "arrow-optics-compose"
    }

    @Test
    fun `every informational census entry carries a reason`() {
        val censusFile = System.getProperty("kettle.arrowCensus.file").shouldNotBeNull()
        val informational = File(censusFile)
            .readLines()
            .map { it.trim().split(' ') }
            .filter { it.size == 3 && it[2].startsWith("informational") }
        informational.shouldNotBeEmpty()
        informational.forEach { (artifact, _, status) ->
            withClue("$artifact has no reason after 'informational:'") {
                status.substringAfter("informational:", "").shouldNotBeBlank()
            }
        }
    }

    @Test
    fun `the retrofit module carries retrofit and okhttp`() {
        val classes = classEntries("arrow-core-retrofit")
        withClue("no jar of the arrow-core-retrofit class path has retrofit2/Retrofit.class") {
            classes shouldContain "retrofit2/Retrofit.class"
        }
        withClue("no jar of the arrow-core-retrofit class path has okhttp3/OkHttpClient.class") {
            classes shouldContain "okhttp3/OkHttpClient.class"
        }
    }

    @Test
    fun `both optics plugin jars are census modules that resolve`() {
        listOf("arrow-optics-compiler-plugin", "arrow-optics-ksp-plugin").forEach { module ->
            withClue("$module is not a census module") { modules shouldContain module }
            val unresolved = System.getProperty("kettle.arrowCensus.$module.unresolved").orEmpty()
            withClue("$module has unresolved dependencies: $unresolved") { unresolved.shouldBeEmpty() }
            withClue("$module resolved no jar named $module-$release.jar") {
                probeJars(module).map { it.name } shouldContain "$module-$release.jar"
            }
        }
    }

    private fun probeJars(module: String): List<File> = System
        .getProperty("kettle.arrowCensus.$module.files")
        .orEmpty()
        .split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map(::File)

    private fun classEntries(module: String): Set<String> = probeJars(module)
        .flatMap { jar ->
            ZipFile(jar).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .map { it.name }
                    .toList()
            }
        }.toSet()

    @TestFactory
    fun `every census module resolves a class path`(): List<DynamicTest> = modules.map { module ->
        DynamicTest.dynamicTest(module) {
            val unresolved = System.getProperty("kettle.arrowCensus.$module.unresolved").orEmpty()
            withClue("$module has unresolved dependencies: $unresolved") { unresolved.shouldBeEmpty() }
            val files = System.getProperty("kettle.arrowCensus.$module.files")
            withClue("kettle.arrowCensus.$module.files is not set") { files.shouldNotBeNull() }
            val jars = files.split(File.pathSeparatorChar).filter { it.isNotBlank() }.map(::File)
            withClue("$module resolved no files") { jars.shouldNotBeEmpty() }
            jars.forEach { jar -> withClue("missing file $jar") { jar.isFile shouldEqual true } }
            val names = jars.map { it.name }
            names
                .filter { it.startsWith("arrow-") || it.startsWith("suspendapp") }
                .forEach { name ->
                    withClue("$module resolved $name, expected a jar at release $release") {
                        name.endsWith("-$release.jar") shouldEqual true
                    }
                }
            withClue("$module class path has no kotlin-stdlib: $names") {
                names.any { it.startsWith("kotlin-stdlib-") } shouldEqual true
            }
        }
    }
}
