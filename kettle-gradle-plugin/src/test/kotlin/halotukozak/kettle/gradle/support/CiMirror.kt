package halotukozak.kettle.gradle.support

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
