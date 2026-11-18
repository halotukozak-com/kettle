package halotukozak.kettle.testkit.testing

import halotukozak.kettle.testkit.ScalaCompileResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import java.nio.file.Path

class ScalaCompileMatchersTest {
    private val succeeded =
        ScalaCompileResult(success = true, errorCount = 0, output = "all good", outDir = Path.of("out"))
    private val failed =
        ScalaCompileResult(success = false, errorCount = 2, output = "Foo.scala: not found", outDir = Path.of("out"))

    @Test
    fun `shouldCompile returns the result when the compilation succeeded`() {
        succeeded.shouldCompile() shouldEqual succeeded
    }

    @Test
    fun `shouldCompile fails with the error count and the compiler output`() {
        val error = shouldThrow<AssertionError> { failed.shouldCompile() }

        error.message.orEmpty() shouldContain
            "compilation should have succeeded but failed with 2 errors:\nFoo.scala: not found"
    }

    @Test
    fun `shouldNotCompile returns the result when the compilation was rejected`() {
        failed.shouldNotCompile() shouldEqual failed
    }

    @Test
    fun `shouldNotCompile fails with the compiler output of the successful run`() {
        val error = shouldThrow<AssertionError> { succeeded.shouldNotCompile() }

        error.message.orEmpty() shouldContain "compilation should have failed but succeeded:\nall good"
    }
}
