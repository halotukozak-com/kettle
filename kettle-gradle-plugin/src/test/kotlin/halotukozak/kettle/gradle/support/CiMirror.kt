package halotukozak.kettle.gradle.support

import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

private val ciMirrorInitScript: String? = System.getenv("KETTLE_MAVEN_MIRROR_INIT_SCRIPT")?.takeIf { it.isNotBlank() }

private val rawCiMirrorUrl: String? = System.getenv("KETTLE_MAVEN_MIRROR_URL")?.trim()

private val ciMirrorUrl: String? = rawCiMirrorUrl?.takeIf { it.isNotEmpty() && it != "off" }

/**
 * Arguments that make a nested TestKit build resolve through the CI Maven Central mirror. A TestKit build has its
 * own Gradle user home, so the init script CI installs under the runner's user home never reaches it. With a
 * prefetched seed the seed init script replaces the mirror one (Gradle rejects the mirror's buildscript repository
 * next to the seed's exclusive content). Empty outside CI, where the variables are not set.
 */
val ciMirrorArgs: Array<String> = gradleSeedInitArgs(
    System.getenv(SEED_INIT_SCRIPT_VARIABLE)?.takeIf { it.isNotBlank() },
    seedRepositoryDir(System.getenv()),
    System.getenv("GITHUB_ACTIONS") == "true",
).ifEmpty { ciMirrorInitScript?.let { arrayOf("-I", it) } ?: [] }

/**
 * Base URL (no trailing slash) of the Maven Central layout for downloads a test makes itself, outside Gradle: the CI
 * mirror when `KETTLE_MAVEN_MIRROR_URL` names one, Maven Central itself otherwise. Maven Central answers HTTP 429 to
 * the shared CI runner IPs, which fails a direct download.
 */
val mavenCentralBase: String = ciMirrorUrl?.trimEnd('/') ?: MAVEN_CENTRAL

private const val MAVEN_CENTRAL: String = "https://repo1.maven.org/maven2"

private const val MAVEN_CENTRAL_APACHE: String = "https://repo.maven.apache.org/maven2"

/** Name of the variable that points the sbt and Mill launcher tests at a prefetched, Maven-layout directory. */
const val SEED_REPOSITORY_VARIABLE: String = "KETTLE_MAVEN_SEED_REPO"

/**
 * The prefetched directory [SEED_REPOSITORY_VARIABLE] names in [env]; `null` when it is unset or blank. A variable
 * naming a directory that does not exist fails, so a broken prefetch step is reported as such instead of surfacing
 * later as a failed resolution.
 */
fun seedRepositoryDir(env: Map<String, String?>): Path? {
    val raw = env[SEED_REPOSITORY_VARIABLE]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val dir = Path.of(raw)
    check(Files.isDirectory(dir)) { "$SEED_REPOSITORY_VARIABLE names $raw, which is not an existing directory" }
    return dir
}

/** In GitHub Actions a missing [seed] fails: without it sbt, Mill and scala-cli would be downloaded at test time. */
fun requireSeedInGithubActions(seed: Path?, inGithubActions: Boolean) {
    check(seed != null || !inGithubActions) {
        "$SEED_REPOSITORY_VARIABLE is not set: the prefetch step did not run, so sbt, Mill or scala-cli would be downloaded"
    }
}

/** Name of the variable that points at the init script putting the prefetched seed in front of a nested Gradle build. */
const val SEED_INIT_SCRIPT_VARIABLE: String = "KETTLE_GRADLE_SEED_INIT_SCRIPT"

/**
 * Arguments that make a nested TestKit build resolve plugins and libraries from [seed] only, through [initScript].
 * Empty outside GitHub Actions without both; in Actions a missing seed or script fails, so a skipped prefetch step is
 * reported as such instead of surfacing as a download.
 */
fun gradleSeedInitArgs(
    initScript: String?,
    seed: Path?,
    inGithubActions: Boolean
): Array<String> {
    if (inGithubActions) {
        check(seed != null) { "$SEED_REPOSITORY_VARIABLE is not set: the Gradle prefetch step did not run" }
        check(initScript != null) { "$SEED_INIT_SCRIPT_VARIABLE is not set: the Gradle prefetch step did not run" }
    }
    return if (seed != null && initScript != null) arrayOf("-I", initScript) else []
}

