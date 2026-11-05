package dev.kettle.metadata

import dev.kettle.util.catchToNull
import dev.kettle.util.nn
import dev.kettle.util.nullable
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

const val METADATA_DESC = "Lkotlin/Metadata;"

/** One compiled Kotlin/Java class, read once: its bytes, its ASM node, and its @Metadata (null if absent). */
data class KotlinClassFile(
    val internalName: String,
    val node: ClassNode,
    val metadata: KotlinClassMetadata?,
)

/**
 * The front-end's single point of contact with a `.class`'s raw bytes and its `@kotlin.Metadata` annotation.
 *
 * Every `@Metadata` read anywhere in this module funnels through [readMetadataLenient]. The strict reader
 * is never used anywhere in this module: a too-new `mv` must still read successfully with a usable model,
 * never abort the whole module.
 */
object MetadataReader {
    /**
     * Parses [bytes] into an ASM [ClassNode]. Method bodies are skipped (`ClassReader.SKIP_CODE`) — nothing
     * in this front-end executes a class, it only reads its static shape.
     */
    fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also {
        ClassReader(bytes).accept(it, ClassReader.SKIP_CODE)
    }

    fun read(bytes: ByteArray): KotlinClassFile = read(classNodeOf(bytes))

    fun read(node: ClassNode): KotlinClassFile = KotlinClassFile(node.name, node, readMetadataLenient(node))

    /**
     * The one and only lenient-metadata-read call site in this module; the strict reader is never used here.
     *
     * Returns `null` when the class carries no `@Metadata` annotation at all — a plain Java class, or a
     * stripped/obfuscated one (indistinguishable at this single-class layer). If the lenient read itself
     * throws for one genuinely malformed class, that is caught here and also surfaces as `null` — the
     * caller decides whether a `null` means "Java class" or "malformed" and issues the located per-class
     * refusal.
     */
    fun readMetadataLenient(node: ClassNode): KotlinClassMetadata? = nullable {
        val metadata = node.metadataAnnotation()?.toKotlinMetadata().nn()
        catchToNull {
            KotlinClassMetadata.readLenient(metadata)
        }
    }
}

private fun ClassNode.metadataAnnotation(): AnnotationNode? = visibleAnnotations.orEmpty().firstOrNull {
    it.desc == METADATA_DESC
}

/** The value stored under [key] in this annotation's flat `[key, value, ...]` list, or `null` if absent. */
@Suppress("UNCHECKED_CAST")
fun <T> AnnotationNode.annotationValue(key: String): T? = nullable {
    val vs = values.nn()
    val index = (0..<vs.size / 2).firstOrNull { vs[it * 2] == key }.nn()
    vs[index * 2 + 1] as T?
}

/** Reconstructs a [Metadata] annotation instance from this class's `@kotlin.Metadata` ASM annotation node. */
private fun AnnotationNode.toKotlinMetadata(): Metadata = Metadata(
    kind = annotationValue<Int>("k"),
    metadataVersion = annotationValue<List<Int>>("mv")?.toIntArray(),
    data1 = annotationValue<List<String>>("d1")?.toTypedArray(),
    data2 = annotationValue<List<String>>("d2")?.toTypedArray(),
    extraString = annotationValue<String>("xs"),
    packageName = annotationValue<String>("pn"),
    extraInt = annotationValue<Int>("xi"),
)
