package dev.kettle.plugin

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * The rich kotlin-reflect surface works only when the consumer supplies kotlin-reflect.jar; the lightweight
 * surface works either way. The consumer runs live in the `kreflectrich-*` fixture folders; what stays here
 * are the classpath preconditions that make the absent leg trustworthy.
 */
class KReflectRichSurfaceAcceptanceTest {
    @Test
    fun `the injected kotlin-reflect jar is a real kotlin-reflect file`() {
        val kotlinReflectJar = Path.of(
            System.getProperty("kettle.kotlinReflect.jar")
                ?: error(
                    "kettle.kotlinReflect.jar is not set -- the test task must inject the resolved kotlin-reflect jar",
                ),
        )
        assertTrue(Files.isRegularFile(kotlinReflectJar), "expected a real kotlin-reflect jar at $kotlinReflectJar")
        assertTrue(
            kotlinReflectJar.fileName.toString().startsWith("kotlin-reflect-"),
            "expected a kotlin-reflect-*.jar file name; got: ${kotlinReflectJar.fileName}",
        )
    }

    @Test
    fun `the scalaOracle classpath carries no kotlin-reflect jar of its own`() {
        val scalaOracleClasspath = System.getProperty("kettle.scalaOracle.classpath")!!.split(File.pathSeparator)
        val offendingEntries = scalaOracleClasspath.filter {
            Path.of(it).fileName.toString().startsWith("kotlin-reflect")
        }
        assertTrue(
            offendingEntries.isEmpty(),
            "the scalaOracle classpath must carry no kotlin-reflect jar of its own, so the absent leg stays " +
                "trustworthy; found: $offendingEntries",
        )
    }
}
