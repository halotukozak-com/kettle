package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** `KettleCompilation.compileFiles` must keep real `.kt` files resolvable as common/platform fragments. */
class CompileFilesFragmentsTest {
    @Test
    fun `an expect in one file resolves to an actual in another and same-named files in different directories coexist`(
        @TempDir tmp: Path,
    ) {
        val common = write(tmp, "common/Api.kt", "package demo.api\nexpect fun greet(name: String): String\n")
        val jvm =
            write(tmp, "jvm/ApiJvm.kt", "package demo.api\nactual fun greet(name: String): String = \"hi \" + name\n")
        val first = write(tmp, "first/Util.kt", "package demo.first\nfun one(): Int = 1\n")
        val second = write(tmp, "second/Util.kt", "package demo.second\nfun two(): Int = 2\n")

        val result = KettleCompilation
            .compileFiles([common, jvm, first, second], workingDir = tmp.resolve("work").toFile())
            .shouldCompile()

        result.extractedModules
            .flatMap { it.files }
            .map { it.fileName } shouldContainExactlyInAnyOrder
            [NES("Api.kt"), NES("ApiJvm.kt"), NES("Util.kt"), NES("Util.kt")]
    }

    private fun write(
        root: Path,
        relative: String,
        text: String
    ): Path {
        val file = root.resolve("src").resolve(relative)
        Files.createDirectories(file.parent)
        return Files.writeString(file, text)
    }
}
