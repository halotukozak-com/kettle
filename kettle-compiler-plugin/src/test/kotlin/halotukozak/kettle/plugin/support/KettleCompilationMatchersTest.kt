package halotukozak.kettle.plugin.support

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test

class KettleCompilationMatchersTest {
    @Test
    fun `shouldCompile returns the result of a clean compilation`() {
        val result = KettleCompilation.compile("Fine.kt" to "class Fine")
        result.shouldCompile() shouldEqual result
    }

    @Test
    fun `shouldCompile fails with the exit code and the compiler messages`() {
        val result = KettleCompilation.compile("Broken.kt" to "class Broken(")
        val failure = shouldThrow<AssertionError> { result.shouldCompile() }
        failure.message shouldEqual
            "kotlinc rejected the sources (exit code ${result.result.exitCode}), messages:\n${result.messages}"
        failure.message.shouldNotBeNull() shouldStartWith "kotlinc rejected the sources"
    }
}
