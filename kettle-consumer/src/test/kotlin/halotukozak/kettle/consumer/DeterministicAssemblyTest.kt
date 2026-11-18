package halotukozak.kettle.consumer

import halotukozak.kettle.consumer.support.testing.shouldCarryTastyAttribute
import halotukozak.kettle.consumer.support.testing.shouldContainTastyUuid
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.util.ZipFile
import halotukozak.kettle.util.sha256
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Assembly determinism, the untouched-cache-artifact property, and the 3.8.4-only bare-`.tasty`
 * compile-time trap guard -- all proven for the REAL, production `DerivedJarAssembler` against the
 * `dataEnumSealedFixture` jar. No scalac anywhere in this test -- purely structural/byte-level.
 */
class DeterministicAssemblyTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        withClue("kettle.dataEnumSealedFixture.jar is not set") {
            System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    fun `assembling the same fixture jar twice into two fresh work dirs yields byte-identical derived jars`(
        @TempDir tmp: Path,
    ) {
        val workA = Files.createDirectories(tmp.resolve("run-a"))
        val workB = Files.createDirectories(tmp.resolve("run-b"))

        val resultA = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = workA,
            outJar = workA.resolve("derived-a.jar"),
        )
        val resultB = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = workB,
            outJar = workB.resolve("derived-b.jar"),
        )

        val bytesA = Files.readAllBytes(resultA.jar)
        val bytesB = Files.readAllBytes(resultB.jar)
        bytesA.toList() shouldEqual bytesB.toList()

        val digestA = sha256(bytesA)
        val digestB = sha256(bytesB)
        digestB shouldEqual digestA

        println("Kettle DJAR-03 evidence: derived jar SHA-256 (both assemblies) = $digestA")
    }

    @Test
    fun `the input fixture jar is byte-unchanged and its mtime is unchanged after assembly`(
        @TempDir tmp: Path,
    ) {
        val beforeBytes = Files.readAllBytes(dataEnumSealedFixtureJar)
        val beforeDigest = sha256(beforeBytes)
        val beforeMtime = Files.getLastModifiedTime(dataEnumSealedFixtureJar)

        val derived = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        Files.exists(derived.jar) shouldEqual true

        val afterBytes = Files.readAllBytes(dataEnumSealedFixtureJar)
        val afterDigest = sha256(afterBytes)
        val afterMtime = Files.getLastModifiedTime(dataEnumSealedFixtureJar)

        beforeBytes.toList() shouldEqual afterBytes.toList()
        afterDigest shouldEqual beforeDigest
        afterMtime shouldEqual beforeMtime

        println("Kettle criterion-1 evidence: input jar SHA-256 before = $beforeDigest, after = $afterDigest")
    }

    @Test
    fun `every tasty entry has a sibling class carrying the matching TASTY attribute -- zero orphans`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )

        val names = ZipFile(result.jar.toFile()).names
        val tastyEntries = names.filter { it.endsWith(".tasty") }
        tastyEntries.shouldNotBeEmpty()

        tastyEntries.forAll { tastyName ->
            val className = tastyName.removeSuffix(".tasty") + ".class"
            names shouldContain className

            val tastyBytes = ZipFile(result.jar.toFile()).getBytes(tastyName).shouldNotBeNull()
            val classBytes = ZipFile(result.jar.toFile()).getBytes(className).shouldNotBeNull()
            withClue("$className has no TASTY attribute -- would arm the 3.8.4-only bare-.tasty trap") {
                classBytes.shouldCarryTastyAttribute()
            }

            val expectedUuid = TastyAttributionPass.uuidOf(tastyBytes)
            expectedUuid shouldHaveSize 16
            classBytes shouldContainTastyUuid expectedUuid
        }
    }

    @Test
    fun `every entry in the input jar survives into the derived jar`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val inputNames = ZipFile(dataEnumSealedFixtureJar.toFile()).files().names
        val outputNames = ZipFile(result.jar.toFile()).files().names
        outputNames shouldContainAll inputNames
    }
}
