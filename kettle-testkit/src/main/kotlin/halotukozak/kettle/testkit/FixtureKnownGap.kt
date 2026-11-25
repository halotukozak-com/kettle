package halotukozak.kettle.testkit

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.name

/**
 * A fixture that pins non-target behaviour carries `knownGapReason=<reason>; flips when <condition>` in its
 * `setup.properties`; one that waits on an upstream fix carries `knownGapUpstreamReason` with the same shape plus the
 * upstream issue URL. A pinning `@Test` in source carries the same reason as a known-gap comment directly above it.
 */
object FixtureKnownGap {
    private const val FLIPS_WHEN = "; flips when "
    private val GAP_DESCRIPTION =
        Regex("""^(gap\b|known limitation)|\bscoped gap\b|\bis a gap\b""", RegexOption.IGNORE_CASE)

    private val UPSTREAM_URL = Regex("""https://github\.com/[\w.-]+/[\w.-]+/(issues|pull)/\d+""")

    /** The own-work or upstream reason of a fixture, or null when it carries neither key. */
    fun parse(props: Properties, setupFile: Path): String? {
        val reason = props.getProperty("knownGapReason")?.trim()
        val upstream = props.getProperty("knownGapUpstreamReason")?.trim()
        check(reason == null || upstream == null) {
            "$setupFile carries both knownGapReason and knownGapUpstreamReason; keep one"
        }
        reason?.let {
            check(FLIPS_WHEN in it) { "$setupFile's knownGapReason must read '<reason>$FLIPS_WHEN<condition>'" }
        }
        upstream?.let {
            check(FLIPS_WHEN in it && UPSTREAM_URL.containsMatchIn(it)) {
                "$setupFile's knownGapUpstreamReason must read '<reason>$FLIPS_WHEN<condition>; <upstream issue url>'"
            }
        }
        return reason ?: upstream
    }

    /**
     * Names of the fixture folders under [root] whose description claims a gap but have neither `knownGapReason`
     * nor `knownGapUpstreamReason`.
     */
    fun unmarkedGapFixtures(root: Path): List<String> = discoverFixtureDirs(root)
        .filter { dir ->
            val props = Properties().also { p -> Files.newBufferedReader(dir.resolve("setup.properties")).use(p::load) }
            GAP_DESCRIPTION.containsMatchIn(props.getProperty("description").orEmpty().trim()) &&
                props.getProperty("knownGapReason") == null && props.getProperty("knownGapUpstreamReason") == null
        }.map { it.name }
}
