package dev.kettle.consumer

import dev.kettle.emitter.classfile.TastyAttributionPass
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * DJAR-03's determinism, criterion 1's untouched-cache-artifact property, and the 3.8.4-only bare-`.tasty`
 * compile-time trap guard (`.planning/STATE.md` "Phase 20 close" hazard #1) -- all proven for the REAL,
 * production `DerivedJarAssembler` against the `dataEnumSealedFixture` jar. No scalac anywhere in this
 * test -- purely structural/byte-level.
 */
class DeterministicAssemblyTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun entryNames(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
        zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toSet()
    }

    private fun entryBytes(jar: Path, name: String): ByteArray? = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: return null
        zip.getInputStream(entry).use { it.readBytes() }
    }

    @Test
    fun `assembling the same fixture jar twice into two fresh work dirs yields byte-identical derived jars`(
        @TempDir tmp: Path,
    ) {
        val workA = Files.createDirectories(tmp.resolve("run-a"))
        val workB = Files.createDirectories(tmp.resolve("run-b"))

        val resultA =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = workA,
                outJar = workA.resolve("derived-a.jar"),
            )
        val resultB =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = workB,
                outJar = workB.resolve("derived-b.jar"),
            )

        val bytesA = Files.readAllBytes(resultA.jar)
        val bytesB = Files.readAllBytes(resultB.jar)
        assertTrue(
            bytesA.contentEquals(bytesB),
            "expected byte-identical derived jars across two independent assemblies",
        )

        val digestA = sha256(bytesA)
        val digestB = sha256(bytesB)
        assertEquals(digestA, digestB, "expected matching SHA-256 digests -- what a build cache would key on")

        println("Kettle DJAR-03 evidence: derived jar SHA-256 (both assemblies) = $digestA")
    }

    @Test
    fun `the input fixture jar is byte-unchanged and its mtime is unchanged after assembly`(
        @TempDir tmp: Path,
    ) {
        val beforeBytes = Files.readAllBytes(dataEnumSealedFixtureJar)
        val beforeDigest = sha256(beforeBytes)
        val beforeMtime = Files.getLastModifiedTime(dataEnumSealedFixtureJar)

        DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )

        val afterBytes = Files.readAllBytes(dataEnumSealedFixtureJar)
        val afterDigest = sha256(afterBytes)
        val afterMtime = Files.getLastModifiedTime(dataEnumSealedFixtureJar)

        assertTrue(beforeBytes.contentEquals(afterBytes), "the input jar's bytes must never change")
        assertEquals(beforeDigest, afterDigest, "the input jar's SHA-256 must be identical before and after assembly")
        assertEquals(beforeMtime, afterMtime, "the input jar's last-modified time must be unchanged")

        println("Kettle criterion-1 evidence: input jar SHA-256 before = $beforeDigest, after = $afterDigest")
    }

    @Test
    fun `every tasty entry has a sibling class carrying the matching TASTY attribute -- zero orphans`(
        @TempDir tmp: Path,
    ) {
        val result =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("derived.jar"),
            )

        val names = entryNames(result.jar)
        val tastyEntries = names.filter { it.endsWith(".tasty") }
        assertTrue(tastyEntries.isNotEmpty(), "expected at least one .tasty entry to check")

        for (tastyName in tastyEntries) {
            val className = tastyName.removeSuffix(".tasty") + ".class"
            assertTrue(className in names, "orphan .tasty found: $tastyName has no sibling $className")

            val tastyBytes = requireNotNull(entryBytes(result.jar, tastyName))
            val classBytes = requireNotNull(entryBytes(result.jar, className))
            val classAscii = String(classBytes, Charsets.ISO_8859_1)
            assertTrue(
                classAscii.contains("TASTY"),
                "$className has no TASTY attribute -- would arm the 3.8.4-only bare-.tasty trap",
            )

            val expectedUuid = TastyAttributionPass.uuidOf(tastyBytes)
            assertEquals(16, expectedUuid.size, "uuidOf must return exactly 16 bytes")
            val classBytesList = classBytes.toList()
            val uuidList = expectedUuid.toList()
            val found =
                (0..classBytesList.size - uuidList.size).any { start ->
                    classBytesList.subList(start, start + uuidList.size) == uuidList
                }
            assertTrue(found, "expected $tastyName's 16 UUID bytes to appear verbatim in $className")
        }
    }

    @Test
    fun `every entry in the input jar survives into the derived jar`(
        @TempDir tmp: Path,
    ) {
        val result =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("derived.jar"),
            )
        val inputNames = entryNames(dataEnumSealedFixtureJar)
        val outputNames = entryNames(result.jar)
        assertTrue(
            outputNames.containsAll(inputNames),
            "derived jar dropped input entries: ${inputNames - outputNames}",
        )
    }
}
