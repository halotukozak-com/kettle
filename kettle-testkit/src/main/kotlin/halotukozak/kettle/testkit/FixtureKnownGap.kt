package halotukozak.kettle.testkit

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.name

/**
 * A fixture that pins non-target behaviour carries `knownGapReason=<reason>; flips when <condition>` in its
 * `setup.properties`. The same marker, `KNOWN-GAP: <reason>; flips when <condition>`, tags a pinning
 * `@Test` in source.
 */
object FixtureKnownGap {
    private const val FLIPS_WHEN = "; flips when "
    private val GAP_DESCRIPTION =
        Regex("""^(gap\b|known limitation)|\bscoped gap\b|\bis a gap\b""", RegexOption.IGNORE_CASE)

    fun parse(props: Properties, setupFile: Path): String? {
        val reason = props.getProperty("knownGapReason") ?: return null
        check(FLIPS_WHEN in reason.trim()) { "$setupFile's knownGapReason must read '<reason>$FLIPS_WHEN<condition>'" }
        return reason.trim()
    }

    /** Names of the fixture folders under [root] whose description claims a gap but have no `knownGapReason`. */
    fun unmarkedGapFixtures(root: Path): List<String> = discoverFixtureDirs(root)
        .filter { dir ->
            val props = Properties().also { p -> Files.newBufferedReader(dir.resolve("setup.properties")).use(p::load) }
            GAP_DESCRIPTION.containsMatchIn(props.getProperty("description").orEmpty().trim()) &&
                props.getProperty("knownGapReason") == null
        }.map { it.name }
}
