package halotukozak.kettle.gradle.support

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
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
        val script = "URL=\"https://repo1.maven.org/maven2/com/lihaoyi/mill-dist/1.1.10/x.exe\"\n"

        rewriteMavenCentralUrls(script, "http://127.0.0.1:8081") shouldEqual
            "URL=\"http://127.0.0.1:8081/com/lihaoyi/mill-dist/1.1.10/x.exe\"\n"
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
    fun `a launcher script that still reaches Maven Central is rejected when a mirror is set`(
        @TempDir dir: Path
    ) {
        val script = dir.resolve("mill")
        Files.writeString(script, "#!/bin/sh\ncurl https://repo1.maven.org/maven2/a/b.exe\n")

        shouldThrow<IllegalStateException> { requireNoDirectCentralAccess(script, "http://127.0.0.1:8081") }
        requireNoDirectCentralAccess(script, "https://repo1.maven.org/maven2")
    }

    @Test
    fun `a mirrored launcher copy passes the direct Central access check`(
        @TempDir dir: Path
    ) {
        val installed = dir.resolve("mill")
        Files.writeString(installed, "#!/bin/sh\ncurl https://repo.maven.apache.org/maven2/a/b.exe\n")

        val mirrored = mirroredLauncher(installed, dir.resolve("work"), "http://127.0.0.1:8081")

        requireNoDirectCentralAccess(mirrored, "http://127.0.0.1:8081")
    }

    @Test
    fun `a pinned Mill version selects the JVM distribution that honours plain http repositories`() {
        millJvmVersion("1.1.10") shouldEqual "1.1.10-jvm"
        millJvmVersion("1.1.10-jvm") shouldEqual "1.1.10-jvm"
    }

    @Test
    fun `the seed is the directory the variable names when it exists`(
        @TempDir dir: Path
    ) {
        seedRepositoryDir(mapOf(SEED_REPOSITORY_VARIABLE to dir.toString())) shouldEqual dir
    }

    @Test
    fun `there is no seed when the variable is unset or blank`() {
        seedRepositoryDir(emptyMap()).shouldBeNull()
        seedRepositoryDir(mapOf(SEED_REPOSITORY_VARIABLE to "  ")).shouldBeNull()
    }

    @Test
    fun `a seed variable naming a missing directory fails and names the variable`(
        @TempDir dir: Path
    ) {
        val missing = dir.resolve("nope")

        val failure = shouldThrow<IllegalStateException> {
            seedRepositoryDir(mapOf(SEED_REPOSITORY_VARIABLE to missing.toString()))
        }

        failure.message shouldContain SEED_REPOSITORY_VARIABLE
        failure.message shouldContain missing.toString()
    }

    @Test
    fun `in GitHub Actions a missing seed fails and names the variable instead of downloading`() {
        val failure = shouldThrow<IllegalStateException> { requireSeedInGithubActions(null, inGithubActions = true) }

        failure.message shouldContain SEED_REPOSITORY_VARIABLE
    }

    @Test
    fun `a seed in GitHub Actions and a missing seed outside it are both accepted`(
        @TempDir dir: Path
    ) {
        requireSeedInGithubActions(dir, inGithubActions = true)
        requireSeedInGithubActions(null, inGithubActions = false)
        requireSeedInGithubActions(dir, inGithubActions = false)
    }

    @Test
    fun `a nested build gets the seed init script when there is a seed and a script`(
        @TempDir dir: Path
    ) {
        gradleSeedInitArgs("/ci/seed.init.gradle", dir, inGithubActions = true) shouldContainExactly
            ["-I", "/ci/seed.init.gradle"]
        gradleSeedInitArgs("/ci/seed.init.gradle", dir, inGithubActions = false) shouldContainExactly
            ["-I", "/ci/seed.init.gradle"]
    }

    @Test
    fun `outside GitHub Actions a nested build resolves as before when the seed or the script is missing`(
        @TempDir dir: Path
    ) {
        gradleSeedInitArgs(null, null, inGithubActions = false) shouldContainExactly []
        gradleSeedInitArgs("/ci/seed.init.gradle", null, inGithubActions = false) shouldContainExactly []
        gradleSeedInitArgs(null, dir, inGithubActions = false) shouldContainExactly []
    }

    @Test
    fun `in GitHub Actions a nested build without a seed fails and names the variable`() {
        val failure = shouldThrow<IllegalStateException> {
            gradleSeedInitArgs("/ci/seed.init.gradle", null, inGithubActions = true)
        }

        failure.message shouldContain SEED_REPOSITORY_VARIABLE
    }

    @Test
    fun `in GitHub Actions a nested build without the seed init script fails and names the variable`(
        @TempDir dir: Path
    ) {
        val failure = shouldThrow<IllegalStateException> { gradleSeedInitArgs(null, dir, inGithubActions = true) }

        failure.message shouldContain SEED_INIT_SCRIPT_VARIABLE
    }

    @Test
    fun `coursier keeps a repository under scheme, host with its port encoded, then path`() {
        coursierCacheSubdir("https://cache-redirector.jetbrains.com/maven-central") shouldEqual
            "https/cache-redirector.jetbrains.com/maven-central"
        coursierCacheSubdir("http://127.0.0.1:8081/") shouldEqual "http/127.0.0.1%3A8081"
        coursierCacheSubdir("https://repo1.maven.org/maven2/") shouldEqual "https/repo1.maven.org/maven2"
    }

    @Test
    fun `seeding copies the layout under the repository directory and keeps files already there`(
        @TempDir dir: Path
    ) {
        val seed = dir.resolve("seed")
        Files.createDirectories(seed.resolve("org/a/1"))
        Files.writeString(seed.resolve("org/a/1/a-1.pom"), "from seed")
        Files.writeString(seed.resolve("org/a/1/a-1.jar"), "jar from seed")
        val cache = dir.resolve("csr")
        val existing = cache.resolve("http/127.0.0.1%3A8081/org/a/1/a-1.pom")
        Files.createDirectories(existing.parent)
        Files.writeString(existing, "already cached")

        seedCoursierCache(seed, cache, "http://127.0.0.1:8081/")

        Files.readString(existing) shouldEqual "already cached"
        Files.readString(cache.resolve("http/127.0.0.1%3A8081/org/a/1/a-1.jar")) shouldEqual "jar from seed"
    }

    @Test
    fun `seeding stores a plus sign in a version under the percent-encoded name coursier looks for`(
        @TempDir dir: Path
    ) {
        val seed = dir.resolve("seed")
        val version = "0.8.0+6-f651bd93"
        val relative = "ch/epfl/scala/directory-watcher/$version/directory-watcher-$version.jar"
        Files.createDirectories(seed.resolve(relative).parent)
        Files.writeString(seed.resolve(relative), "jar")
        val cache = dir.resolve("csr")

        seedCoursierCache(seed, cache, "https://repo1.maven.org/maven2")

        val repository = cache.resolve("https/repo1.maven.org/maven2")
        val encoded = repository.resolve(relative.replace("+", "%2B"))
        Files.readString(encoded) shouldEqual "jar"
        Files.exists(repository.resolve(relative)) shouldEqual false
    }

    @Test
    fun `an sbt or scala-cli process gets the seeded cache and offline coursier when a seed is set`(
        @TempDir dir: Path
    ) {
        val seed = dir.resolve("seed")
        Files.createDirectories(seed.resolve("org/a"))
        Files.writeString(seed.resolve("org/a/a.jar"), "jar")
        val isolation = dir.resolve("isolation")
        Files.createDirectories(isolation.resolve("csr"))

        val env = offlineSeedEnv(seed, isolation.resolve("csr"), "https://repo1.maven.org/maven2")

        env shouldEqual mapOf("COURSIER_MODE" to "offline")
        Files.readString(isolation.resolve("csr/https/repo1.maven.org/maven2/org/a/a.jar")) shouldEqual "jar"
        offlineSeedEnv(null, isolation.resolve("csr"), "https://repo1.maven.org/maven2") shouldEqual emptyMap()
    }

    @Test
    fun `the seeded Mill launcher script is returned when the seed has it`(
        @TempDir dir: Path
    ) {
        val script = dir.resolve("com/lihaoyi/mill-dist/1.1.10/mill-dist-1.1.10-mill.sh")
        Files.createDirectories(script.parent)
        Files.writeString(script, "#!/bin/sh\n")

        millDistLauncherScript(dir, "1.1.10", inGithubActions = true) shouldEqual script
        millDistLauncherScript(dir, "1.1.10", inGithubActions = false) shouldEqual script
    }

    @Test
    fun `a seed without the Mill launcher script fails and names the file instead of downloading`(
        @TempDir dir: Path
    ) {
        val error = shouldThrow<IllegalStateException> {
            millDistLauncherScript(dir, "1.1.10", inGithubActions = false)
        }

        error.message.shouldNotBeNull() shouldContain "com/lihaoyi/mill-dist/1.1.10/mill-dist-1.1.10-mill.sh"
    }

    @Test
    fun `in GitHub Actions no seed fails and names the variable, outside it the script is downloaded by the test`() {
        val error = shouldThrow<IllegalStateException> {
            millDistLauncherScript(null, "1.1.10", inGithubActions = true)
        }

        error.message.shouldNotBeNull() shouldContain SEED_REPOSITORY_VARIABLE
        millDistLauncherScript(null, "1.1.10", inGithubActions = false).shouldBeNull()
    }

    @Test
    fun `every seeded Mill distribution is offered under its version name and is executable`(
        @TempDir dir: Path
    ) {
        val seed = dir.resolve("seed")
        for (version in ["1.1.10", "1.1.0"]) {
            val exe = seed.resolve("com/lihaoyi/mill-dist/$version/mill-dist-$version.exe")
            Files.createDirectories(exe.parent)
            Files.writeString(exe, "dist $version")
            Files.writeString(exe.resolveSibling("mill-dist-$version-mill.sh"), "script $version")
        }

        val download = millDownloadDir(seed, dir.resolve("work")).shouldNotBeNull()

        Files.readString(download.resolve("1.1.10")) shouldEqual "dist 1.1.10"
        Files.readString(download.resolve("1.1.0")) shouldEqual "dist 1.1.0"
        Files.isExecutable(download.resolve("1.1.10")) shouldEqual true
        Files.list(download).use { it.count() } shouldEqual 2L
    }

    @Test
    fun `no seed offers no Mill download directory`(
        @TempDir dir: Path
    ) {
        millDownloadDir(null, dir).shouldBeNull()
    }
}
