package halotukozak.kettle.testkit

import halotukozak.kettle.consumer.DerivedJarAssembler
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class TastyMemberExistenceTest {
    private val derivedStdlibJar: Path = System
        .getProperty("java.class.path")
        .orEmpty()
        .split(File.pathSeparator)
        .map { Path.of(it) }
        .singleOrNull { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
        .shouldNotBeNull()

    private val classpath: List<Path> = [ConsumerJarOracle.kotlinStdlibJar] +
        ScalaOracle.classpathEntries +
        System
            .getProperty("java.class.path")
            .split(File.pathSeparator)
            .filter { "kettle-runtime" in it && !it.endsWith("kotlin-stdlib-derived.jar") }
            .map { Path.of(it) }

    @Test
    fun `every member the derived stdlib declares in TASTy has a JVM member or is pinned`() {
        val report = TastyMemberExistence.check(derivedStdlibJar, classpath)
        println(
            "[TastyMemberExistenceTest] kotlin-stdlib: checked=${report.checked} " +
                "misses=${report.misses.size} skips=${report.skips.size}",
        )
        assertMatchesPin(Path.of("src/test/resources/tasty-member-misses/kotlin-stdlib.txt"), report.pinLines())
    }

    @Test
    fun `every member of the derived surface fixture has a JVM member or is pinned`(
        @TempDir tmp: Path
    ) {
        val fixtureJar = Path.of(System.getProperty("kettle.surfaceFixture.jar").shouldNotBeNull())
        val derived = DerivedJarAssembler
            .assemble(
                plainJar = fixtureJar,
                classpath = [ConsumerJarOracle.kotlinStdlibJar],
                workRoot = tmp.resolve("work"),
                outJar = tmp.resolve("surface-derived.jar"),
            ).jar

        val report = TastyMemberExistence
            .check(derived, [ConsumerJarOracle.kotlinStdlibJar] + ScalaOracle.classpathEntries)

        println("[TastyMemberExistenceTest] surface fixture: checked=${report.checked} misses=${report.misses.size}")
        assertMatchesPin(Path.of("src/test/resources/tasty-member-misses/surface-fixture.txt"), report.pinLines())
    }

    @Test
    fun `a class file removed from a jar is reported as a miss`(
        @TempDir tmp: Path
    ) {
        val victim = $$"kotlin/Unit$object$package$.class"
        val trimmed = tmp.resolve("trimmed.jar")
        ZipFile(derivedStdlibJar.toFile()).use { source ->
            ZipOutputStream(Files.newOutputStream(trimmed)).use { out ->
                for (entry in source.entries().asSequence().filter { it.name != victim }) {
                    out.putNextEntry(java.util.zip.ZipEntry(entry.name))
                    source.getInputStream(entry).use { it.copyTo(out) }
                    out.closeEntry()
                }
            }
        }

        val misses = TastyMemberExistence.check(trimmed, classpath).misses.map { it.id }

        misses shouldContain $$"class kotlin/Unit$object$package$"
    }

    private fun assertMatchesPin(pin: Path, actual: List<String>) {
        if (System.getProperty("kettle.updateTastyMemberMisses") == "true") {
            Files.createDirectories(pin.parent)
            Files.write(pin, PIN_HEADER + actual)
            return
        }
        val pinned = Files.readAllLines(pin).filter { it.isNotBlank() && !it.startsWith("#") }
        val added = actual - pinned.toSet()
        val vanished = pinned - actual.toSet()
        withClue(
            "new misses or skips (a real gap, or an erasure the check gets wrong):\n${added.joinToString("\n")}\n" +
                "vanished pinned lines (fixed? re-pin to shrink the file):\n${vanished.joinToString("\n")}\n" +
                "to accept: ./gradlew --no-daemon :kettle-testkit:test --tests '*TastyMemberExistenceTest*' " +
                "-Pkettle.updateTastyMemberMisses=true; see docs/contributing/tasty-member-check.md",
        ) {
            added.shouldBeEmpty()
            vanished.shouldBeEmpty()
            actual shouldContainExactly pinned
        }
    }
}

private val PIN_HEADER = listOf(
    "# Members the derived jar declares in TASTy that no class file provides, one per line.",
    "# Format and update procedure: docs/contributing/tasty-member-check.md",
)
