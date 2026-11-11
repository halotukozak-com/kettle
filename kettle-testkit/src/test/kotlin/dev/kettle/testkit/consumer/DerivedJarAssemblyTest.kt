package dev.kettle.testkit.consumer

import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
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
        withClue("expected kettle/sample/Point.class in the derived jar") {
            pointBytes.shouldNotBeNull()
        }
        val ascii = pointBytes!!.toString(Charsets.ISO_8859_1)
        withClue("expected Point.class to carry a TASTY attribute") {
            ascii shouldContain "TASTY"
        }

        withClue("a root-level Point.class means the .tasty was written at the wrong package path") {
            ZipFile(result.derivedJar.toFile()).use { zip -> zip.getEntry("Point.class") != null }.shouldBeFalse()
        }

        // Untouched classes (never referenced by ToyKModule) stay plain Java-interop — part of the
        // Blocker A answer too: only what Kettle was told about gets a TASTY attribute.
        for (untouched in ["kettle/sample/Pair2.class", "kettle/sample/Color.class", "kettle/sample/Out.class"]) {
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

        val tastyBytes = requireNotNull(entryBytes(result.derivedJar, "kettle/sample/Point.tasty"))
        val classBytes = requireNotNull(entryBytes(result.derivedJar, "kettle/sample/Point.class"))

        val uuid = TastyAttributionPass.uuidOf(tastyBytes)
        uuid.shouldHaveSize(16)

        val classAscii = classBytes.toList()
        val uuidList = uuid.toList()
        val found = (0..classAscii.size - uuidList.size).any { start ->
            classAscii.subList(start, start + uuidList.size) == uuidList
        }
        withClue("expected Point.tasty's 16 UUID bytes to appear verbatim in Point.class") {
            found.shouldBeTrue()
        }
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
