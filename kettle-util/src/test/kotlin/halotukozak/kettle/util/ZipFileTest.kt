package halotukozak.kettle.util

import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

class ZipFileTest {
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
    fun `getBytes reads an entry by name and by entry`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, mapOf("a/Foo.class" to byteArrayOf(1, 2, 3), "b/Empty.class" to byteArrayOf()))

        ZipFile(jar.toFile()).use { zip ->
            zip.getBytes("a/Foo.class")?.toList() shouldEqual listOf<Byte>(1, 2, 3)
            zip.getBytes("b/Empty.class")?.size shouldEqual 0
            val entry = zip.getEntry("a/Foo.class")!!
            zip.getBytes(entry).toList() shouldEqual listOf<Byte>(1, 2, 3)
        }
    }

    @Test
    fun `getBytes by name returns null for a missing entry`(
        @TempDir dir: Path
    ) {
        val jar = jarWith(dir, mapOf("a/Foo.class" to byteArrayOf(1)))

        ZipFile(jar.toFile()).use { zip -> zip.getBytes("missing.class").shouldBeNull() }
    }
}
