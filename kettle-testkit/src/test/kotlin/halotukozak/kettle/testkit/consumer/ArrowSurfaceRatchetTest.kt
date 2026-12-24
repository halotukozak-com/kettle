package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyMemberExistence
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Pins how many public members of the derived Arrow census jars still fail: members scalac cannot reference plus
 * members TASTy declares without a class-file counterpart. The count lives in `arrow-surface-ratchet.txt`; it fails
 * when the measured count rises or drops without the file being lowered, so a fix has to claim its progress.
 * The member existence check reads the derived TASTy with the Scala library on its classpath: without it
 * `@targetName` and the standard definitions are unresolvable, which reports renamed members as missing and aborts
 * the walk of whole classes. Runs only with `-Pkettle.arrowRatchet=true`, from the community workflow.
 */
class ArrowSurfaceRatchetTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val pinned: Int = File(System.getProperty("kettle.arrowRatchet.file").shouldNotBeNull())
        .readText()
        .trim()
        .toInt()

    private val derivedStdlib: List<Path> = System
        .getProperty("java.class.path")
        .orEmpty()
        .split(File.pathSeparator)
        .map { Path.of(it) }
        .filter { it.fileName.toString() == "kotlin-stdlib-derived.jar" }

    private fun censusJars(): Map<String, List<Path>> {
        val candidates = File(System.getProperty("kettle.arrowCensus.file").shouldNotBeNull())
            .readLines()
            .map { it.trim().split(' ') }
            .filter { it.size == 3 && !it[2].startsWith("excluded") && !it[2].startsWith("informational") }
            .map { it[0] }
        return candidates.associateWith { artifact ->
            System
                .getProperty("kettle.arrowCensus.$artifact.files")
                .orEmpty()
                .split(File.pathSeparatorChar)
                .filter { it.isNotBlank() }
                .map { Path.of(it) }
        }
    }

    @Test
    @Timeout(120, unit = TimeUnit.MINUTES)
    fun `the number of failing derived Arrow members matches the pinned count`(
        @TempDir tmp: Path,
    ) {
        assumeTrue(System.getProperty("kettle.arrowRatchet") == "true")
        val census = censusJars()
        val plainJars: Map<String, Path> = census
            .mapNotNull { (artifact, files) ->
                files
                    .singleOrNull {
                        Regex("${Regex.escape(artifact)}(-jvm)?-\\d[^/]*\\.jar").matches(it.fileName.toString())
                    }?.let { artifact to it }
            }.toMap()
        val derivedJars: Map<String, Path> = plainJars.mapValues { (artifact, plain) ->
            val classpath = derivedStdlib + (census.getValue(artifact) - plain) + listOf(kettleRuntimeJar)
            DerivedJarAssembler
                .assemble(plain, classpath, tmp.resolve("$artifact-work"), tmp.resolve("$artifact-derived.jar"))
                .jar
        }
        val derivedByPlain: Map<Path, Path> = plainJars.entries.associate { (artifact, plain) ->
            plain to derivedJars.getValue(artifact)
        }
        var measured = 0
        val failing = mutableListOf<String>()
        for ((artifact, derived) in derivedJars) {
            val classpath = derivedStdlib +
                (census.getValue(artifact) - plainJars.getValue(artifact)).map { derivedByPlain[it] ?: it } +
                listOf(kettleRuntimeJar)
            val members = DerivedSurfaceScalac.listMembers(derived, classpath)
            val failedToReference = DerivedSurfaceScalac
                .check(members, listOf(derived) + classpath, tmp.resolve("$artifact-check"))
                .failed
            val misses = TastyMemberExistence.check(derived, classpath + ScalaOracle.classpathEntries).misses
            println("[ArrowSurfaceRatchetTest] $artifact failed=${failedToReference.size} missing=${misses.size}")
            misses.forEach { println("[ArrowSurfaceRatchetTest]   ${it.id}") }
            failing += failedToReference.map { "$artifact scalac: $it" } + misses.map { "$artifact missing: ${it.id}" }
            measured += failedToReference.size + misses.size
        }
        println("[ArrowSurfaceRatchetTest] measured=$measured pinned=$pinned")
        withClue(failing.joinToString("\n", prefix = "failing members:\n")) { measured shouldEqual pinned }
    }
}
