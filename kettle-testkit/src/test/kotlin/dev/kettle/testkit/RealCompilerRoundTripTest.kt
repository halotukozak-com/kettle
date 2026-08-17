package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class RealCompilerRoundTripTest {
    companion object {
        private lateinit var fixtureOut: Path

        @JvmStatic
        @BeforeAll
        fun compileFixture() {
            fixtureOut = Files.createTempDirectory("kettle-roundtrip-fixture")
            val result = ScalaOracle.compile(ScalaFixtures.placeholderSources(), fixtureOut)
            check(result.success) { "fixture compilation failed:\n" + result.output }
            check(Files.exists(fixtureOut.resolve(ScalaFixtures.PLACEHOLDER_TASTY_PATH))) {
                "no .tasty produced at " + ScalaFixtures.PLACEHOLDER_TASTY_PATH
            }
        }
    }

    @Test
    fun `consumer compiles against emitted output and produces the expected runtime value`(
        @TempDir tmp: Path,
    ) {
        val consumerOut = tmp.resolve("consumer")
        val compiled =
            ScalaOracle.compile(
                sources = mapOf(ConsumerFixtures.CONSUMER_FILE_NAME to ConsumerFixtures.CONSUMER_SOURCE),
                outDir = consumerOut,
                extraClasspath = listOf(fixtureOut),
            )
        assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)

        val value =
            ScalaOracle.invokeObjectMethod(
                classpath = listOf(consumerOut, fixtureOut),
                objectFqn = ConsumerFixtures.CONSUMER_OBJECT,
                methodName = ConsumerFixtures.CONSUMER_METHOD,
            )
        assertEquals(ConsumerFixtures.EXPECTED_RESULT, value)
    }

    @Test
    fun `exhaustive match compiles under -Werror but a non-exhaustive one does not`(
        @TempDir tmp: Path,
    ) {
        val control =
            ScalaOracle.compile(
                sources = mapOf(ConsumerFixtures.CONSUMER_FILE_NAME to ConsumerFixtures.CONSUMER_SOURCE),
                outDir = tmp.resolve("control"),
                extraClasspath = listOf(fixtureOut),
                options = listOf("-Werror"),
            )
        assertTrue(control.success, "exhaustive consumer must compile warning-free:\n" + control.output)

        val nonExhaustive =
            ScalaOracle.compile(
                sources = mapOf("NonExhaustive.scala" to ConsumerFixtures.NON_EXHAUSTIVE_SOURCE),
                outDir = tmp.resolve("non-exhaustive"),
                extraClasspath = listOf(fixtureOut),
                options = listOf("-Werror"),
            )
        assertFalse(nonExhaustive.success, "non-exhaustive match must be rejected:\n" + nonExhaustive.output)
    }

    @Test
    fun `consumer with a type error against the emitted API is rejected`(
        @TempDir tmp: Path,
    ) {
        val result =
            ScalaOracle.compile(
                sources = mapOf("TypeError.scala" to ConsumerFixtures.TYPE_ERROR_SOURCE),
                outDir = tmp.resolve("type-error"),
                extraClasspath = listOf(fixtureOut),
            )
        assertFalse(result.success, "type error must be rejected:\n" + result.output)
        assertTrue(result.errorCount >= 1, "expected at least one error, got " + result.errorCount)
    }
}
