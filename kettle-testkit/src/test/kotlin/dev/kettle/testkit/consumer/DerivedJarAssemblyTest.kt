package dev.kettle.testkit.consumer

import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.testkit.ConsumerJarOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Structural-only assertions on the [DerivedJarAssembler]'s output — no scalac, leg-independent. The
 * behavioural (rung-3, both-legs) proof lives in `ConsumerJarProofTest`.
 */
class DerivedJarAssemblyTest {
    private fun entryBytes(jar: Path, name: String): ByteArray? = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: return null
        zip.getInputStream(entry).use { it.readBytes() }
    }

    private fun entryExists(jar: Path, name: String): Boolean = ZipFile(jar.toFile()).use { zip ->
        zip.getEntry(name) != null
    }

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
        assertTrue(pointBytes != null, "expected kettle/sample/Point.class in the derived jar")
        val ascii = String(pointBytes!!, Charsets.ISO_8859_1)
        assertTrue(ascii.contains("TASTY"), "expected Point.class to carry a TASTY attribute")

        assertFalse(
            entryExists(result.derivedJar, "Point.class"),
            "a root-level Point.class means the .tasty was written at the wrong package path",
        )

        // Untouched classes (never referenced by ToyKModule) stay plain Java-interop — part of the
        // Blocker A answer too: only what Kettle was told about gets a TASTY attribute.
        for (untouched in ["kettle/sample/Pair2.class", "kettle/sample/Color.class", "kettle/sample/Out.class"]) {
            val bytes = entryBytes(result.derivedJar, untouched)
            assertTrue(bytes != null, "expected $untouched to survive the explode/re-jar unchanged")
            assertFalse(
                String(bytes!!, Charsets.ISO_8859_1).contains("TASTY"),
                "$untouched should NOT carry a TASTY attribute — ToyKModule never described it",
            )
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
        assertTrue(uuid.size == 16, "uuidOf must return exactly 16 bytes, got ${uuid.size}")

        val classAscii = classBytes.toList()
        val uuidList = uuid.toList()
        val found = (0..classAscii.size - uuidList.size).any { start ->
            classAscii.subList(start, start + uuidList.size) == uuidList
        }
        assertTrue(found, "expected Point.tasty's 16 UUID bytes to appear verbatim in Point.class")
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
        assertTrue(result.skipped.isEmpty(), "expected no runtime-backing skips, got: ${result.skipped}")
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
        ZipFile(result.derivedJar.toFile()).use { zip ->
            val leaked = zip
                .entries()
                .asSequence()
                .filter { it.name.endsWith(".kettle-backing") }
                .toList()
            assertTrue(leaked.isEmpty(), "expected no leaked .kettle-backing sidecars, got: ${leaked.map { it.name }}")
        }
    }
}