/**
 * Where coursier keeps the files of [repositoryUrl] below its cache directory: the scheme, the host (with the port
 * percent-encoded) and the path, one directory each.
 */
fun coursierCacheSubdir(repositoryUrl: String): String {
    val uri = URI(repositoryUrl)
    val host = if (uri.port == -1) uri.host else "${uri.host}%3A${uri.port}"
    return listOf(uri.scheme, host, uri.rawPath.trim('/')).filter { it.isNotEmpty() }.joinToString("/")
}

/** [relative] as coursier names it in its cache: a `+` in a version directory or file name is stored as `%2B`. */
private fun coursierFileName(relative: Path): String = relative.toString().replace("+", "%2B")

/**
 * Copies [seed] into [cache] where coursier looks for files of [repositoryUrl], leaving files that are already
 * there alone. The tests give every sbt run a fresh coursier cache, so a prefetched directory has to be put into it.
 */
fun seedCoursierCache(
    seed: Path,
    cache: Path,
    repositoryUrl: String
) {
    val target = cache.resolve(coursierCacheSubdir(repositoryUrl))
    Files.walk(seed).use { files ->
        for (file in files) {
            val destination = target.resolve(coursierFileName(seed.relativize(file)))
            if (Files.isDirectory(file)) {
                Files.createDirectories(destination)
            } else if (!Files.exists(destination)) {
                Files.copy(file, destination)
            }
        }
    }
}

/**
 * Environment for an sbt, Mill or scala-cli process that resolves from [seed]: the seed is copied into [cache] under
 * the layout of [repositoryUrl], and coursier is switched to offline mode, so a file the seed lacks fails the
 * resolution instead of being downloaded. Empty, and nothing copied, without a seed.
 */
fun offlineSeedEnv(
    seed: Path?,
    cache: Path,
    repositoryUrl: String
): Map<String, String> {
    if (seed == null) return emptyMap()
    seedCoursierCache(seed, cache, repositoryUrl)
    return mapOf("COURSIER_MODE" to "offline")
}

/** Content of an sbt launcher repositories file naming `local` and [mirrorUrl]; `null` when there is no mirror. */
fun sbtRepositoriesFileContent(mirrorUrl: String?): String? = mirrorUrl?.let {
    "[repositories]\n  local\n  kettle-ci-mirror: $it\n"
}

/**
 * JVM arguments that make the sbt launcher's own bootstrap (resolving `org.scala-sbt:sbt` and its dependencies)
 * use the CI mirror instead of Maven Central, with the repositories file written into [dir]. Empty, and nothing
 * written, when [mirrorUrl] is `null`. `sbt.override.build.repos` stays unset on purpose: the probe builds declare
 * their own `file://` fixture resolvers that an override would drop.
 */
fun sbtMirrorLauncherArgs(mirrorUrl: String?, dir: Path): List<String> {
    val content = sbtRepositoriesFileContent(mirrorUrl) ?: return []
    val file = dir.resolve("sbt-repositories")
    Files.writeString(file, content)
    return ["-Dsbt.repository.config=$file"]
}

/** [sbtMirrorLauncherArgs] for the mirror this CI run is configured with. */
fun ciSbtLauncherArgs(dir: Path): List<String> = sbtMirrorLauncherArgs(ciMirrorUrl, dir)

/**
 * Content of a coursier mirrors file (`COURSIER_MIRRORS`) that redirects both Maven Central hosts to [mirrorUrl];
 * `null` when there is no mirror. Each host gets its own entry because coursier ignores a `|`-joined `from`. coursier applies it to every request, including a build's explicit
 * `Resolver.mavenCentral`, which the sbt repositories file does not reach.
 */
fun coursierMirrorsFileContent(mirrorUrl: String?): String? = mirrorUrl?.let {
    val to = it.trimEnd('/')
    "central.from=$MAVEN_CENTRAL\ncentral.to=$to\n" +
        "central-apache.from=$MAVEN_CENTRAL_APACHE\ncentral-apache.to=$to\n"
}

