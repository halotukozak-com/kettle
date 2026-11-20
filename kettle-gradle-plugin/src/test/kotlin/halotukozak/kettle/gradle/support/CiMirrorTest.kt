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

    @Test
    fun `an installed shell launcher is copied with its Maven Central URLs pointing at the mirror`(
        @TempDir dir: Path
    ) {
        val installed = dir.resolve("installed-mill")
        Files.writeString(installed, "#!/bin/sh\ncurl -f https://repo1.maven.org/maven2/a/b.exe\n")

        val mirrored = mirroredLauncher(installed, dir.resolve("work"), "http://127.0.0.1:8081")

        mirrored shouldEqual dir.resolve("work").resolve("installed-mill")
        Files.readString(mirrored) shouldEqual "#!/bin/sh\ncurl -f http://127.0.0.1:8081/a/b.exe\n"
        Files.isExecutable(mirrored) shouldEqual true
    }

    @Test
    fun `a launcher that is not a shell script or needs no rewriting is used as it is`(
        @TempDir dir: Path
    ) {
        val binary = dir.resolve("native-mill")
        Files.write(binary, byteArrayOf(0x7f, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
        val central = dir.resolve("central-mill")
        Files.writeString(central, "#!/bin/sh\necho hi\n")

        mirroredLauncher(binary, dir.resolve("work"), "http://127.0.0.1:8081") shouldEqual binary
        mirroredLauncher(central, dir.resolve("work"), "http://127.0.0.1:8081") shouldEqual central
    }

    @Test
    fun `output that reports an HTTP 429 is recognised as rate limiting`() {
        isRateLimited("curl: (22) The requested URL returned error: 429") shouldEqual true
        isRateLimited("failed: HTTP 429 Too Many Requests") shouldEqual true
        isRateLimited("curl: (22) The requested URL returned error: 404") shouldEqual false
        isRateLimited("elapsed 4290 ms") shouldEqual false
    }

    @Test
    fun `a rate limited action is retried with a doubling delay until it succeeds`() {
        val delays = mutableListOf<Long>()
        var calls = 0

        val result = retryWithBackoff(
            maxAttempts = 4,
            initialDelayMillis = 100,
            sleep = { delays += it },
            retry = { it == "429" },
        ) { if (++calls < 3) "429" else "ok" }

        result shouldEqual "ok"
        calls shouldEqual 3
        delays shouldContainExactly [100L, 200L]
    }

    @Test
    fun `retrying stops after the attempt budget and returns the last result`() {
        val delays = mutableListOf<Long>()
        var calls = 0

        val result = retryWithBackoff(3, 50, { delays += it }, { true }) { "429-${++calls}" }

        result shouldEqual "429-3"
        delays shouldContainExactly [50L, 100L]
    }

    @Test
    fun `a result that is not retryable is returned at once without sleeping`() {
        val delays = mutableListOf<Long>()

        retryWithBackoff(3, 50, { delays += it }, { false }) { "ok" } shouldEqual "ok"
        delays shouldContainExactly []
    }
}
