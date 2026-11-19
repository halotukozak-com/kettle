package halotukozak.kettle.gradle.support

import java.nio.file.Files
import java.nio.file.Path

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
val mavenCentralBase: String = ciMirrorUrl?.trimEnd('/') ?: "https://repo1.maven.org/maven2"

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
