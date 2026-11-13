package halotukozak.kettle.testkit

/**
 * Numeric major/minor comparison for Scala 3 version strings.
 *
 * Which Scala 3 version the acceptance oracle runs against is a Gradle property
 * (`kettleScalaLatestVersion`/`kettleScalaLtsVersion`, overridable via `-PscalaTestVersion=<X>`), so every
 * version-conditional test assertion must be decided by the version actually resolved, never a hardcoded
 * literal. Comparison here is numeric, not lexicographic: `"3.10.0" < "3.4.0"` as strings, which would
 * silently skip assertions on a future Scala 3.10 line.
 */
object ScalaVersions {

    data class Version(val major: Int, val minor: Int)

    /**
     * Parses the leading `major.minor` of a Scala version string, ignoring any patch, suffix, or
     * release-candidate tail (`"3.7.0-RC1"` parses as `3 to 7`).
     *
     * @throws IllegalArgumentException if [version] has no numeric `major.minor` prefix — a malformed value
     * must fail loudly rather than degrade to `0 to 0` and skip an assertion for the wrong reason.
     */
    fun parse(version: String): Version {
        val match = Regex("""^(\d+)\.(\d+)""").find(version.trim())
        require(match != null) { "Not a Scala version string: '$version'" }
        return Version(match.groupValues[1].toInt(), match.groupValues[2].toInt())
    }

    /** True when [version]'s major/minor is at or above [major].[minor]. */
    fun atLeast(
        version: String,
        major: Int,
        minor: Int,
    ): Boolean {
        val [actualMajor, actualMinor] = parse(version)
        return actualMajor > major || (actualMajor == major && actualMinor >= minor)
    }
}
