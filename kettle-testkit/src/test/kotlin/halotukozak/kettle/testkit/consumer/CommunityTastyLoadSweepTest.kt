package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.fixture.ConsumerFixtureRunner
import halotukozak.kettle.testkit.fixture.ConsumerFixtureSpec
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.Timeout
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.name

/**
 * Derives the headline jar of every library a consumer fixture names and reads each emitted `.tasty` with the real
 * dotc reader. A consumer fixture compiles only the part of a library it calls, so this is what covers the rest.
 */
class CommunityTastyLoadSweepTest {
    private data class Library(val property: String, val mainJar: String)

    @TestFactory
    @Timeout(value = 90, unit = TimeUnit.MINUTES)
    fun `every tasty of every community library loads`(): List<DynamicTest> {
        val libraries = libraries()
        withClue("no consumer fixture names a library jar") { libraries.shouldNotBeEmpty() }
        return libraries.map { library ->
            DynamicTest.dynamicTest(library.mainJar) {
                val tmp = Files.createTempDirectory("kettle-load-sweep")
                val files = System
                    .getProperty(library.property)
                    .shouldNotBeNull()
                    .split(File.pathSeparator)
                    .filter { it.isNotBlank() }
                    .map(Path::of)
                val jar = files.singleOrNull { it.name == library.mainJar }.shouldNotBeNull()
                val derived = DerivedJarAssembler.assemble(
                    plainJar = jar,
                    classpath = files.filterNot { it == jar },
                    workRoot = tmp.resolve("work"),
                    outJar = tmp.resolve("derived.jar"),
                )
                DerivedTastyLoadSweep().use { it.sweep(derived.jar, tmp) }.shouldBeEmpty()
            }
        }
    }

    private fun libraries(): List<Library> {
        val root = Path.of(
            javaClass.classLoader
                .getResource("consumerFixtures")
                .shouldNotBeNull()
                .toURI(),
        )
        return ConsumerFixtureRunner
            .discover(root)
            .map { ConsumerFixtureSpec.parse(it.resolve("setup.properties")) }
            .mapNotNull { spec -> spec.mainJar?.let { Library("kettle.${spec.library}.files", it) } }
            .distinct()
            .sortedBy { it.mainJar }
    }
}
