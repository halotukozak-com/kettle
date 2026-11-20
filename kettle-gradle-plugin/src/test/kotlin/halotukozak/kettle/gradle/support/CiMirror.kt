package halotukozak.kettle.gradle.support

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

private val ciMirrorInitScript: String? = System.getenv("KETTLE_MAVEN_MIRROR_INIT_SCRIPT")?.takeIf { it.isNotBlank() }

private val rawCiMirrorUrl: String? = System.getenv("KETTLE_MAVEN_MIRROR_URL")?.trim()

private val ciMirrorUrl: String? = rawCiMirrorUrl?.takeIf { it.isNotEmpty() && it != "off" }

/**
 * Arguments that make a nested TestKit build resolve through the CI Maven Central mirror. A TestKit build has its
 * own Gradle user home, so the init script CI installs under the runner's user home never reaches it. Empty
 * outside CI, where the variable is not set.
 */
val ciMirrorArgs: Array<String> = ciMirrorInitScript?.let { arrayOf("-I", it) } ?: []

/**
 * Base URL (no trailing slash) of the Maven Central layout for downloads a test makes itself, outside Gradle: the CI
 * mirror when `KETTLE_MAVEN_MIRROR_URL` names one, Maven Central itself otherwise. Maven Central answers HTTP 429 to
 * the shared CI runner IPs, which fails a direct download.
 */
val mavenCentralBase: String = ciMirrorUrl?.trimEnd('/') ?: MAVEN_CENTRAL

private const val MAVEN_CENTRAL: String = "https://repo1.maven.org/maven2"

private const val MAVEN_CENTRAL_APACHE: String = "https://repo.maven.apache.org/maven2"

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

/** [script] with every Maven Central URL pointing at [base]; the Mill launcher script hardcodes Central. */
fun rewriteMavenCentralUrls(script: String, base: String): String = script.replace(MAVEN_CENTRAL, base)

/** [rewriteMavenCentralUrls] towards the mirror this CI run is configured with. */
fun ciMirroredScript(script: String): String = rewriteMavenCentralUrls(script, mavenCentralBase)

/**
 * [launcher] when it is a shell script naming Maven Central, as a copy under [dir] with those URLs pointing at
 * [base]; [launcher] itself when it is a native binary or already needs no rewriting. A launcher installed on the
 * runner hardcodes Maven Central for the Mill distribution it downloads, so without the copy the mirror is bypassed.
 */
fun mirroredLauncher(launcher: Path, dir: Path, base: String): Path {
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
    mirroredLauncher(launcher, dir.resolve("mirrored-launcher"), mavenCentralBase)

/** Whether a tool's [output] reports an HTTP 429, which Maven Central answers to shared CI runner IPs. */
fun isRateLimited(output: String): Boolean = RATE_LIMITED.containsMatchIn(output)

private val RATE_LIMITED = Regex("""(?:error:|HTTP)\s*429\b""")

/**
 * Runs [action] up to [maxAttempts] times while [retry] holds for its result, calling [sleep] with a delay that
 * starts at [initialDelayMillis] and doubles after each attempt. Returns the last result.
 */
fun <T> retryWithBackoff(
    maxAttempts: Int,
    initialDelayMillis: Long,
    sleep: (Long) -> Unit = Thread::sleep,
    retry: (T) -> Boolean,
    action: () -> T,
): T {
    var delay = initialDelayMillis
    var result = action()
    repeat(maxAttempts - 1) {
        if (!retry(result)) return result
        sleep(delay)
        delay *= 2
        result = action()
    }
    return result
}
