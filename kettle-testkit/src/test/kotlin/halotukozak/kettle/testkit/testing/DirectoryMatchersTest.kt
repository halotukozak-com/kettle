package halotukozak.kettle.testkit.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class DirectoryMatchersTest {
    @Test
    fun `shouldContainPath returns the directory when the entry exists`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("pkg"))
        Files.writeString(tmp.resolve("pkg/Smoke.tasty"), "x")

        tmp shouldContainPath "pkg/Smoke.tasty" shouldEqual tmp
    }

    @Test
    fun `shouldContainPath fails naming the entry and listing the files that exist`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("pkg"))
        Files.writeString(tmp.resolve("pkg/Other.tasty"), "x")

        val error = shouldThrow<AssertionError> { tmp shouldContainPath "pkg/Smoke.tasty" }

        error.message.orEmpty() shouldContain "should contain pkg/Smoke.tasty but its files were: [pkg/Other.tasty]"
    }

    @Test
    fun `shouldContainPath fails with an empty listing when the directory does not exist`(
        @TempDir tmp: Path,
    ) {
        val error = shouldThrow<AssertionError> { tmp.resolve("missing") shouldContainPath "a.tasty" }

        error.message.orEmpty() shouldContain "should contain a.tasty but its files were: []"
    }
}
