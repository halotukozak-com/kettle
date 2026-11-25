package halotukozak.kettle.testkit.testing

import halotukozak.kettle.util.JvmInternalName
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

class JarEntryMatchersTest {
    private fun jarWith(dir: Path, vararg entries: String): Path {
        val jar = dir.resolve("sample.jar")
        ZipOutputStream(jar.outputStream()).use { zip ->
            for (name in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.closeEntry()
            }
        }
        return jar
    }

    @Test
    fun `shouldContainClassEntry returns the jar when the class entry exists`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, "kettle/reach/IntRepo.class")

        jar shouldContainClassEntry JvmInternalName("kettle/reach/IntRepo") shouldEqual jar
    }

    @Test
    fun `shouldContainClassEntry fails naming the jar and the missing class`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, "kettle/reach/Other.class")

        val error = shouldThrow<AssertionError> { jar shouldContainClassEntry JvmInternalName("kettle/reach/IntRepo") }

        error.message.orEmpty() shouldContain
            "jar $jar should contain the class entry kettle/reach/IntRepo.class but does not"
    }
}
