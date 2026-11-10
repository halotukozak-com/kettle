package dev.kettle.consumer

import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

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
        result.jar.shouldExist()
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
        result.skipped.shouldBeEmpty()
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
        val inputNames = ZipFile(dataEnumSealedFixtureJar.toFile()).files().names
        val outputNames = ZipFile(result.jar.toFile()).files().names
        outputNames shouldContainAll inputNames
        outputNames.shouldExist { it.endsWith(".tasty") }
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
        val leaked = ZipFile(result.jar.toFile()).names.filter { it.endsWith(".kettle-backing") }
        leaked.shouldBeEmpty()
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

        val inputBytes = ZipFile(dataEnumSealedFixtureJar.toFile())
            .getBytes("kettle/dataenum/Money.class")!!
            .toString(Charsets.ISO_8859_1)
        withClue("the INPUT jar's Money.class must not already carry a TASTY attribute") {
            inputBytes shouldNotContain "TASTY"
        }

        val outputBytes =
            ZipFile(result.jar.toFile()).getBytes("kettle/dataenum/Money.class")!!.toString(Charsets.ISO_8859_1)
        withClue("expected the OUTPUT jar's Money.class to carry a TASTY attribute") {
            outputBytes shouldContain "TASTY"
        }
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
        result.frontEndDiagnostics.shouldBeEmpty()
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
        result.skipped.shouldBeEmpty()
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
        val outputNames = ZipFile(result.jar.toFile()).files().names
        outputNames.shouldExist { it.endsWith(".tasty") }
    }
}
