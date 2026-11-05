package dev.kettle.consumer

import dev.kettle.metadata.MetadataModuleExtractor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Structural-only proof that the REAL, production `DerivedJarAssembler` drives the unchanged
 * mapper/emitter/attribution passes correctly over the `dataEnumSealedFixture` jar, extracting its own
 * `KModule` internally -- never a caller-supplied one. No scalac anywhere in this test -- the behavioural,
 * both-legs rung-3 proof is separate coverage.
 */
class DerivedJarAssemblerTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error("kettle.dataEnumSealedFixture.jar is not set"),
    )

    private val plainOnlyFixtureJar: Path = Path.of(
        System.getProperty("kettle.plainOnlyFixture.jar")
            ?: error("kettle.plainOnlyFixture.jar is not set"),
    )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick other tests in this module already use.
    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private fun inputEntryNames(): List<String> = ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
        zip
            .entries()
            .asSequence()
            .filterNot { it.isDirectory }
            .map { it.name }
            .toList()
    }

    private fun entryBytes(jar: Path, name: String): ByteArray? = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: return null
        zip.getInputStream(entry).use { it.readBytes() }
    }

    @Test
    fun `assemble takes only a plain jar path and a classpath -- no caller-supplied KModule`(
        @TempDir tmp: Path,
    ) {
        // Compiles only if DerivedJarAssembler.assemble has no KModule parameter in its primary signature.
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(Files.exists(result.jar), "expected a derived jar at ${result.jar}")
    }

    @Test
    fun `runtime backing reported no skips on the clean fixture`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(result.skipped.isEmpty(), "expected no runtime-backing skips, got: ${result.skipped}")
    }

    @Test
    fun `the derived jar is a strict superset of the input jar and carries at least one tasty entry`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val inputNames = inputEntryNames().toSet()
        val outputNames = ZipFile(result.jar.toFile()).use { zip ->
            zip
                .entries()
                .asSequence()
                .filterNot { it.isDirectory }
                .map { it.name }
                .toSet()
        }
        assertTrue(
            outputNames.containsAll(inputNames),
            "derived jar dropped input entries: ${inputNames - outputNames}",
        )
        assertTrue(outputNames.any { it.endsWith(".tasty") }, "expected at least one .tasty entry in the derived jar")
    }

    @Test
    fun `no kettle-backing sidecar leaks into the derived jar`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        ZipFile(result.jar.toFile()).use { zip ->
            val leaked = zip
                .entries()
                .asSequence()
                .filter { it.name.endsWith(".kettle-backing") }
                .toList()
            assertTrue(leaked.isEmpty(), "expected no leaked .kettle-backing sidecars, got: ${leaked.map { it.name }}")
        }
    }

    @Test
    fun `Money class carries a TASTY attribute in the output but not in the input`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )

        val inputBytes = requireNotNull(entryBytes(dataEnumSealedFixtureJar, "kettle/dataenum/Money.class"))
        assertFalse(
            String(inputBytes, Charsets.ISO_8859_1).contains("TASTY"),
            "the INPUT jar's Money.class must not already carry a TASTY attribute",
        )

        val outputBytes = requireNotNull(entryBytes(result.jar, "kettle/dataenum/Money.class"))
        assertTrue(
            String(outputBytes, Charsets.ISO_8859_1).contains("TASTY"),
            "expected the OUTPUT jar's Money.class to carry a TASTY attribute",
        )
    }

    @Test
    fun `front-end diagnostics are surfaced verbatim, never swallowed`(
        @TempDir tmp: Path,
    ) {
        // Deliberately omit the stdlib classpath so a possibly-different diagnostic set is produced --
        // whatever the front-end itself reports for THIS exact call must reach the caller unaltered.
        val expected = MetadataModuleExtractor.extractFrom(dataEnumSealedFixtureJar, []).diagnostics

        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [],
            workRoot = tmp,
            outJar = tmp.resolve("derived-no-classpath.jar"),
        )

        assertEquals(
            expected,
            result.frontEndDiagnostics,
            "diagnostics must pass through unaltered, not be hidden or re-derived",
        )
    }

    @Test
    fun `the clean fixture with the stdlib classpath yields zero front-end diagnostics`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(
            result.frontEndDiagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean fixture (21-02 measured), got: ${result.frontEndDiagnostics}",
        )
    }

    @Test
    fun `a genuinely all-plain jar derives with zero exception and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = plainOnlyFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(result.skipped.isEmpty(), "expected no skips on an all-plain jar, got: ${result.skipped}")
    }

    @Test
    fun `the derived jar for a genuinely all-plain jar still carries at least one tasty entry`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler.assemble(
            plainJar = plainOnlyFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val outputNames = ZipFile(result.jar.toFile()).use { zip ->
            zip
                .entries()
                .asSequence()
                .filterNot { it.isDirectory }
                .map { it.name }
                .toSet()
        }
        assertTrue(outputNames.any { it.endsWith(".tasty") }, "expected at least one .tasty entry in the derived jar")
    }
}
