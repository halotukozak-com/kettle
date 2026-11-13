package halotukozak.kettle.gradle.spike

import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

/**
 * A hand-built `file://` Maven repo publisher. Correct `.sha1`/`.md5` checksums are the whole point of
 * the shadow-Maven-repo probe, so this writes the real Maven-layout artifact + sidecar checksums by hand
 * rather than shelling out to a build tool's own `publish`.
 */
object LocalMavenRepoFixture {
    enum class ChecksumMode { MATCHING, MISMATCHED, NONE }

    /**
     * Publishes [jar] into [repoRoot] at Maven layout
     * `<group as dirs>/<artifact>/<version>/<artifact>-<version>.jar` with a minimal POM and, per
     * [checksumMode], `.sha1`/`.md5` sidecars for BOTH files.
     *
     * MISMATCHED writes [checksumSourceJar]'s digests next to [jar]'s bytes -- the exact shape needed
     * for a shadow jar claiming the original's published hash.
     */
    @IgnorableReturnValue
    fun publishJar(
        repoRoot: Path,
        group: String = "com.example",
        artifact: String,
        version: String,
        jar: Path,
        checksumMode: ChecksumMode = ChecksumMode.MATCHING,
        checksumSourceJar: Path? = null,
    ): Path {
        val artifactDir = Files.createDirectories(
            group
                .split(".")
                .fold(repoRoot) { acc, segment -> acc.resolve(segment) }
                .resolve(artifact)
                .resolve(version),
        )
        val jarTarget = artifactDir.resolve("$artifact-$version.jar")
        Files.copy(jar, jarTarget, java.nio.file.StandardCopyOption.REPLACE_EXISTING)

        val pomTarget = artifactDir.resolve("$artifact-$version.pom")
        val pomText = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>$group</groupId>
              <artifactId>$artifact</artifactId>
              <version>$version</version>
              <packaging>jar</packaging>
            </project>
        """.trimIndent() + "\n"
        Files.writeString(pomTarget, pomText)

        if (checksumMode != ChecksumMode.NONE) {
            val digestSource = when (checksumMode) {
                ChecksumMode.MATCHING -> {
                    jar
                }

                ChecksumMode.MISMATCHED -> {
                    withClue("checksumSourceJar is required when checksumMode == MISMATCHED") {
                        checksumSourceJar.shouldNotBeNull()
                    }
                }

                ChecksumMode.NONE -> {
                    fail("unreachable")
                }
            }
            writeChecksums(jarTarget, digestSource)
            writeChecksums(pomTarget, pomTarget)
        }

        return jarTarget
    }

    private fun writeChecksums(target: Path, digestSource: Path) {
        Files.writeString(Path.of("$target.sha1"), sha1(digestSource))
        Files.writeString(Path.of("$target.md5"), md5(digestSource))
    }

    /**
     * Compiles a single-class jar with the in-JVM `javax.tools` compiler (the test JVM is a JDK, so no
     * external toolchain is needed) whose `marker()` returns [marker]. Two calls with different markers
     * give byte-divergent jars at the SAME FQN -- the shadow-vs-original pair this probe resolves between.
     */
    fun buildMarkerJar(workDir: Path, marker: String): Path {
        val compiler = withClue("no system Java compiler -- the spike must run on a JDK, not a JRE") {
            ToolProvider.getSystemJavaCompiler().shouldNotBeNull()
        }

        val sourceDir = Files.createDirectories(workDir.resolve("src-$marker/com/example"))
        val javaSource = sourceDir.resolve("Foo.java")
        Files.writeString(
            javaSource,
            """
            package com.example;
            public class Foo {
                public static String marker() { return "$marker"; }
            }
            """.trimIndent() + "\n",
        )

        val classesDir = Files.createDirectories(workDir.resolve("classes-$marker"))
        val exit = compiler.run(
            null,
            null,
            null,
            "-d",
            classesDir.toString(),
            javaSource.toString(),
        )
        withClue({ "javac failed compiling $javaSource (exit=$exit)" }) {
            exit shouldBe 0
        }

        val classFile = classesDir.resolve("com/example/Foo.class")
        val jarPath = workDir.resolve("foo-1.0-$marker.jar")
        JarOutputStream(Files.newOutputStream(jarPath)).use { jarOut ->
            jarOut.putNextEntry(JarEntry("com/example/Foo.class"))
            jarOut.write(Files.readAllBytes(classFile))
            jarOut.closeEntry()
        }
        return jarPath
    }

    fun sha256(file: Path): String = digest(file, "SHA-256")

    fun sha1(file: Path): String = digest(file, "SHA-1")

    private fun md5(file: Path): String = digest(file, "MD5")

    /** Lowercase hex, NO trailing newline (Maven/coursier convention). */
    private fun digest(file: Path, algorithm: String): String {
        val bytes = MessageDigest.getInstance(algorithm).digest(Files.readAllBytes(file))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
