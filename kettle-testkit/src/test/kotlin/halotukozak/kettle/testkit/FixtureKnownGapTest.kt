package halotukozak.kettle.testkit

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class FixtureKnownGapTest {
    private val setupFile = Path.of("setup.properties")

    private fun props(vararg entries: Pair<String, String>) =
        Properties().also { p -> entries.forEach { (k, v) -> p.setProperty(k, v) } }

    @Test
    fun `an absent knownGapReason parses to null`() {
        FixtureKnownGap.parse(props(), setupFile).shouldBeNull()
    }

    @Test
    fun `a reason with a flips-when condition parses`() {
        val reason = "block overload is ambiguous; flips when curried derivation ships"
        FixtureKnownGap.parse(props("knownGapReason" to reason), setupFile) shouldEqual reason
    }

    @Test
    fun `a reason without a flips-when condition is rejected`() {
        shouldThrow<IllegalStateException> {
            FixtureKnownGap.parse(
                props("knownGapReason" to "ambiguous overload"),
                setupFile,
            )
        }
    }

    @Test
    fun `a blank knownGapReason is rejected`() {
        shouldThrow<IllegalStateException> { FixtureKnownGap.parse(props("knownGapReason" to "  "), setupFile) }
    }

    @Test
    fun `a gap-claiming description without a reason is reported`(
        @TempDir root: Path
    ) {
        val dir = Files.createDirectories(root.resolve("f-gap"))
        Files.writeString(
            dir.resolve("setup.properties"),
            "expect=compile-error\ndescription=gap -- something is not derived\n",
        )
        FixtureKnownGap.unmarkedGapFixtures(root) shouldEqual listOf("f-gap")
    }

    @Test
    fun `a gap-claiming description with a reason is accepted`(
        @TempDir root: Path
    ) {
        val dir = Files.createDirectories(root.resolve("f-gap"))
        Files.writeString(
            dir.resolve("setup.properties"),
            "expect=compile-error\ndescription=gap -- x\nknownGapReason=x; flips when y\n",
        )
        FixtureKnownGap.unmarkedGapFixtures(root).shouldBeEmpty()
    }
}
