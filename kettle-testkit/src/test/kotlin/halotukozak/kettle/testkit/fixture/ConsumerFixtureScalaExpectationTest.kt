package halotukozak.kettle.testkit.fixture

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ConsumerFixtureScalaExpectationTest {
    private fun spec(root: Path, vararg extra: String): ConsumerFixtureSpec {
        val setup = root.resolve("setup.properties")
        Files.writeString(
            setup,
            (
                ["library=lib", "entryPoint=a.B.run", "expect=compile-error", "description=probe"] + extra
            ).joinToString("\n"),
        )
        return ConsumerFixtureSpec.parse(setup)
    }

    @Test
    fun `a fixture without expectFromScala keeps its expectation on every Scala version`(
        @TempDir root: Path,
    ) {
        val spec = spec(root)

        spec.expectFor("3.3.9") shouldEqual Expect.COMPILE_ERROR
        spec.expectFor("3.10.1") shouldEqual Expect.COMPILE_ERROR
        spec.checkFileFor("3.10.1") shouldEqual "expected.check"
    }

    @Test
    fun `output is a spelling of the expectation that compares what the entry point prints`(
        @TempDir root: Path,
    ) {
        Expect.parse("output") shouldEqual Expect.OUTPUT
        Expect.parse("OUTPUT") shouldEqual Expect.OUTPUT
        spec(root, "expectFromScala=3.10:output").expectFor("3.10.1") shouldEqual Expect.OUTPUT
    }

    @Test
    fun `expectFromScala changes the expectation and the check file from that Scala line on`(
        @TempDir root: Path,
    ) {
        val spec = spec(root, "expectFromScala=3.10:success")

        spec.expectFor("3.3.9") shouldEqual Expect.COMPILE_ERROR
        spec.expectFor("3.9.0") shouldEqual Expect.COMPILE_ERROR
        spec.expectFor("3.10.0") shouldEqual Expect.SUCCESS
        spec.expectFor("3.10.1") shouldEqual Expect.SUCCESS
        spec.checkFileFor("3.9.0") shouldEqual "expected.check"
        spec.checkFileFor("3.10.1") shouldEqual "expected.from-scala.check"
    }

    @Test
    fun `a malformed expectFromScala is rejected`(
        @TempDir root: Path,
    ) {
        shouldThrow<IllegalStateException> { spec(root, "expectFromScala=3.10") }
        shouldThrow<IllegalStateException> { spec(root, "expectFromScala=three:success") }
        shouldThrow<IllegalStateException> { spec(root, "expectFromScala=3.10:maybe") }
    }
}
