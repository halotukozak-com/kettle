package halotukozak.kettle.metadata

import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

/*
 * Test-scope `@Metadata` plumbing for measuring the raw metadata-reading path.
 *
 * This is NOT the front-end — no `KotlinClassMetadata`-to-intermediate-model mapping lives here. It only
 * extracts, patches, strips and leniently reads the `@Metadata` annotation off a `.class`'s bytes, using
 * the official kotlinlang ASM recipe.
 */

/** Parses [bytes] into an ASM [ClassNode]. Method bodies are skipped — nothing here executes a class. */
fun classNodeOf(bytes: ByteArray): ClassNode = MetadataReader.classNodeOf(bytes)

/** The raw `mv` (metadata-version) array off this class's `@Metadata` annotation, or `null` if absent. */
fun ClassNode.metadataVersion(): List<Int>? = metadataAnnotation()?.value<List<Int>>("mv")

/**
 * Reconstructs a [Metadata] annotation instance from this class's `@kotlin.Metadata` ASM annotation node —
 * the raw material both [readMetadataLenient] and a deliberate `readStrict` contrast test feed to the
 * `kotlin-metadata-jvm` reader. Returns `null` when the class carries no `@Metadata` annotation at all.
 */
fun ClassNode.reconstructMetadataAnnotation(): Metadata? = metadataAnnotation()?.toKotlinMetadata()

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
    val ann = withClue("no @Metadata annotation to patch") { node.metadataAnnotation().shouldNotBeNull() }
    val values = withClue({ "@Metadata annotation on ${node.name} has no values" }) { ann.values.shouldNotBeNull() }
    val mvIndex = withClue({ "@Metadata annotation on ${node.name} has no 'mv' entry" }) {
        (0 until values.size / 2).firstOrNull { values[it * 2] == "mv" }.shouldNotBeNull()
    }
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

/** The pinned toy fixture jar (kotlinc matching Kettle's `kettleKotlinVersion` pin, `@Metadata` `mv` = 2.4.0's). */
val PINNED_TOY_JAR: Path = Path.of(
    withClue("system property kettle.toyFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts") {
        System.getProperty("kettle.toyFixture.jar").shouldNotBeNull()
    },
)

/**
 * The older-metadata toy fixture jar (same toy source, `@Metadata` `mv` = `[2, 0, 0]`, stamped via
 * `-Xmetadata-version=2.0.0` on the SAME pinned kotlinc — `kettle-testkit/build.gradle.kts`'s
 * `toyFixtureOld` source set). `null` only if the Task-1 ASM-patch-down fallback route was taken instead
 * (not the case here — the decisive check confirmed `-Xmetadata-version=2.0.0` stamps `mv` correctly).
 */
val OLDER_TOY_JAR: Path? = System.getProperty("kettle.toyFixtureOld.jar")?.let(Path::of)?.takeIf(Files::exists)

/** The single top-level class in [result] named [simpleName]; fails if there is none or more than one. */
fun classNamed(result: MetadataExtractionResult, simpleName: String) = result.module.files
    .flatMap { it.classes }
    .single { it.simpleName == NES(simpleName) }
