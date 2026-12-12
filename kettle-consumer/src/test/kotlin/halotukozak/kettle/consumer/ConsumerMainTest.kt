package halotukozak.kettle.consumer

import halotukozak.kettle.util.IO
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Calls [ConsumerMain.main] directly (no process fork) against the real `dataEnumSealedFixture` jar,
 * capturing stdout around the call.
 */
class ConsumerMainTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        withClue("kettle.dataEnumSealedFixture.jar is not set") {
            System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        },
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
        val ex = shouldThrow<IllegalArgumentException> { ConsumerMain.main(emptyArray()) }
        ex.message.orEmpty() shouldContain "usage: ConsumerMain"
    }

    @Test
    fun `a features flag naming an unknown feature fails before any jar is read`() {
        val ex = shouldThrow<IllegalArgumentException> {
            ConsumerMain.main(arrayOf("--features=curriedInlne=false", "in.jar", "out.jar"))
        }
        ex.message.orEmpty() shouldContain "unknown feature 'curriedInlne'"
    }

    @Test
    fun `a features flag ahead of the jar paths is accepted and a derived jar is still written`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        ConsumerMain.main(
            arrayOf("--features=curriedInline=false", dataEnumSealedFixtureJar.toString(), outJar.toString()),
        )
        outJar.shouldExist()
    }

    @Test
    fun `a features flag alone is not enough arguments`() {
        val ex = shouldThrow<IllegalArgumentException> {
            ConsumerMain.main(arrayOf("--features=curriedInline=false", "in.jar"))
        }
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
        output shouldContainAll result.skipped
        output.count { it.startsWith("Kettle: skipped ") } shouldEqual result.skipped.size
    }
}
