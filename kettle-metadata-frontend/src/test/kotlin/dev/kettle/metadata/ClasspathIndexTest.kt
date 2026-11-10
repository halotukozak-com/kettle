package dev.kettle.metadata

import dev.kettle.util.NES
import dev.kettle.util.ZipFile
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ClasspathIndexTest {
    @Test
    fun `indexes both roots up front, class entries findable per root`() {
        val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
        val names = index.internalNames(coreFixtureJar)
        names shouldContain NES("kettle/core/Point")
        names shouldContain NES("kettle/core/Utils")
    }

    @Test
    fun `cross-jar resolution answers class-vs-interface from the metadata self-report`() {
        // NOTE: kotlin/CharSequence and kotlin/String carry no physical .class file in kotlin-stdlib at all
        // — they are compiler built-ins mapped straight to java.lang.CharSequence/String at the JVM level
        // (measured: `unzip -l kotlin-stdlib-2.4.0.jar` has no such entries). Uses a real interface/
        // final-class pair that DOES ship a genuine .class + @Metadata in kotlin-stdlib instead, out of the
        // SAME different-from-the-fixture jar the test intends to exercise.
        val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
        val sequence = index.resolve(NES("kotlin/sequences/Sequence"))
        val pair = index.resolve(NES("kotlin/Pair"))
        assertNotNull(sequence)
        assertNotNull(pair)
        sequence!!.isInterface.shouldBeTrue()
        pair!!.isInterface.shouldBeFalse()
    }

    @Test
    fun `same-jar resolution partitions the fixture's own interface-impl pair as KotlinAuthored`() {
        val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
        val greeter = index.resolve(NES("kettle/core/Greeter"))
        val english = index.resolve(NES("kettle/core/EnglishGreeter"))

        greeter.shouldBeInstanceOf<ResolvedClassifier.KotlinAuthored>()
        english.shouldBeInstanceOf<ResolvedClassifier.KotlinAuthored>()
        greeter.isInterface.shouldBeTrue()
        english.isInterface.shouldBeFalse()
        assertNotNull(greeter.kmClass)
        assertNotNull(english.kmClass)
    }

    @Test
    fun `an unresolved name returns null and nothing is thrown`() {
        val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
        assertNull(index.resolve(NES("does/not/Exist")))
    }

    @Test
    fun `an exploded directory root resolves identically to a jar root`(
        @TempDir tempDir: Path,
    ) {
        explode(coreFixtureJar, tempDir)
        val index = ClasspathIndex.of(listOf(tempDir))
        val point = index.resolve(NES("kettle/core/Point"))
        assertNotNull(point)
        point.shouldBeInstanceOf<ResolvedClassifier.KotlinAuthored>()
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
        val resolved = index.resolve(NES("kettle/core/Greeter"))
        resolved.shouldBeInstanceOf<ResolvedClassifier.JavaOrMetadataless>()
        resolved.isInterface.shouldBeTrue()
    }

    private fun explode(jar: Path, targetDir: Path) {
        ZipFile(jar.toFile()).use { zip ->
            for (entry in zip.files()) {
                val target = targetDir.resolve(entry.name)
                Files.createDirectories(target.parent)
                zip.getInputStream(entry).use { input -> Files.copy(input, target) }
            }
        }
    }
}
