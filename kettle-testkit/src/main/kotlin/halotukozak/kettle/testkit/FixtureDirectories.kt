package halotukozak.kettle.testkit

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.name

/** Lists every fixture subdirectory directly under [root] (one level, each containing its own
 *  `setup.properties`), sorted by name for stable test-report ordering. */
@Suppress(
    "ktlint:standard:function-signature",
    "ktlint:standard:if-else-wrapping",
    "ktlint:standard:multiline-if-else",
)
fun discoverFixtureDirs(root: Path): List<Path> =
    if (!Files.isDirectory(root)) []
    else Files.list(root).use { stream ->
        stream
            .filter { Files.isDirectory(it) && Files.exists(it.resolve("setup.properties")) }
            .sorted(compareBy { it.name })
            .toList()
    }

/** A fixture folder's loaded `setup.properties`. [require] reads a mandatory, non-blank key. */
class SetupProperties(private val setupFile: Path) {
    val properties: Properties = Properties().also { props -> Files.newBufferedReader(setupFile).use(props::load) }

    @IgnorableReturnValue
    fun require(key: String): String = properties.getProperty(key)?.trim()?.ifBlank { null }
        ?: error("$setupFile is missing required key '$key'")
}
