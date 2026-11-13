package halotukozak.kettle.emitter.testing

import halotukozak.kettle.testkit.ScalaCompileResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import java.nio.file.Path

class EmitterMatchersTest {
    private fun result(success: Boolean, output: String) = ScalaCompileResult(
        success = success,
        errorCount = if (success) 0 else 2,
        output = output,
        outDir = Path.of("out"),
    )

    @Test
    fun `shouldCompile passes on a successful compilation`() {
        result(success = true, output = "").shouldCompile()
    }

    @Test
    fun `shouldCompile fails with the error count and the compiler output`() {
        val error =
            shouldThrow<AssertionError> { result(success = false, output = "boom.scala: not found").shouldCompile() }

        error.message.orEmpty() shouldContain
            "scalac rejected the sources with 2 error(s), output:\nboom.scala: not found"
    }

    @Test
    fun `shouldNotCompile passes on a rejected compilation`() {
        result(success = false, output = "boom").shouldNotCompile()
    }

    @Test
    fun `shouldNotCompile fails with the compiler output of the accepted sources`() {
        val error = shouldThrow<AssertionError> { result(success = true, output = "warn: unused").shouldNotCompile() }

        error.message.orEmpty() shouldContain
            "scalac should have rejected the sources but they compiled, output:\nwarn: unused"
    }

    @Test
    fun `shouldBeCopyOfHostState passes on equal state`() {
        "Solo(1)" shouldBeCopyOfHostState "Solo(1)"
    }

    @Test
    fun `shouldBeCopyOfHostState fails with the reason and both values`() {
        val error = shouldThrow<AssertionError> { "Solo(0)" shouldBeCopyOfHostState "Solo(1)" }

        error.message.orEmpty() shouldContain
            "the facade's inherited state must be a real copy of the host's, not a fabricated value"
        error.message.orEmpty() shouldContain "Solo(1)"
        error.message.orEmpty() shouldContain "Solo(0)"
    }
}
