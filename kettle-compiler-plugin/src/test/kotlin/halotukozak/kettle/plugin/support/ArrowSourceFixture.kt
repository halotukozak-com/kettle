package halotukozak.kettle.plugin.support

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The pinned subset of REAL arrow-core source every Arrow test compiles. Gradle's `prepareArrowSources` task
 * fetches it from the commit named by `kettleArrowPin` and flattens it per `arrow-sources.manifest`; the tests
 * receive the result through the `kettle.arrowSources.*` system properties.
 */
object ArrowSourceFixture {
    private const val GRADLE_TASK = ":kettle-compiler-plugin:prepareArrowSources"

    /** `kettleArrowPin`, `<tag>:<commit>`. */
    val arrowPin: String = requiredProperty("kettle.arrowPin")

    val ARROW_TAG: String = arrowPin.substringBefore(':')

    /** The generated tree's root. */
    val root: Path = Paths.get(requiredProperty("kettle.arrowSources.dir"))

    /** The generated paths the manifest lists, relative to [root]. */
    fun manifestPaths(): List<String> = Files
        .readAllLines(Paths.get(requiredProperty("kettle.arrowSources.manifest")))
        .filter(String::isNotBlank)
        .map { it.trim().substringBefore(' ') }

    /** Every generated `.kt` file, sorted by path — the argument list for `KettleCompilation.compileFiles`. */
    fun sources(): List<Path> {
        verifyRows(root, manifestPaths())
        return Files.walk(root).use { stream ->
            stream
                .filter { it.toString().endsWith(".kt") }
                .sorted()
                .toList()
        }
    }

    /** The generated files whose path starts with `arrow/core/raise/` — the excluded Raise package. */
    fun raiseSources(): List<Path> = sources().filter {
        root
            .relativize(it)
            .toString()
            .replace('\\', '/')
            .startsWith("arrow/core/raise/")
    }

    /** [sources] minus [raiseSources] — used only for assertions about what SHOULD emit TASTY. */
    fun nonRaiseSources(): List<Path> = sources() - raiseSources().toSet()

    /** Fails naming the first manifest row that has no file under [dir]. */
    fun verifyRows(dir: Path, rows: List<String>) {
        rows.firstOrNull { !Files.isRegularFile(dir.resolve(it)) }?.let {
            error("manifest row $it has no file under $dir; run $GRADLE_TASK")
        }
    }

    /** A system property set by the Gradle test wiring; a missing one means the test ran without that wiring. */
    fun requiredProperty(name: String): String = System.getProperty(name)
        ?: error("system property $name is not set; run the tests through Gradle so $GRADLE_TASK feeds them")
}
