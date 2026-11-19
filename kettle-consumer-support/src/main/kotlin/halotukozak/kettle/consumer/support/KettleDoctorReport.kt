package halotukozak.kettle.consumer.support

import halotukozak.kettle.consumer.support.KotlinJarClassifier.carriesKotlinMetadata
import halotukozak.kettle.consumer.support.KotlinJarClassifier.isKotlinRuntimeJar
import java.io.File

/** A classpath entry's would-substitute/would-skip decision, mirroring every delivery layer's own logic. */
public enum class DoctorDecision {
    WOULD_SUBSTITUTE,
    WOULD_SKIP_NOT_A_JAR,
    WOULD_SKIP_KOTLIN_RUNTIME,
    WOULD_SKIP_NO_KOTLIN_METADATA,
}

/** A classpath entry's derived-jar cache status, or [TOOL_MANAGED]/[NOT_APPLICABLE] when not inspectable. */
public enum class DoctorCacheStatus { HIT, MISS, TOOL_MANAGED, NOT_APPLICABLE }

/** One classpath entry's doctor decision, human-readable [reason] included. */
public class DoctorEntry(
    public val fileName: String,
    public val path: String,
    public val decision: DoctorDecision,
    internal val cacheStatus: DoctorCacheStatus,
    public val reason: String,
)

/**
 * Read-only classpath report shared by every delivery layer's doctor command. Classifies each entry by
 * calling [KotlinJarClassifier] and [DerivedJarCache] only, in the same order every real substitution
 * path uses -- never derives anything, never calls [DerivedJarCache.store].
 */
public object KettleDoctorReport {
    public const val LINE_PREFIX: String = "kettle-doctor"
    public const val ROW_PATTERN: String =
        "^kettle-doctor \\| scope=(compile|runtime) \\| ([^|]+) \\| (WOULD_[A-Z_]+) \\| " +
            "cache=(HIT|MISS|TOOL_MANAGED|NOT_APPLICABLE) \\| (.+)$"

    /** Classifies each of [entries] read-only; [cache] `null` means the tool manages its own cache. */
    @JvmStatic
    public fun of(
        entries: List<File>,
        kettleVersion: String,
        scalaVersion: String,
        cache: DerivedJarCache?,
    ): List<DoctorEntry> = entries.map { file -> classify(file, kettleVersion, scalaVersion, cache) }

    private fun classify(
        file: File,
        kettleVersion: String,
        scalaVersion: String,
        cache: DerivedJarCache?,
    ): DoctorEntry = when {
        !file.isFile || !file.name.endsWith(".jar") -> {
            DoctorEntry(
                file.name,
                file.path,
                DoctorDecision.WOULD_SKIP_NOT_A_JAR,
                DoctorCacheStatus.NOT_APPLICABLE,
                "not a jar file; passed through unchanged",
            )
        }

        isKotlinRuntimeJar(file) -> {
            DoctorEntry(
                file.name,
                file.path,
                DoctorDecision.WOULD_SKIP_KOTLIN_RUNTIME,
                DoctorCacheStatus.NOT_APPLICABLE,
                "Kotlin runtime jar; passed through unchanged",
            )
        }

        !carriesKotlinMetadata(file) -> {
            DoctorEntry(
                file.name,
                file.path,
                DoctorDecision.WOULD_SKIP_NO_KOTLIN_METADATA,
                DoctorCacheStatus.NOT_APPLICABLE,
                "no kotlin/Metadata class; nothing to derive",
            )
        }

        cache == null -> {
            DoctorEntry(
                file.name,
                file.path,
                DoctorDecision.WOULD_SUBSTITUTE,
                DoctorCacheStatus.TOOL_MANAGED,
                "carries kotlin/Metadata; derived-jar caching is managed by the build tool",
            )
        }

        else -> {
            val hash = DerivedJarCache.contentHash(file)
            val cached = cache.lookup(hash, kettleVersion, scalaVersion)
            if (cached != null) {
                DoctorEntry(
                    file.name,
                    file.path,
                    DoctorDecision.WOULD_SUBSTITUTE,
                    DoctorCacheStatus.HIT,
                    "carries kotlin/Metadata; derived jar cached as ${cached.name}",
                )
            } else {
                DoctorEntry(
                    file.name,
                    file.path,
                    DoctorDecision.WOULD_SUBSTITUTE,
                    DoctorCacheStatus.MISS,
                    "carries kotlin/Metadata; would derive, cache key $hash-$kettleVersion-$scalaVersion",
                )
            }
        }
    }

    /** Renders [entries] as the one fixed line format every delivery layer prints verbatim. */
    @JvmStatic
    internal fun render(
        tool: String,
        scope: String,
        entries: List<DoctorEntry>,
    ): String {
        require(scope == "compile" || scope == "runtime") { "scope must be compile or runtime, was: $scope" }
        require(tool == "gradle" || tool == "sbt" || tool == "mill") { "tool must be gradle, sbt or mill, was: $tool" }
        val substituteCount = entries.count { it.decision == DoctorDecision.WOULD_SUBSTITUTE }
        val header = "$LINE_PREFIX: tool=$tool scope=$scope entries=${entries.size} " +
            "substitute=$substituteCount skip=${entries.size - substituteCount}"
        val rows = entries.map { entry ->
            val safeFileName = entry.fileName.replace("|", "_")
            "$LINE_PREFIX | scope=$scope | $safeFileName | ${entry.decision} | cache=${entry.cacheStatus} | ${entry.reason}"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    /** Classifies and renders [entries] in one call -- the entry point every delivery layer's task uses. */
    @JvmStatic
    public fun report(
        tool: String,
        scope: String,
        entries: List<File>,
        kettleVersion: String,
        scalaVersion: String,
        cache: DerivedJarCache?,
    ): String = render(tool, scope, of(entries, kettleVersion, scalaVersion, cache))
}
