package halotukozak.kettle.gradle.support

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class CiMirrorTest {
    @Test
    fun `the repositories file lists local and the mirror in that order`() {
        sbtRepositoriesFileContent("http://127.0.0.1:8081/") shouldEqual
            """
            [repositories]
              local
              kettle-ci-mirror: http://127.0.0.1:8081/
            """.trimIndent() + "\n"
    }

    @Test
    fun `no repositories file is built without a mirror`() {
        sbtRepositoriesFileContent(null).shouldBeNull()
    }

    @Test
    fun `launcher arguments point sbt at the written file when a mirror is set`(
        @TempDir dir: Path
    ) {
        val args = sbtMirrorLauncherArgs("http://127.0.0.1:8081/", dir)

        val file = dir.resolve("sbt-repositories")
        args shouldContainExactly ["-Dsbt.repository.config=$file"]
        Files.readString(file) shouldEqual sbtRepositoriesFileContent("http://127.0.0.1:8081/")
    }

    @Test
    fun `launcher arguments are empty and nothing is written without a mirror`(
        @TempDir dir: Path
    ) {
        sbtMirrorLauncherArgs(null, dir) shouldContainExactly []
        Files.list(dir).use { it.count() } shouldEqual 0
    }
}
