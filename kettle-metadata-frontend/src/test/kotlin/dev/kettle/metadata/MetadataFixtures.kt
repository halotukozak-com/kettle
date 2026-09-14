package dev.kettle.metadata

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

/**
 * Test-scope `@Metadata` plumbing for Phase 19's Blocker B measurement.
 *
 * This is NOT the front-end — no `KotlinClassMetadata`-to-intermediate-model mapping lives here
 * (EXTRACT-01, Phase 20). It only extracts, patches, strips and leniently reads the `@Metadata`
 * annotation off a `.class`'s bytes, using the official kotlinlang ASM recipe (19-RESEARCH.md §
 * "Code Examples").
 */

private const val METADATA_DESC = "Lkotlin/Metadata;"

/** Parses [bytes] into an ASM [ClassNode]. Method bodies are skipped — nothing here executes a class. */
fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }

/** The `@kotlin.Metadata` annotation node on this class, or `null` if the class carries none (stripped/not Kotlin). */
fun ClassNode.metadataAnnotation(): AnnotationNode? = (visibleAnnotations ?: emptyList()).firstOrNull {
    it.desc ==
        METADATA_DESC
}

/** Looks up a single flat key/value pair (Java-annotation-node encoding: `[key, value, key, value, ...]`). */
@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.value(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

/** The raw `mv` (metadata-version) array off this class's `@Metadata` annotation, or `null` if absent. */
fun ClassNode.metadataVersion(): List<Int>? = metadataAnnotation()?.value<List<Int>>("mv")

/**
 * Reconstructs a [Metadata] annotation instance from this class's `@kotlin.Metadata` ASM annotation node —
 * the raw material both [readMetadataLenient] and a deliberate `readStrict` contrast test feed to the
 * `kotlin-metadata-jvm` reader. Returns `null` when the class carries no `@Metadata` annotation at all.
 */
fun ClassNode.reconstructMetadataAnnotation(): Metadata? {
    val ann = metadataAnnotation() ?: return null
    return Metadata(
        kind = ann.value<Int>("k"),
        metadataVersion = ann.value<List<Int>>("mv")?.toIntArray(),
        data1 = ann.value<List<String>>("d1")?.toTypedArray(),
        data2 = ann.value<List<String>>("d2")?.toTypedArray(),
        extraString = ann.value<String>("xs"),
        packageName = ann.value<String>("pn"),
        extraInt = ann.value<Int>("xi"),
    )
}

/**
 * Reads this class's `@kotlin.Metadata` annotation with [KotlinClassMetadata.readLenient] — never
 * [KotlinClassMetadata.readStrict] (Kettle's consumer path always uses the lenient reader; see
 * `MetadataVersionGroundTruthTest`).
 *
 * Returns `null` when the class carries no `@Metadata` annotation at all — a stripped or non-Kotlin class.
 */
fun ClassNode.readMetadataLenient(): KotlinClassMetadata? =
    reconstructMetadataAnnotation()?.let(KotlinClassMetadata::readLenient)

/**
 * Returns [classBytes] with the `@Metadata` annotation's `mv` array replaced by [newMv]. Uses a
 * non-frame-computing `ClassWriter(0)` — `COMPUTE_FRAMES` would try to classload `kettle.sample` classes,
 * which are not on this module's classpath by design (`checkFrontendPurity`).
 */
fun patchMetadataVersion(classBytes: ByteArray, newMv: List<Int>): ByteArray {
    val node = classNodeOf(classBytes)
    val ann = node.metadataAnnotation() ?: error("no @Metadata annotation to patch")
    val values = ann.values ?: error("@Metadata annotation on ${node.name} has no values")
    val mvIndex =
        (0 until values.size / 2).firstOrNull { values[it * 2] == "mv" }
            ?: error("@Metadata annotation on ${node.name} has no 'mv' entry")
    values[mvIndex * 2 + 1] = newMv
    val writer = ClassWriter(0)
    node.accept(writer)
    return writer.toByteArray()
}

/**
 * Returns [classBytes] with the `@kotlin.Metadata` annotation removed entirely — simulating a stripped or
 * obfuscated class. Uses a non-frame-computing `ClassWriter(0)`, same rationale as [patchMetadataVersion].
 */
fun stripMetadata(classBytes: ByteArray): ByteArray {
    val node = classNodeOf(classBytes)
    val ann = node.metadataAnnotation()
    if (ann != null) node.visibleAnnotations?.remove(ann)
    val writer = ClassWriter(0)
    node.accept(writer)
    return writer.toByteArray()
}

/** Reads one entry's raw bytes out of a jar at [jar], e.g. `"kettle/sample/Point.class"`. */
fun classBytesFromJar(jar: Path, entry: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
    val zipEntry = zip.getEntry(entry) ?: error("no entry '$entry' in $jar")
    zip.getInputStream(zipEntry).use { it.readBytes() }
}

/** The pinned toy fixture jar (kotlinc matching Kettle's `kettleKotlinVersion` pin, `@Metadata` `mv` = 2.4.0's). */
val PINNED_TOY_JAR: Path =
    Path.of(
        System.getProperty("kettle.toyFixture.jar")
            ?: error(
                "system property kettle.toyFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts",
            ),
    )

/**
 * The older-metadata toy fixture jar (same toy source, `@Metadata` `mv` = `[2, 0, 0]`, stamped via
 * `-Xmetadata-version=2.0.0` on the SAME pinned kotlinc — `kettle-testkit/build.gradle.kts`'s
 * `toyFixtureOld` source set). `null` only if the Task-1 ASM-patch-down fallback route was taken instead
 * (not the case here — the decisive check confirmed `-Xmetadata-version=2.0.0` stamps `mv` correctly).
 */
val OLDER_TOY_JAR: Path? =
    System.getProperty("kettle.toyFixtureOld.jar")?.let(Path::of)?.takeIf(Files::exists)
