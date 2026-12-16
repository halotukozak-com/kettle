package halotukozak.kettle.testkit

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipOutputStream

class TastyMemberExistenceTest {
    private val derivedStdlibJar: Path = System
        .getProperty("java.class.path")
        .orEmpty()
        .split(File.pathSeparator)
        .map { Path.of(it) }
        .singleOrNull { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
        .shouldNotBeNull()

    private val classpath: List<Path> = [ConsumerJarOracle.kotlinStdlibJar] + ScalaOracle.classpathEntries

    @Test
    fun `every member the derived stdlib declares in TASTy has a JVM member or a known cause`() {
        val report = TastyMemberExistence.check(derivedStdlibJar, classpath)
        println(
            "[TastyMemberExistenceTest] kotlin-stdlib: checked=${report.checked} " +
                "misses=${report.misses.size} skips=${report.skipCounts}",
        )
        assertOnlyKnownCausesMiss(report, knownCauses())
    }

    @Test
    fun `every member of the derived surface fixture has a JVM member or a known cause`(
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
        assertOnlyKnownCausesMiss(report, emptySet())
        report.skipCounts.keys shouldContain "private class"
    }

    @Test
    fun `a class file removed from a jar is reported as a miss`(
        @TempDir tmp: Path
    ) {
        val victim = $$"kotlin/Unit$object$package$.class"
        val trimmed = tmp.resolve("trimmed.jar")
        ZipFile(derivedStdlibJar.toFile()).use { source ->
            ZipOutputStream(Files.newOutputStream(trimmed)).use { out ->
                for (entry in source.files().filter { it.name != victim }) {
                    out.putNextEntry(java.util.zip.ZipEntry(entry.name))
                    out.write(source.getBytes(entry))
                    out.closeEntry()
                }
            }
        }

        val misses = TastyMemberExistence.check(trimmed, classpath).misses.map { it.id }

        misses shouldContain $$"class kotlin/Unit$object$package$"
    }

    /**
     * Fails on a miss whose cause is not listed in `tasty-member-known-failures.txt`, and on a listed cause that no
     * longer has a miss, so a fixed cause has to be deleted from the file.
     */
    private fun assertOnlyKnownCausesMiss(report: TastyMemberExistence.Report, knownCauses: Set<MissCause>) {
        val missIds = report.misses
            .map { it.id }
            .distinct()
            .sorted()
        val classesWithoutClassFile = missIds
            .filter { it.startsWith("class ") }
            .map { it.removePrefix("class ") }
            .toSet()
        val byCause = missIds.groupBy { MissCause.of(it, classesWithoutClassFile) }

        val unknown = byCause.filterKeys { it !in knownCauses }
        val fixed = knownCauses - byCause.keys
        withClue(
            "misses with a cause that is not in tasty-member-known-failures.txt (file an issue, then list it):\n" +
                unknown.entries.joinToString("\n") { (cause, ids) ->
                    "${cause.label}:\n" + ids.joinToString("\n") { "  $it" }
                } +
                "\nlisted causes with no miss left (fixed: delete the line): ${fixed.joinToString { it.label }}\n" +
                "see docs/contributing/tasty-member-check.md",
        ) {
            unknown.keys.shouldBeEmpty()
            fixed.shouldBeEmpty()
        }
    }

    private fun knownCauses(): Set<MissCause> {
        val text = checkNotNull(javaClass.getResource("/tasty-member-known-failures.txt")) {
            "tasty-member-known-failures.txt is missing"
        }.readText()
        return text
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val (name, issue) = line.split("|").map { it.trim() }
                check(Regex("#\\d+").matches(issue)) { "'$line' must name its GitHub issue as '<cause>|#<number>'" }
                MissCause.valueOf(name)
            }.toSet()
    }
}

/** The cause a miss is filed under; one GitHub issue tracks each. */
private enum class MissCause(val label: String) {
    HYPHENATED_VALUE_CLASS_NAME("member name of a value class with a hyphen and a hash"),
    DURATION("kotlin.time members that take or return a Duration"),
    UNSIGNED_ARRAY("unsigned array extensions"),
    RANGE_ACCESSOR("range accessors"),
    PRIMITIVE_ITERATOR("primitive iterators"),
    VALUE_CLASS_OPERATOR("value class operators"),
    CLASS_WITHOUT_CLASS_FILE("class without a class file"),
    OPERATOR_NAMED("operator mapped to apply"),
    OTHER("unclassified");

    companion object {
        private val CODE_POINT_MINUS = Regex("""^kotlin/text/unicode/CodePoint\.[$]?minus\(""")
        private val HYPHENATED_NAME = Regex("""[$]minus[A-Za-z0-9]""")

        fun of(id: String, classesWithoutClassFile: Set<String>): MissCause {
            val owner = id.substringBefore('.')
            return when {
                id.startsWith("class ") || owner in classesWithoutClassFile -> CLASS_WITHOUT_CLASS_FILE
                owner.startsWith("kotlin/time/") -> DURATION
                owner.startsWith("kotlin/ranges/") -> RANGE_ACCESSOR
                owner.endsWith("Iterator") -> PRIMITIVE_ITERATOR
                CODE_POINT_MINUS.containsMatchIn(id) -> VALUE_CLASS_OPERATOR
                HYPHENATED_NAME.containsMatchIn(id) -> HYPHENATED_VALUE_CLASS_NAME
                owner.startsWith("kotlin/collections/unsigned/") || id.contains(".sumOfU") -> UNSIGNED_ARRAY
                id.contains(".apply(") -> OPERATOR_NAMED
                else -> OTHER
            }
        }
    }
}
