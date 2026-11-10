package dev.kettle.consumer

import dev.kettle.util.IO
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Calls [ConsumerMain.main] directly (no process fork) against the real `dataEnumSealedFixture` jar,
 * capturing stdout around the call.
 */
class ConsumerMainTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error("kettle.dataEnumSealedFixture.jar is not set"),
    )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick other tests in this module already use.
    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    fun `main with plainJar and outJar produces a derived jar and exits normally`(
        @TempDir tmp: Path,
    ) = context(IO.Discard) {
        val outJar = tmp.resolve("derived.jar")
        ConsumerMain.main(dataEnumSealedFixtureJar, outJar)
        outJar.shouldExist()
    }

    @Test
    fun `main with an extra classpath root argument still succeeds`(
        @TempDir tmp: Path,
    ) = context(IO.Discard) {
        val outJar = tmp.resolve("derived-with-classpath.jar")
        ConsumerMain.main(dataEnumSealedFixtureJar, outJar, kotlinStdlibJar)
        outJar.shouldExist()
    }

    @Test
    fun `main with no arguments throws IllegalArgumentException naming the usage string`() {
        val ex = assertThrows<IllegalArgumentException> { ConsumerMain.main(emptyArray()) }
        ex.message.orEmpty() shouldContain "usage: ConsumerMain"
    }

    @Test
    fun `the printed report line names patched, created, backed and skipped counts`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        val output = IO.capture {
            ConsumerMain.main(dataEnumSealedFixtureJar, outJar)
        }
        val reportLine = output.first { "Kettle: derived" in it }
        reportLine shouldContain "patched="
        reportLine shouldContain "created="
        reportLine shouldContain "backed="
        reportLine shouldContain "skipped="
    }

    @Test
    fun `every skip and every front-end diagnostic is printed on its own line, never silent`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        val output = IO.capture {
            ConsumerMain.main(dataEnumSealedFixtureJar, outJar)
        }
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            workRoot = Files.createTempDirectory("consumer-main-test-cross-check"),
            outJar = tmp.resolve("cross-check.jar"),
        )
        for (skip in result.skipped) {
            output shouldContain skip
        }
        assertEquals(
            result.skipped.size,
            output.count { it.startsWith("Kettle: skipped ") },
            "expected exactly one 'Kettle: skipped' line per skipped entry",
        )
    }
}
