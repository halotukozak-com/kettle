package dev.kettle.consumer.support

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Real-jar-fixture coverage of [KotlinJarClassifier], mirroring
 * `dev.kettle.gradle.StdlibPassThroughTest`'s hand-built-jar approach: every fixture is a genuine zip
 * written to a JUnit `@TempDir` via [ZipOutputStream] -- no test doubles, no resolved real stdlib jar
 * (this module has no such configuration and must stay dependency-free). Each of the three
 * `isKotlinRuntimeJar` signals is tripped independently, the negative cases use real-shaped Arrow / Scala
 * jar names, and both `carriesKotlinMetadata` branches are exercised.
 */
class KotlinJarClassifierTest {
    // --- isKotlinRuntimeJar: signal 1, filename prefix alone --------------------------------------

    @Test
    fun `isKotlinRuntimeJar true on filename prefix alone`(
        @TempDir dir: Path,
    ) {
        for (
        name in
        listOf(
            "kotlin-stdlib-2.4.0.jar",
            "kotlin-stdlib-jdk8-1.9.0.jar",
            "kotlin-stdlib-jdk7-1.9.0.jar",
            "kotlin-stdlib-common-1.9.0.jar",
            "kotlin-reflect-2.4.0.jar",
            "annotations-13.0.jar",
        )
        ) {
            val jar = writeJar(dir, name, emptyMap())
            assertTrue(
                KotlinJarClassifier.isKotlinRuntimeJar(jar),
                "expected isKotlinRuntimeJar($name) true on the filename-prefix signal alone",
            )
            Files.delete(jar.toPath())
        }
    }

    // --- isKotlinRuntimeJar: signal 2, Kotlin-Runtime-Component manifest line alone ---------------

    @Test
    fun `isKotlinRuntimeJar true on Kotlin-Runtime-Component manifest line alone`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "totally-unrelated-name.jar",
            mapOf(
                "META-INF/MANIFEST.MF" to
                    (
                        "Manifest-Version: 1.0\r\n" +
                            "Implementation-Title: kotlin-stdlib\r\n" +
                            "Kotlin-Runtime-Component: Main\r\n"
                    ).toByteArray(Charsets.UTF_8),
            ),
        )
        assertTrue(KotlinJarClassifier.isKotlinRuntimeJar(jar))
    }

    // --- isKotlinRuntimeJar: signal 3, kotlin_module entry alone ---------------------------------

    @Test
    fun `isKotlinRuntimeJar true on kotlin_module entry alone`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "whatever.jar",
            mapOf("META-INF/kotlin-stdlib-jdk8.kotlin_module" to ByteArray(0)),
        )
        assertTrue(KotlinJarClassifier.isKotlinRuntimeJar(jar))
    }

    // --- isKotlinRuntimeJar: negative cases ------------------------------------------------------

    @Test
    fun `isKotlinRuntimeJar false for real-shaped Arrow jar name even when it carries kotlin Metadata`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "arrow-core-jvm-2.2.3.jar",
            mapOf("arrow/core/Foo.class" to metadataCarryingClassBytes()),
        )
        assertFalse(
            KotlinJarClassifier.isKotlinRuntimeJar(jar),
            "name/manifest/module signals all miss -- @Metadata presence is irrelevant to isKotlinRuntimeJar",
        )
    }

    @Test
    fun `isKotlinRuntimeJar false for scala3-library jar name`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(dir, "scala3-library_3-3.3.8.jar", emptyMap())
        assertFalse(KotlinJarClassifier.isKotlinRuntimeJar(jar))
    }

    // kotlinx-coroutines-core was listed in the filename-prefix denylist pre-v1.7, when suspend fun/
    // coroutines had no representable Scala 3 shape. It is now fully derivable (kettle-coroutines-runtime,
    // v1.7/v2.0) -- a real consumer-side jar must be derived, not passed through unchanged, or every
    // derived suspend-function signature on it silently reverts to raw, undereived Kotlin bytecode
    // (measured via examples/coroutines-showcase: `Dispatchers.getDefault()` instead of `.Default`,
    // `Flow.collect`'s raw positional `Continuation`/`Object` instead of a derived union return).
    @Test
    fun `isKotlinRuntimeJar false for kotlinx-coroutines-core jar name`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(dir, "kotlinx-coroutines-core-1.8.0.jar", emptyMap())
        assertFalse(KotlinJarClassifier.isKotlinRuntimeJar(jar))
    }

    @Test
    fun `isKotlinRuntimeJar false for a non-existent file`() {
        assertFalse(KotlinJarClassifier.isKotlinRuntimeJar(File("/no/such.jar")))
    }

    // --- carriesKotlinMetadata ----------------------------------------------------------------------

    @Test
    fun `carriesKotlinMetadata true when a class references kotlin Metadata`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "widget-lib-1.0.jar",
            mapOf("pkg/Widget.class" to metadataCarryingClassBytes()),
        )
        assertTrue(KotlinJarClassifier.carriesKotlinMetadata(jar))
    }

    @Test
    fun `carriesKotlinMetadata false for a pure-Java jar`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "plain-java-1.0.jar",
            mapOf("pkg/Plain.class" to "no marker here, just plain bytes".toByteArray(Charsets.UTF_8)),
        )
        assertFalse(KotlinJarClassifier.carriesKotlinMetadata(jar))
    }

    @Test
    fun `carriesKotlinMetadata false for a jar with no class entries`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "docs-only-1.0.jar",
            mapOf("README.txt" to "kotlin/Metadata mentioned only in prose".toByteArray(Charsets.UTF_8)),
        )
        assertFalse(KotlinJarClassifier.carriesKotlinMetadata(jar))
    }

    @Test
    fun `carriesKotlinMetadata false for a non-existent file`() {
        assertFalse(KotlinJarClassifier.carriesKotlinMetadata(File("/no/such.jar")))
    }

    @Test
    fun `carriesKotlinMetadata ignores directory entries`(
        @TempDir dir: Path,
    ) {
        val jar = writeJar(
            dir,
            "with-dirs-1.0.jar",
            linkedMapOf(
                "pkg/" to ByteArray(0),
                "pkg/Plain.class" to "plain non-Kotlin class bytes".toByteArray(Charsets.UTF_8),
            ),
        )
        assertFalse(KotlinJarClassifier.carriesKotlinMetadata(jar))
    }

    // --- helpers ----------------------------------------------------------------------------------

    /** Class-file bytes that contain the ASCII sequence `kotlin/Metadata`, as a real kotlinc-compiled
     *  class's constant pool would. */
    private fun metadataCarryingClassBytes(): ByteArray =
        byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()) +
            "fake constant pool ... Lkotlin/Metadata; ... rest".toByteArray(Charsets.UTF_8)

    /** Writes a genuine zip at [dir]/[name]. A key ending in `/` is written as a directory entry. */
    private fun writeJar(
        dir: Path,
        name: String,
        entries: Map<String, ByteArray>,
    ): File {
        val jar = dir.resolve(name)
        ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
            for ((entryName, bytes) in entries) {
                zip.putNextEntry(ZipEntry(entryName))
                if (!entryName.endsWith("/")) {
                    zip.write(bytes)
                }
                zip.closeEntry()
            }
        }
        return jar.toFile()
    }
}
