package dev.kettle.consumer.support

import java.io.File
import java.util.zip.ZipFile

/**
 * The single canonical Kotlin-jar classifier for every consumer-side delivery layer (Gradle, sbt, Mill),
 * so each build-tool integration shares the exact same logic instead of copy-pasting a denylist.
 */
object KotlinJarClassifier {
    private val KOTLIN_METADATA_MARKER: ByteArray = "kotlin/Metadata".toByteArray(Charsets.UTF_8)

    // Filename-prefix half of the denylist. Deliberately includes the jdk7/8/common prefixes even though
    // they're subsumed by "kotlin-stdlib" (harmless redundancy) plus kotlin-reflect / org.jetbrains:annotations.
    //
    // kotlinx-coroutines WAS listed here (pre-v1.7, when suspend fun/coroutines had no representable Scala
    // 3 shape at all). It is now fully derivable -- kettle-coroutines-runtime's own whole-jar derivation
    // (bypassing this classifier entirely, direct ConsumerMain) proves it end-to-end, real JVM, since v1.7/
    // v2.0. Leaving the prefix here silently passed kotlinx-coroutines-core through EVERY consumer-side
    // delivery layer (Gradle/sbt/Mill) unchanged -- real, undereived Kotlin bytecode, not a hypothetical:
    // measured via examples/coroutines-showcase (`Dispatchers.getDefault()` instead of `.Default`,
    // `Flow.collect`'s raw positional `Continuation`/`Object` instead of a derived `using`/union return).
    private val KOTLIN_RUNTIME_JAR_NAME_PREFIXES: List<String> = [
        "kotlin-stdlib-jdk7",
        "kotlin-stdlib-jdk8",
        "kotlin-stdlib-common",
        "kotlin-stdlib",
        "kotlin-reflect",
        "annotations-",
    ]

    // kotlin-stdlib's own manifest carries this line verbatim -- stdlib-exclusive, and survives a
    // filename rename/relocation.
    private const val KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX = "Kotlin-Runtime-Component:"
    private const val KOTLIN_MODULE_ENTRY_PREFIX = "META-INF/kotlin-stdlib"
    private const val KOTLIN_MODULE_ENTRY_SUFFIX = ".kotlin_module"

    /**
     * True if [jar] contains at least one `.class` entry whose constant pool references
     * `Lkotlin/Metadata;` -- i.e. it was compiled by kotlinc and has a declaration surface Kettle can
     * derive TASTY for. A jar with none has nothing to derive.
     */
    fun carriesKotlinMetadata(jar: File): Boolean = jar.isFile && ZipFile(jar).use { zip ->
        zip
            .entries()
            .asSequence()
            .filter { !it.isDirectory && it.name.endsWith(".class") }
            .any { entry ->
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                indexOfBytes(bytes, KOTLIN_METADATA_MARKER) >= 0
            }
    }

    /**
     * The three-signal Kotlin-runtime-jar denylist -- ANY ONE signal alone is sufficient: (1) filename
     * starts with a known Kotlin-runtime prefix; (2) META-INF/MANIFEST.MF
     * carries a "Kotlin-Runtime-Component:" line; (3) a META-INF/kotlin-stdlib*.kotlin_module entry.
     * A matched jar HAS @Metadata and (for kotlin-stdlib) IS an MRJAR, so [carriesKotlinMetadata] alone
     * would wrongly derive it -- this guard MUST run first. Matched jars pass through a delivery layer
     * unchanged (plain Java interop for kotlin.jvm.internal.Intrinsics etc.).
     */
    fun isKotlinRuntimeJar(jar: File): Boolean = jar.isFile && (
        KOTLIN_RUNTIME_JAR_NAME_PREFIXES.any { jar.name.startsWith(it) } || ZipFile(jar).use { zip ->
            val manifestEntry = zip.getEntry("META-INF/MANIFEST.MF")
            val manifestHasMarker = manifestEntry != null &&
                zip
                    .getInputStream(manifestEntry)
                    .use { it.readBytes() }
                    .toString(Charsets.UTF_8)
                    .lineSequence()
                    .any { it.startsWith(KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX) }
            manifestHasMarker ||
                zip.entries().asSequence().any { entry ->
                    entry.name.startsWith(KOTLIN_MODULE_ENTRY_PREFIX) &&
                        entry.name.endsWith(KOTLIN_MODULE_ENTRY_SUFFIX)
                }
        }
    )

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int =
        if (needle.isEmpty() || haystack.size < needle.size) {
            -1
        } else {
            (0..haystack.size - needle.size).firstOrNull { i ->
                needle.indices.all { j -> haystack[i + j] == needle[j] }
            } ?: -1
        }
}
