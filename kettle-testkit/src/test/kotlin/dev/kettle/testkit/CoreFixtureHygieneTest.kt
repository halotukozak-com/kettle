package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Grep-hard proof that the core-surface fixture jar (`kettle.core.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built jar that structurally carries every construct the classifier resolver, extractor,
 * and differential tests depend on it having.
 */
class CoreFixtureHygieneTest {
    private val coreFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.coreFixture.jar")
            ?: error("kettle.coreFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test")
        Path.of(raw)
    }

    @Test
    fun `the core fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.coreFixture.jar"))
        assertTrue(Files.exists(coreFixtureJarPath), "core fixture jar does not exist: $coreFixtureJarPath")
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
            assertTrue(names.none { it.contains("dev/kettle") }, "found a dev/kettle entry: $names")
        }
    }

    @Test
    fun `no class in the core fixture jar was produced by Kettle`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
            val classEntries = names.filter { it.endsWith(".class") }
            assertTrue(classEntries.isNotEmpty(), "no .class entries found in the jar: $names")
            classEntries.forEach { entryName ->
                val entry = zip.getEntry(entryName) ?: error("$entryName not found in jar")
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val text = String(bytes, StandardCharsets.ISO_8859_1)
                assertFalse(text.contains("TASTY"), "$entryName unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse(text.contains("dev/kettle"), "$entryName unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the four locked rung-3 constructs are structurally present`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toSet()
            assertTrue("kettle/core/Point.class" in names, "missing kettle/core/Point.class: $names")
            assertTrue("kettle/core/Crate.class" in names, "missing kettle/core/Crate.class: $names")
            assertTrue("kettle/core/Sink.class" in names, "missing kettle/core/Sink.class: $names")
            assertTrue("kettle/core/Registry.class" in names, "missing kettle/core/Registry.class: $names")
            assertTrue(
                $$"kettle/core/Widget$Companion.class" in names,
                $$"missing kettle/core/Widget$Companion.class: $$names",
            )
        }
    }

    @Test
    fun `the multifile facade shape is real, not simulated`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toSet()
            assertTrue("kettle/core/Utils.class" in names, "missing kettle/core/Utils.class: $names")
            val partNames = names.filter { Regex("""^kettle/core/Utils__.+\.class$""").matches(it) }
            assertTrue(
                partNames.size == 2,
                "expected exactly two kettle/core/Utils__*.class part entries, measured: $partNames (full jar: $names)",
            )
        }
    }

    @Test
    fun `Greeter is an interface and EnglishGreeter is not`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val greeterEntry = zip.getEntry("kettle/core/Greeter.class") ?: error("Greeter.class not found in jar")
            val greeterBytes = zip.getInputStream(greeterEntry).use { it.readBytes() }
            val greeterAccess = ClassReader(greeterBytes).access
            assertTrue(
                (greeterAccess and Opcodes.ACC_INTERFACE) != 0,
                "kettle/core/Greeter.class does not carry ACC_INTERFACE (access=$greeterAccess)",
            )

            val implEntry =
                zip.getEntry("kettle/core/EnglishGreeter.class") ?: error("EnglishGreeter.class not found in jar")
            val implBytes = zip.getInputStream(implEntry).use { it.readBytes() }
            val implAccess = ClassReader(implBytes).access
            assertFalse(
                (implAccess and Opcodes.ACC_INTERFACE) != 0,
                "kettle/core/EnglishGreeter.class unexpectedly carries ACC_INTERFACE (access=$implAccess)",
            )
        }
    }
}
