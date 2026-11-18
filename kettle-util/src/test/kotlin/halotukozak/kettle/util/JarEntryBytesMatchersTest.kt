package halotukozak.kettle.util

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

class JarEntryBytesMatchersTest {
    private fun jarWith(dir: Path, entries: Map<String, ByteArray>): Path {
        val jar = dir.resolve("sample.jar")
        ZipOutputStream(jar.outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return jar
    }

    @Test
    fun `shouldContainEntry returns the entry bytes`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, mapOf("a/Foo.class" to byteArrayOf(1, 2, 3), "b/Bar.class" to byteArrayOf()))

        (jar shouldContainEntry "a/Foo.class").toList() shouldEqual listOf<Byte>(1, 2, 3)
        (jar shouldContainEntry "b/Bar.class").size shouldEqual 0
    }

    @Test
    fun `shouldContainEntry fails naming the jar the entry and the entries present`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, mapOf("a/Foo.class" to byteArrayOf(1)))

        val error = shouldThrow<AssertionError> { jar shouldContainEntry "a/Missing.class" }

        error.message.orEmpty() shouldContain "sample.jar"
        error.message.orEmpty() shouldContain "should contain a/Missing.class"
        error.message.orEmpty() shouldContain "a/Foo.class"
    }

    @Test
    fun `shouldContainEntry lists at most ten entries`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, (1..12).associate { "e$it" to byteArrayOf() })

        val message = shouldThrow<AssertionError> { jar shouldContainEntry "nope" }.message.orEmpty()

        message shouldContain "e10"
        (message.contains("e11")) shouldEqual false
    }

    @Test
    fun `containEntry negated fails when the entry exists`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, mapOf("a/Foo.class" to byteArrayOf(1)))

        jar shouldNot containEntry("a/Other.class")
        jar should containEntry("a/Foo.class")
        val error = shouldThrow<AssertionError> { jar shouldNot containEntry("a/Foo.class") }

        error.message.orEmpty() shouldContain "should not contain a/Foo.class"
    }
}
