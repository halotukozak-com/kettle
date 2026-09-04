package dev.kettle.metadata

import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode

private const val METADATA_DESC = "Lkotlin/Metadata;"

/** One compiled Kotlin/Java class, read once: its bytes, its ASM node, and its @Metadata (null if absent). */
data class KotlinClassFile(
    val internalName: String,
    val node: ClassNode,
    val metadata: KotlinClassMetadata?,
)

/**
 * The front-end's single point of contact with a `.class`'s raw bytes and its `@kotlin.Metadata` annotation.
 *
 * 19-SPIKE-VERDICT.md §8: "ONE call site" — every future `@Metadata` read anywhere in this module funnels
 * through [readMetadataLenient]. The strict reader is never used anywhere in this module (§2's measured
 * Blocker-B policy: a too-new `mv` must still read successfully with a usable model, never abort the whole
 * module).
 */
object MetadataReader {
    /**
     * Parses [bytes] into an ASM [ClassNode]. Method bodies are skipped (`ClassReader.SKIP_CODE`) — nothing
     * in this front-end executes a class, it only reads its static shape.
     */
    fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }

    fun read(bytes: ByteArray): KotlinClassFile = read(classNodeOf(bytes))

    fun read(node: ClassNode): KotlinClassFile = KotlinClassFile(node.name, node, readMetadataLenient(node))

    /**
     * THE ONE AND ONLY lenient-metadata-read call site in this module (19-SPIKE-VERDICT.md §8) — see the
     * actual call below. The strict reader is NEVER used here (§2's measured policy). Phase 22 / EXTRACT-04
     * adds the exactly-one-module-level too-new-`mv` diagnostic HERE and nowhere else.
     *
     * Returns `null` when the class carries no `@Metadata` annotation at all — a plain Java class, or a
     * stripped/obfuscated one (indistinguishable at this single-class layer, per §2's skew matrix). If the
     * lenient read itself throws for one genuinely malformed class, that is caught here and also surfaces as
     * `null` — the CALLER decides whether a `null` means "Java class" or "malformed" and issues the located
     * per-class refusal (plan 20-04's job, not this reader's).
     */
    fun readMetadataLenient(node: ClassNode): KotlinClassMetadata? {
        val metadata = node.metadataAnnotation()?.toKotlinMetadata() ?: return null
        return try {
            KotlinClassMetadata.readLenient(metadata)
        } catch (_: Exception) {
            null
        }
    }
}

private fun ClassNode.metadataAnnotation(): AnnotationNode? = (visibleAnnotations ?: emptyList()).firstOrNull { it.desc == METADATA_DESC }

@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.annotationValue(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

/**
 * Reconstructs a [Metadata] annotation instance from this class's `@kotlin.Metadata` ASM annotation node —
 * the same recipe `MetadataFixtures.kt` (test scope, Phase 19) already proved against the pinned toy jar.
 */
private fun AnnotationNode.toKotlinMetadata(): Metadata =
    Metadata(
        kind = annotationValue<Int>("k"),
        metadataVersion = annotationValue<List<Int>>("mv")?.toIntArray(),
        data1 = annotationValue<List<String>>("d1")?.toTypedArray(),
        data2 = annotationValue<List<String>>("d2")?.toTypedArray(),
        extraString = annotationValue<String>("xs"),
        packageName = annotationValue<String>("pn"),
        extraInt = annotationValue<Int>("xi"),
    )
