package dev.kettle.testkit

import dev.kettle.testkit.testing.shouldCompile
import dev.kettle.testkit.testing.shouldNotCompile
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class RealCompilerRoundTripTest {
    companion {
        private lateinit var fixtureOut: Path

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
        val compiled = ScalaOracle.compile(
            sources = mapOf(ConsumerFixtures.CONSUMER_FILE_NAME to ConsumerFixtures.CONSUMER_SOURCE),
            outDir = consumerOut,
            extraClasspath = [fixtureOut],
        )
        compiled.shouldCompile()

        val value = ScalaOracle.invokeObjectMethod(
            classpath = [consumerOut, fixtureOut],
            objectFqn = ConsumerFixtures.CONSUMER_OBJECT,
            methodName = ConsumerFixtures.CONSUMER_METHOD,
        )
        value shouldBe ConsumerFixtures.EXPECTED_RESULT
    }

    @Test
    fun `exhaustive match compiles under -Werror but a non-exhaustive one does not`(
        @TempDir tmp: Path,
    ) {
        val control = ScalaOracle.compile(
            sources = mapOf(ConsumerFixtures.CONSUMER_FILE_NAME to ConsumerFixtures.CONSUMER_SOURCE),
            outDir = tmp.resolve("control"),
            extraClasspath = [fixtureOut],
            options = ["-Werror"],
        )
        control.shouldCompile()

        val nonExhaustive = ScalaOracle.compile(
            sources = mapOf("NonExhaustive.scala" to ConsumerFixtures.NON_EXHAUSTIVE_SOURCE),
            outDir = tmp.resolve("non-exhaustive"),
            extraClasspath = [fixtureOut],
            options = ["-Werror"],
        )
        nonExhaustive.shouldNotCompile()
    }

    @Test
    fun `consumer with a type error against the emitted API is rejected`(
        @TempDir tmp: Path,
    ) {
        val result = ScalaOracle.compile(
            sources = mapOf("TypeError.scala" to ConsumerFixtures.TYPE_ERROR_SOURCE),
            outDir = tmp.resolve("type-error"),
            extraClasspath = [fixtureOut],
        )
        result.shouldNotCompile()
        result.errorCount shouldBeGreaterThanOrEqual 1
    }
}
