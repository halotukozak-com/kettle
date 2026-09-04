package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

class ClasspathIndexTest {
    @Test
    fun `indexes both roots up front, class entries findable per root`() {
        val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
        val names = index.internalNames(coreFixtureJar)
        assertTrue(names.contains("kettle/core/Point"))
        assertTrue(names.contains("kettle/core/Utils"))
    }

    @Test
    fun `cross-jar resolution answers class-vs-interface from the metadata self-report`() {
        // NOTE (Rule 1 fix, plan text named kotlin/CharSequence and kotlin/String): those two carry no
        // physical .class file in kotlin-stdlib at all — they are compiler built-ins mapped straight to
        // java.lang.CharSequence/String at the JVM level (measured: `unzip -l kotlin-stdlib-2.4.0.jar` has
        // no such entries). Substituted a real interface/final-class pair that DOES ship a genuine .class +
        // @Metadata in kotlin-stdlib, out of the SAME different-from-the-fixture jar the test intends to
        // exercise.
        val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
        val sequence = index.resolve("kotlin/sequences/Sequence")
        val pair = index.resolve("kotlin/Pair")
        assertNotNull(sequence)
        assertNotNull(pair)
        assertTrue(sequence!!.isInterface)
        assertFalse(pair!!.isInterface)
    }

    @Test
    fun `same-jar resolution partitions the fixture's own interface-impl pair as KotlinAuthored`() {
        val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
        val greeter = index.resolve("kettle/core/Greeter")
        val english = index.resolve("kettle/core/EnglishGreeter")

        assertTrue(greeter is ResolvedClassifier.KotlinAuthored)
        assertTrue(english is ResolvedClassifier.KotlinAuthored)
        assertTrue(greeter!!.isInterface)
        assertFalse(english!!.isInterface)
        assertNotNull((greeter as ResolvedClassifier.KotlinAuthored).kmClass)
        assertNotNull((english as ResolvedClassifier.KotlinAuthored).kmClass)
    }

    @Test
    fun `an unresolved name returns null and nothing is thrown`() {
        val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
        assertNull(index.resolve("does/not/Exist"))
    }

    @Test
    fun `an exploded directory root resolves identically to a jar root`(
        @TempDir tempDir: Path,
    ) {
        explode(coreFixtureJar, tempDir)
        val index = ClasspathIndex.of(listOf(tempDir))
        val point = index.resolve("kettle/core/Point")
        assertNotNull(point)
        assertTrue(point is ResolvedClassifier.KotlinAuthored)
    }

    @Test
    fun `a metadata-less class resolves as JavaOrMetadataless, answered from ASM ACC_INTERFACE`(
        @TempDir tempDir: Path,
    ) {
        val stripped = stripMetadata(coreEntry("kettle/core/Greeter.class"))
        val target = tempDir.resolve("kettle/core/Greeter.class")
        Files.createDirectories(target.parent)
        Files.write(target, stripped)

        val index = ClasspathIndex.of(listOf(tempDir))
        val resolved = index.resolve("kettle/core/Greeter")
        assertTrue(resolved is ResolvedClassifier.JavaOrMetadataless)
        assertTrue(resolved!!.isInterface)
    }

    private fun explode(
        jar: Path,
        targetDir: Path,
    ) {
        ZipFile(jar.toFile()).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.forEach { entry ->
                val target = targetDir.resolve(entry.name)
                Files.createDirectories(target.parent)
                zip.getInputStream(entry).use { input -> Files.copy(input, target) }
            }
        }
    }
}
