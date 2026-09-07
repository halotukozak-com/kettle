package dev.kettle.consumer.support

import java.io.File
import java.util.zip.ZipFile

/**
 * The single canonical Kotlin-jar classifier for every consumer-side delivery layer.
 *
 * Hoisted VERBATIM from `dev.kettle.gradle.consumer.KettleDerivedJarTransform` (Phase 24-03) in Phase 25
 * (SHARE-01) so sbt (Phase 27) and Mill (Phase 28) can reuse the exact same, already-measured logic
 * instead of copy-pasting a denylist that has already grown once. The three-signal denylist and every
 * constant value below are byte-identical to what shipped against real Arrow / real kotlin-stdlib in v1.2.
 */
object KotlinJarClassifier {
    private val KOTLIN_METADATA_MARKER: ByteArray = "kotlin/Metadata".toByteArray(Charsets.UTF_8)

    // 24-RESEARCH.md §2's filename-prefix half of the denylist. Deliberately includes the
    // subsumed-by-"kotlin-stdlib" jdk7/8/common prefixes verbatim (matches the research citation exactly,
    // harmless redundancy) plus kotlin-reflect / kotlinx-coroutines / org.jetbrains:annotations.
    private val KOTLIN_RUNTIME_JAR_NAME_PREFIXES: List<String> =
        listOf(
            "kotlin-stdlib-jdk7",
            "kotlin-stdlib-jdk8",
            "kotlin-stdlib-common",
            "kotlin-stdlib",
            "kotlin-reflect",
            "kotlinx-coroutines-",
            "annotations-",
        )

    // kotlin-stdlib-2.4.0.jar's manifest carries this line verbatim -- stdlib-exclusive, survives a
    // filename rename/relocation (24-RESEARCH.md §2).
    private const val KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX = "Kotlin-Runtime-Component:"
    private const val KOTLIN_MODULE_ENTRY_PREFIX = "META-INF/kotlin-stdlib"
    private const val KOTLIN_MODULE_ENTRY_SUFFIX = ".kotlin_module"

    /**
     * True if [jar] contains at least one `.class` entry whose constant pool references
     * `Lkotlin/Metadata;` -- i.e. it was compiled by kotlinc and has a declaration surface Kettle can
     * derive TASTY for. A jar with none has nothing to derive.
     */
    fun carriesKotlinMetadata(jar: File): Boolean {
        if (!jar.isFile) return false
        return ZipFile(jar).use { zip ->
            zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.endsWith(".class") }
                .any { entry ->
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    indexOfBytes(bytes, KOTLIN_METADATA_MARKER) >= 0
                }
        }
    }

    /**
     * The three-signal Kotlin-runtime-jar denylist (24-RESEARCH.md §2) -- ANY ONE signal alone is
     * sufficient: (1) filename starts with a known Kotlin-runtime prefix; (2) META-INF/MANIFEST.MF
     * carries a "Kotlin-Runtime-Component:" line; (3) a META-INF/kotlin-stdlib*.kotlin_module entry.
     * A matched jar HAS @Metadata and (for kotlin-stdlib) IS an MRJAR, so [carriesKotlinMetadata] alone
     * would wrongly derive it -- this guard MUST run first. Matched jars pass through a delivery layer
     * unchanged (plain Java interop for kotlin.jvm.internal.Intrinsics etc.).
     */
    fun isKotlinRuntimeJar(jar: File): Boolean {
        if (!jar.isFile) return false
        if (KOTLIN_RUNTIME_JAR_NAME_PREFIXES.any { jar.name.startsWith(it) }) return true
        return ZipFile(jar).use { zip ->
            val manifestEntry = zip.getEntry("META-INF/MANIFEST.MF")
            val manifestHasMarker =
                manifestEntry != null &&
                    zip.getInputStream(manifestEntry).use { it.readBytes() }
                        .toString(Charsets.UTF_8)
                        .lineSequence()
                        .any { it.startsWith(KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX) }
            manifestHasMarker ||
                zip.entries().asSequence().any { entry ->
                    entry.name.startsWith(KOTLIN_MODULE_ENTRY_PREFIX) &&
                        entry.name.endsWith(KOTLIN_MODULE_ENTRY_SUFFIX)
                }
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
