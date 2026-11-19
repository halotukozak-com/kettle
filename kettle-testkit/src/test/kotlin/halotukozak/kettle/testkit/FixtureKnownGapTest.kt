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
    private companion object {
        const val ISSUE_URL = "https://github.com/scala/scala3/issues/1"
    }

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

    @Test
    fun `an upstream reason with a flips-when condition and an issue url parses`() {
        val reason = "waits on an upstream fix; flips when it is fixed; $ISSUE_URL"
        FixtureKnownGap.parse(props("knownGapUpstreamReason" to reason), setupFile) shouldEqual reason
    }

    @Test
    fun `an upstream reason without an issue url is rejected`() {
        shouldThrow<IllegalStateException> {
            FixtureKnownGap.parse(
                props("knownGapUpstreamReason" to "waits upstream; flips when it is fixed"),
                setupFile,
            )
        }
    }

    @Test
    fun `an upstream reason without a flips-when condition is rejected`() {
        shouldThrow<IllegalStateException> {
            FixtureKnownGap.parse(
                props("knownGapUpstreamReason" to "waits upstream; $ISSUE_URL"),
                setupFile,
            )
        }
    }

    @Test
    fun `a fixture carrying both reason keys is rejected`() {
        val upstream = "x; flips when y; $ISSUE_URL"
        shouldThrow<IllegalStateException> {
            FixtureKnownGap.parse(
                props("knownGapReason" to "x; flips when y", "knownGapUpstreamReason" to upstream),
                setupFile,
            )
        }
    }

    @Test
    fun `a gap-claiming description with an upstream reason is accepted`(
        @TempDir root: Path
    ) {
        val dir = Files.createDirectories(root.resolve("f-gap"))
        Files.writeString(
            dir.resolve("setup.properties"),
            "expect=compile-error\ndescription=gap -- x\n" +
                "knownGapUpstreamReason=x; flips when y; $ISSUE_URL\n",
        )
        FixtureKnownGap.unmarkedGapFixtures(root).shouldBeEmpty()
    }
}