/** Environment for a coursier-based child process (sbt, Mill, scala-cli), with the mirrors file written into [dir]. */
fun coursierMirrorEnv(mirrorUrl: String?, dir: Path): Map<String, String> {
    val content = coursierMirrorsFileContent(mirrorUrl) ?: return emptyMap()
    val file = dir.resolve("coursier-mirrors.properties")
    Files.writeString(file, content)
    return mapOf("COURSIER_MIRRORS" to file.toString())
}

/** [coursierMirrorEnv] for the mirror this CI run is configured with. */
fun ciCoursierMirrorEnv(dir: Path): Map<String, String> = coursierMirrorEnv(ciMirrorUrl, dir)

/** [ciCoursierMirrorEnv] plus the seeded cache and offline mode when [SEED_REPOSITORY_VARIABLE] is set. */
fun ciSeededCoursierEnv(dir: Path): Map<String, String> {
    val seed = seedRepositoryDir(System.getenv())
    requireSeedInGithubActions(seed, System.getenv("GITHUB_ACTIONS") == "true")
    return ciCoursierMirrorEnv(dir) + offlineSeedEnv(seed, dir.resolve("csr"), mavenCentralBase)
}

/**
 * [ciCoursierMirrorEnv] plus the seeded cache and offline mode when [SEED_REPOSITORY_VARIABLE] is set, and
 * `MILL_FINAL_DOWNLOAD_FOLDER` and `MILL_DOWNLOAD_PATH` naming the prefetched distributions: the directory
 * `KETTLE_MILL_FINAL_DOWNLOAD_FOLDER` (or the older `KETTLE_MILL_DOWNLOAD_PATH`) names, else one built from the seed.
 * Mill 1.1 launcher scripts read the first variable and the runner-installed older script reads the second. For Mill.
 */
fun ciMillCoursierMirrorEnv(dir: Path): Map<String, String> {
    val seed = seedRepositoryDir(System.getenv())
    requireSeedInGithubActions(seed, System.getenv("GITHUB_ACTIONS") == "true")
    val download = listOf("KETTLE_MILL_FINAL_DOWNLOAD_FOLDER", "KETTLE_MILL_DOWNLOAD_PATH")
        .firstNotNullOfOrNull { name -> System.getenv(name)?.takeIf { it.isNotBlank() } }
        ?.let { Path.of(it) }
        ?: millDownloadDir(seed, dir)
    return ciCoursierMirrorEnv(dir) +
        offlineSeedEnv(seed, dir.resolve("csr"), mavenCentralBase) +
        download?.let { mapOf("MILL_FINAL_DOWNLOAD_FOLDER" to "$it", "MILL_DOWNLOAD_PATH" to "$it") }.orEmpty()
}

/**
 * The prefetched Mill launcher script `mill-dist-<version>-mill.sh` inside [seed]. `null` without a seed outside GitHub
 * Actions, where a developer's run downloads the script itself. A seed that lacks the file fails, naming the file, and
 * so does a missing seed in GitHub Actions: neither falls back to a download.
 */
fun millDistLauncherScript(
    seed: Path?,
    version: String,
    inGithubActions: Boolean
): Path? {
    if (seed == null) {
        check(!inGithubActions) {
            "$SEED_REPOSITORY_VARIABLE is not set: the Mill prefetch step did not run, so Mill would be downloaded at test time"
        }
        return null
    }
    val script = seed.resolve("com/lihaoyi/mill-dist/$version/mill-dist-$version-mill.sh")
    check(Files.isRegularFile(script)) {
        "the seed $seed lacks com/lihaoyi/mill-dist/$version/mill-dist-$version-mill.sh: the Mill prefetch step did not fetch it"
    }
    return script
}

/**
 * A directory under [dir] that holds every prefetched Mill distribution (`mill-dist-<version>.exe`) of [seed] under the
 * name the Mill launcher script looks for (`<version>`), executable, so `MILL_FINAL_DOWNLOAD_FOLDER` and `MILL_DOWNLOAD_PATH` can point at it and the
 * launcher downloads nothing. `null` without a seed.
 */
