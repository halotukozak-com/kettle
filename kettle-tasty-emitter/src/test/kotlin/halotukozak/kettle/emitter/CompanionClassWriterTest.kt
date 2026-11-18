package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.emitter.support.JavaClassStub
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class CompanionClassWriterTest {
    private val uuid = ByteArray(16) { (it + 1).toByte() }

    private fun findAttribute(classBytes: ByteArray, name: String): Int {
        val needle = name.toByteArray(Charsets.UTF_8)
        outer@ for (i in 0..classBytes.size - needle.size) {
            for (j in needle.indices) if (classBytes[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    @Test
    fun `patched class carries TASTY and Scala attributes`(
        @TempDir tmp: Path,
    ) {
        val classFile = JavaClassStub.compile("kettle.emitted", "Bar", tmp.resolve("in"))
        val patched = CompanionClassWriter.addTastyAttributes(Files.readAllBytes(classFile), uuid)

        findAttribute(patched, "TASTY") shouldBeGreaterThanOrEqualTo 0
        findAttribute(patched, "Scala") shouldBeGreaterThanOrEqualTo 0
        // The 16 attribute bytes are the last-but-6 bytes: TASTY(2+4+16) then Scala(2+4).
        patched.copyOfRange(patched.size - 22, patched.size - 6).toList() shouldEqual uuid.toList()
    }

    @Test
    fun `patched class still loads and instantiates on a plain JVM`(
        @TempDir tmp: Path,
    ) {
        val classFile = JavaClassStub.compile("kettle.emitted", "Bar", tmp.resolve("out"))
        val patched = CompanionClassWriter.addTastyAttributes(Files.readAllBytes(classFile), uuid)

        val loader = InMemoryClassLoader(
            "kettle/emitted/Bar" to patched,
            parent = ClassLoader.getPlatformClassLoader(),
        )
        val type = loader.loadClass("kettle.emitted.Bar")
        type.getDeclaredConstructor().newInstance().shouldNotBeNull()
    }

    @Test
    fun `a UUID that is not 16 bytes is rejected`(
        @TempDir tmp: Path,
    ) {
        val classFile = JavaClassStub.compile("kettle.emitted", "Bar", tmp.resolve("in"))
        val bytes = Files.readAllBytes(classFile)
        shouldThrow<IllegalArgumentException> {
            CompanionClassWriter.addTastyAttributes(bytes, ByteArray(8))
        }
    }

    @Test
    fun `real scalac output already pairs the class TASTY attribute with the tasty header UUID`(
        @TempDir tmp: Path,
    ) {
        val out = tmp.resolve("ref")
        val result = ScalaOracle.compile(mapOf("Foo.scala" to "package kettle.ref\n\nclass Foo\n"), out)
        withClue("reference compile failed:\n" + result.output) {
            result.success.shouldBeTrue()
        }
        val classBytes = Files.readAllBytes(out.resolve("kettle/ref/Foo.class"))
        val tastyBytes = Files.readAllBytes(out.resolve("kettle/ref/Foo.tasty"))

        findAttribute(classBytes, "TASTY") shouldBeGreaterThanOrEqualTo 0
        val headerUuid = tastyBytes.copyOfRange(
            halotukozak.kettle.emitter.support.TastyDump
                .headerByteLength(tastyBytes) - 16,
            halotukozak.kettle.emitter.support.TastyDump
                .headerByteLength(tastyBytes),
        )
        val found = (0..classBytes.size - 16).any { i ->
            classBytes.copyOfRange(i, i + 16).contentEquals(headerUuid)
        }
        found.shouldBeTrue()
    }
}
