package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.testing.shouldCarryTastyAttribute
import halotukozak.kettle.testkit.testing.shouldCarryTastyUuid
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Structural-only assertions on the [DerivedJarAssembler]'s output — no scalac, leg-independent. The
 * behavioural (rung-3, both-legs) proof lives in `ConsumerJarProofTest`.
 */
class DerivedJarAssemblyTest {
    @Test
    fun `the derived jar patches kotlincs own Point class at its real package path`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler
            .assembleReporting(
                ConsumerJarOracle.toyFixtureJar,
                ToyKModule.TOY_MODULE,
                tmp,
                tmp.resolve("toy-derived.jar"),
            ).result

        val pointBytes = entryBytes(result.derivedJar, "kettle/sample/Point.class")
        pointBytes.shouldNotBeNull()
        pointBytes shouldCarryTastyAttribute "kettle/sample/Point.class"

        withClue("a root-level Point.class means the .tasty was written at the wrong package path") {
            ZipFile(result.derivedJar.toFile()).use { zip -> zip.getEntry("Point.class") != null }.shouldBeFalse()
        }

        // Untouched classes (never referenced by ToyKModule) stay plain Java-interop — part of the
        // Blocker A answer too: only what Kettle was told about gets a TASTY attribute.
        ["kettle/sample/Pair2.class", "kettle/sample/Color.class", "kettle/sample/Out.class"].forAll { untouched ->
            val bytes = entryBytes(result.derivedJar, untouched)
            bytes.shouldNotBeNull()
            bytes.toString(Charsets.ISO_8859_1) shouldNotContain "TASTY"
        }
    }

    @Test
    fun `the derived jar carries a tasty whose UUID matches the TASTY attribute of its sibling class`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler
            .assembleReporting(
                ConsumerJarOracle.toyFixtureJar,
                ToyKModule.TOY_MODULE,
                tmp,
                tmp.resolve("toy-derived.jar"),
            ).result

        val tastyBytes = entryBytes(result.derivedJar, "kettle/sample/Point.tasty").shouldNotBeNull()
        val classBytes = entryBytes(result.derivedJar, "kettle/sample/Point.class").shouldNotBeNull()

        val uuid = TastyAttributionPass.uuidOf(tastyBytes)
        uuid shouldHaveSize 16

        classBytes.shouldCarryTastyUuid(uuid.toList(), "kettle/sample/Point.class")
    }

    @Test
    fun `runtime backing reported no skips`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler
            .assembleReporting(
                ConsumerJarOracle.toyFixtureJar,
                ToyKModule.TOY_MODULE,
                tmp,
                tmp.resolve("toy-derived.jar"),
            ).result
        result.skipped.shouldBeEmpty()
    }

    @Test
    fun `no kettle-backing sidecar reaches the derived jar`(
        @TempDir tmp: Path,
    ) {
        val result = DerivedJarAssembler
            .assembleReporting(
                ConsumerJarOracle.toyFixtureJar,
                ToyKModule.TOY_MODULE,
                tmp,
                tmp.resolve("toy-derived.jar"),
            ).result
        val leaked = ZipFile(result.derivedJar.toFile()).names.filter { it.endsWith(".kettle-backing") }
        leaked.shouldBeEmpty()
    }
}
