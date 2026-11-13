@file:Suppress("ktlint:standard:chain-method-continuation")

package halotukozak.kettle.gradle.support

/**
 * Arguments that make a nested TestKit build resolve through the CI Maven Central mirror. A TestKit build has its
 * own Gradle user home, so the init script CI installs under the runner's user home never reaches it. Empty
 * outside CI, where the variable is not set.
 */
val ciMirrorArgs: Array<String> =
    System.getenv("KETTLE_MAVEN_MIRROR_INIT_SCRIPT")?.takeIf { it.isNotBlank() }?.let { arrayOf("-I", it) } ?: []

/**
 * Base URL (no trailing slash) of the Maven Central layout for downloads a test makes itself, outside Gradle: the CI
 * mirror when `KETTLE_MAVEN_MIRROR_URL` names one, Maven Central itself otherwise. Maven Central answers HTTP 429 to
 * the shared CI runner IPs, which fails a direct download.
 */
val mavenCentralBase: String =
    System.getenv("KETTLE_MAVEN_MIRROR_URL")?.trim()?.takeIf { it.isNotEmpty() && it != "off" }?.trimEnd('/')
        ?: "https://repo1.maven.org/maven2"
