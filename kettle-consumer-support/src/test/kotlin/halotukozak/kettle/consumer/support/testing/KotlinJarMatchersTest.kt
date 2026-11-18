package halotukozak.kettle.consumer.support.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.zip.ZipOutputStream

class KotlinJarMatchersTest {
    private fun emptyJar(dir: Path, name: String): File {
        val jar = dir.resolve(name).toFile()
        ZipOutputStream(jar.outputStream()).use { }
        return jar
    }

    @Test
    fun `shouldBeKotlinRuntimeJar accepts a kotlin-stdlib named jar and returns it`(
        @TempDir dir: Path,
    ) {
        val jar = emptyJar(dir, "kotlin-stdlib-2.4.0.jar")

        jar.shouldBeKotlinRuntimeJar() shouldEqual jar
    }

    @Test
    fun `shouldBeKotlinRuntimeJar fails naming the jar for an unrelated jar`(
        @TempDir dir: Path,
    ) {
        val jar = emptyJar(dir, "arrow-core-jvm-2.2.3.jar")

        val error = shouldThrow<AssertionError> { jar.shouldBeKotlinRuntimeJar() }

        error.message.orEmpty() shouldContain
            "jar $jar should be classified as a Kotlin runtime jar but KotlinJarClassifier.isKotlinRuntimeJar was false"
    }

    @Test
    fun `shouldNotBeKotlinRuntimeJar accepts an unrelated jar and returns it`(
        @TempDir dir: Path,
    ) {
        val jar = emptyJar(dir, "arrow-core-jvm-2.2.3.jar")

        jar.shouldNotBeKotlinRuntimeJar() shouldEqual jar
    }

    @Test
    fun `shouldNotBeKotlinRuntimeJar fails naming the jar for a kotlin-stdlib jar`(
        @TempDir dir: Path,
    ) {
        val jar = emptyJar(dir, "kotlin-stdlib-2.4.0.jar")

        val error = shouldThrow<AssertionError> { jar.shouldNotBeKotlinRuntimeJar() }

        error.message.orEmpty() shouldContain
            "jar $jar should not be classified as a Kotlin runtime jar but " +
            "KotlinJarClassifier.isKotlinRuntimeJar was true"
    }
}