fun millDownloadDir(seed: Path?, dir: Path): Path? {
    if (seed == null) return null
    val download = Files.createDirectories(dir.resolve("mill-download"))
    val distributions = seed.resolve("com/lihaoyi/mill-dist")
    if (!Files.isDirectory(distributions)) return download
    Files.list(distributions).use { versions ->
        for (versionDir in versions) {
            val version = versionDir.fileName.toString()
            val exe = versionDir.resolve("mill-dist-$version.exe")
            if (Files.isRegularFile(exe)) copyExecutable(exe, download.resolve(version))
        }
    }
    return download
}

private fun copyExecutable(source: Path, target: Path) {
    if (!Files.exists(target)) Files.copy(source, target)
    Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rwxr-xr-x"))
}

/** [script] with every Maven Central URL pointing at [base]; the Mill launcher script hardcodes Central. */
fun rewriteMavenCentralUrls(script: String, base: String): String =
    script.replace(MAVEN_CENTRAL, base).replace(MAVEN_CENTRAL_APACHE, base)

/** [rewriteMavenCentralUrls] towards the mirror this CI run is configured with. */
fun ciMirroredScript(script: String): String = rewriteMavenCentralUrls(script, mavenCentralBase)

/**
 * [launcher] when it is a shell script naming Maven Central, as a copy under [dir] with those URLs pointing at
 * [base]; [launcher] itself when it is a native binary or already needs no rewriting. A launcher installed on the
 * runner hardcodes Maven Central for the Mill distribution it downloads, so without the copy the mirror is bypassed.
 */
fun mirroredLauncher(
    launcher: Path,
    dir: Path,
    base: String
): Path {
    val bytes = Files.readAllBytes(launcher)
    if (bytes.size < 2 || bytes[0] != '#'.code.toByte() || bytes[1] != '!'.code.toByte()) return launcher
    val script = String(bytes, Charsets.UTF_8)
    val rewritten = rewriteMavenCentralUrls(script, base)
    if (rewritten == script) return launcher
    Files.createDirectories(dir)
    val copy = dir.resolve(launcher.fileName.toString())
    Files.writeString(copy, rewritten)
    Files.setPosixFilePermissions(copy, PosixFilePermissions.fromString("rwxr-xr-x"))
    return copy
}

/** [mirroredLauncher] towards the mirror this CI run is configured with, with the copy placed under [dir]. */
fun ciMirroredLauncher(launcher: Path, dir: Path): Path =
    mirroredLauncher(launcher, dir.resolve("mirrored-launcher"), mavenCentralBase).also {
        requireNoDirectCentralAccess(it, mavenCentralBase)
    }

/**
 * Fails when [launcher] is a shell script that would still download from Maven Central although [base] names a
 * mirror, so a test run cannot depend on Central being reachable.
 */
fun requireNoDirectCentralAccess(launcher: Path, base: String) {
    if (base == MAVEN_CENTRAL) return
    val bytes = Files.readAllBytes(launcher)
    if (bytes.size < 2 || bytes[0] != '#'.code.toByte() || bytes[1] != '!'.code.toByte()) return
    val script = String(bytes, Charsets.UTF_8)
    check(MAVEN_CENTRAL !in script && MAVEN_CENTRAL_APACHE !in script) {
        "launcher $launcher would download from Maven Central directly instead of $base"
    }
}

/**
 * The `.mill-version` content that pins [version] to Mill's JVM distribution. The native distribution resolves its
 * daemon with a coursier client that cannot use a plain `http` repository, which is what the CI mirror is.
 */
fun millJvmVersion(version: String): String = if (version.endsWith("-jvm")) version else "$version-jvm"

/**
 * Pins a Mill project in [projectDir] to [version] on the JVM that runs the tests. Without `.mill-jvm-version`,
 * Mill 1.1 resolves a JDK through coursier's JVM index and downloads it, which the offline seed does not hold.
 */
fun writeMillVersionFiles(projectDir: Path, version: String) {
    Files.writeString(projectDir.resolve(".mill-version"), millJvmVersion(version) + "\n")
    Files.writeString(projectDir.resolve(".mill-jvm-version"), "system\n")
}
