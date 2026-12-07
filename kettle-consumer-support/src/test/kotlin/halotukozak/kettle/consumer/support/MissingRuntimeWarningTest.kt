package halotukozak.kettle.consumer.support

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MissingRuntimeWarningTest {
    @Test
    fun `a derived jar naming the marker without kettle-runtime is warned about by name`(
        @TempDir dir: Path,
    ) {
        val suspending = derivedJar(dir, "arrow-core-jvm.jar", "..CoroutineSuspended..")
        val plain = derivedJar(dir, "plain-lib.jar", "..String..")

        val warning = MissingRuntimeWarning.of([suspending, plain], "1.2.3").shouldNotBeNull()

        warning shouldContain "arrow-core-jvm.jar"
        warning shouldNotContain "plain-lib.jar"
        warning shouldContain "com.halotukozak:kettle-runtime:1.2.3"
    }

    @Test
    fun `no warning when kettle-runtime is on the classpath`(
        @TempDir dir: Path,
    ) {
        val suspending = derivedJar(dir, "arrow-core-jvm.jar", "..CoroutineSuspended..")
        val runtime =
            jar(dir, "kettle-runtime.jar", ["halotukozak/kettle/runtime/CoroutineSuspended\$package.tasty" to ""])

        MissingRuntimeWarning.of([suspending, runtime], "1.2.3").shouldBeNull()
    }

    @Test
    fun `no warning for jars without the marker, jars not compiled from Kotlin and directories`(
        @TempDir dir: Path,
    ) {
        val plain = derivedJar(dir, "plain-lib.jar", "..String..")
        val scalaLib = jar(dir, "scala-lib.jar", ["a/B.tasty" to "..CoroutineSuspended.."])

        MissingRuntimeWarning.of([plain, scalaLib, dir.toFile()], "1.2.3").shouldBeNull()
    }

    private fun derivedJar(
        dir: Path,
        name: String,
        tasty: String,
    ): File = jar(dir, name, ["META-INF/lib.kotlin_module" to "", "pkg/Api.tasty" to tasty])

    private fun jar(
        dir: Path,
        name: String,
        entries: List<Pair<String, String>>,
    ): File {
        val file = dir.resolve(name).toFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((entry, content) in entries) {
                zip.putNextEntry(ZipEntry(entry))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return file
    }
}
