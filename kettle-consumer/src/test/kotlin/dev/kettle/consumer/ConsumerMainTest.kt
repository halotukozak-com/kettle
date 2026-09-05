package dev.kettle.consumer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/**
 * Calls [ConsumerMain.main] directly (no process fork) against the real `dataEnumSealedFixture` jar,
 * capturing stdout around the call.
 */
class ConsumerMainTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set"),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick 20-02/20-04/20-05/20-06's own tests already use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private fun captureStdout(block: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        System.setOut(PrintStream(buffer))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return buffer.toString()
    }

    @Test
    fun `main with plainJar and outJar produces a derived jar and exits normally`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        captureStdout {
            ConsumerMain.main(arrayOf(dataEnumSealedFixtureJar.toString(), outJar.toString()))
        }
        assertTrue(Files.exists(outJar), "expected a derived jar at $outJar")
    }

    @Test
    fun `main with an extra classpath root argument still succeeds`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived-with-classpath.jar")
        captureStdout {
            ConsumerMain.main(
                arrayOf(dataEnumSealedFixtureJar.toString(), outJar.toString(), kotlinStdlibJar.toString()),
            )
        }
        assertTrue(Files.exists(outJar), "expected a derived jar at $outJar")
    }

    @Test
    fun `main with no arguments throws IllegalArgumentException naming the usage string`() {
        val ex = assertThrows(IllegalArgumentException::class.java) { ConsumerMain.main(emptyArray()) }
        assertTrue(
            ex.message.orEmpty().contains("usage: ConsumerMain"),
            "expected the usage string in the exception message, got: ${ex.message}",
        )
    }

    @Test
    fun `the printed report line names patched, created, backed and skipped counts`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        val output =
            captureStdout {
                ConsumerMain.main(arrayOf(dataEnumSealedFixtureJar.toString(), outJar.toString()))
            }
        val reportLine = output.lines().first { it.contains("Kettle: derived") }
        assertTrue(reportLine.contains("patched="), "expected a patched= count, got: $reportLine")
        assertTrue(reportLine.contains("created="), "expected a created= count, got: $reportLine")
        assertTrue(reportLine.contains("backed="), "expected a backed= count, got: $reportLine")
        assertTrue(reportLine.contains("skipped="), "expected a skipped= count, got: $reportLine")
    }

    @Test
    fun `every skip and every front-end diagnostic is printed on its own line, never silent`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        val output =
            captureStdout {
                ConsumerMain.main(arrayOf(dataEnumSealedFixtureJar.toString(), outJar.toString()))
            }
        val result =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                workRoot = Files.createTempDirectory("consumer-main-test-cross-check"),
                outJar = tmp.resolve("cross-check.jar"),
            )
        result.skipped.forEach { skip ->
            assertTrue(output.contains(skip), "expected the skipped entry '$skip' to be printed, got:\n$output")
        }
        assertEquals(
            result.skipped.size,
            output.lines().count { it.startsWith("Kettle: skipped ") },
            "expected exactly one 'Kettle: skipped' line per skipped entry",
        )
    }
}
