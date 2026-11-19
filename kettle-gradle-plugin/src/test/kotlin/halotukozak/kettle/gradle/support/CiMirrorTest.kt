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

    @Test
    fun `the coursier mirrors file maps both Maven Central hosts to the mirror`() {
        coursierMirrorsFileContent("http://127.0.0.1:8081/") shouldEqual
            "central.from=https://repo1.maven.org/maven2\n" +
            "central.to=http://127.0.0.1:8081\n" +
            "central-apache.from=https://repo.maven.apache.org/maven2\n" +
            "central-apache.to=http://127.0.0.1:8081\n"
    }

    @Test
    fun `no coursier mirrors file is built without a mirror`() {
        coursierMirrorsFileContent(null).shouldBeNull()
    }

    @Test
    fun `the child environment names the written mirrors file when a mirror is set`(
        @TempDir dir: Path
    ) {
        val env = coursierMirrorEnv("http://127.0.0.1:8081/", dir)

        val file = dir.resolve("coursier-mirrors.properties")
        env shouldEqual mapOf("COURSIER_MIRRORS" to file.toString())
        Files.readString(file) shouldEqual coursierMirrorsFileContent("http://127.0.0.1:8081/")
    }

    @Test
    fun `the child environment is empty and nothing is written without a mirror`(
        @TempDir dir: Path
    ) {
        coursierMirrorEnv(null, dir) shouldEqual emptyMap()
        Files.list(dir).use { it.count() } shouldEqual 0
    }

    @Test
    fun `a launcher script has its Maven Central URL rewritten to the mirror base`() {
        val script = "URL=\"https://repo1.maven.org/maven2/com/lihaoyi/mill-dist/1.0.6/x.exe\"\n"

        rewriteMavenCentralUrls(script, "http://127.0.0.1:8081") shouldEqual
            "URL=\"http://127.0.0.1:8081/com/lihaoyi/mill-dist/1.0.6/x.exe\"\n"
    }

    @Test
    fun `a launcher script is unchanged when the base is Maven Central itself`() {
        val script = "URL=https://repo1.maven.org/maven2/a/b\n"

        rewriteMavenCentralUrls(script, "https://repo1.maven.org/maven2") shouldEqual script
    }
}
