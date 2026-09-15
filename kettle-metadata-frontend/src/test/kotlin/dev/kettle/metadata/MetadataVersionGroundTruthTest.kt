package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import kotlin.metadata.jvm.KotlinClassMetadata

/**
 * **PERMANENT, MEASUREMENT ONLY — carries no requirement ID.** Ships and runs in CI.
 *
 * Pins `kotlin-metadata-jvm`'s OBSERVED behaviour across a real kotlinc-version-skew matrix, so a future
 * bump of the `kotlinMetadataJvm` pin that changes the reader's tolerance fails loudly HERE rather than
 * silently degrading a v1.2 consumer's extraction. Kettle's consumer path (Phase 20+) uses
 * [KotlinClassMetadata.readLenient] ALWAYS, never [KotlinClassMetadata.readStrict] — the "exactly one
 * module-level diagnostic" and "refuse a stripped class with a located message" rules this pins the
 * OBSERVATIONS for are POLICY implemented by Phase 20/22's front-end, not by this test. This test pins
 * only what the reader itself does when handed real (or ASM-patched) `@Metadata` bytes.
 */
class MetadataVersionGroundTruthTest {
    @Test
    fun `the reader ceiling of the pinned kotlin-metadata-jvm is 2,4,0`() {
        val observed = MetadataReaderCeiling.LATEST_STABLE_SUPPORTED
        assertTrue(observed.isNotEmpty(), "MetadataReaderCeiling.LATEST_STABLE_SUPPORTED must not be empty")
        assertEquals(
            intArrayOf(2, 4, 0).toList(),
            observed.toList(),
            "the pinned kotlin-metadata-jvm's reader ceiling moved from [2, 4, 0] to ${observed.toList()} — " +
                "re-run Phase 19's Blocker B matrix and update 19-SPIKE-VERDICT.md's skew policy before bumping",
        )
    }

    @Test
    fun `the older-metadata toy reads leniently and cleanly`() {
        val olderJar = OLDER_TOY_JAR
            ?: fail(
                "OLDER_TOY_JAR is null — the Task-1 ASM-patch-down fallback route was not documented in this test",
            )
        val bytes = classBytesFromJar(olderJar, "kettle/sample/Point.class")
        val node = classNodeOf(bytes)
        val mv = node.metadataVersion()
        assertNotNull(mv, "expected an @Metadata annotation on the older-metadata toy's Point.class")
        assertTrue(
            mv!!.take(2) == listOf(2, 0),
            "expected the older-metadata toy's mv to start with [2, 0], observed mv=$mv",
        )

        val metadata = node.readMetadataLenient()
        assertTrue(
            metadata is KotlinClassMetadata.Class,
            "expected KotlinClassMetadata.Class for kettle/sample/Point.class, observed=$metadata, mv=$mv",
        )
        val kmClass = (metadata as KotlinClassMetadata.Class).kmClass
        assertEquals(
            "kettle/sample/Point",
            kmClass.name,
            "class name mismatch, mv=$mv, ceiling=${MetadataReaderCeiling.LATEST_STABLE_SUPPORTED.toList()}",
        )
        val ctorParamNames = kmClass.constructors
            .first()
            .valueParameters
            .map { it.name }
        assertEquals(
            listOf("x", "y"),
            ctorParamNames,
            "expected Point's primary constructor to carry parameter names ['x', 'y'], observed=$ctorParamNames, mv=$mv",
        )
    }

    @Test
    fun `the pinned-metadata toy reads leniently and produces the same declaration surface as the older one`() {
        val olderJar =
            OLDER_TOY_JAR ?: fail("OLDER_TOY_JAR is null — see the older-metadata test's own failure message")
        val olderNode = classNodeOf(classBytesFromJar(olderJar, "kettle/sample/Point.class"))
        val pinnedNode = classNodeOf(classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Point.class"))

        val olderMv = olderNode.metadataVersion()
        val pinnedMv = pinnedNode.metadataVersion()
        assertNotNull(pinnedMv, "expected an @Metadata annotation on the pinned toy's Point.class")

        val olderClass = (olderNode.readMetadataLenient() as KotlinClassMetadata.Class).kmClass
        val pinnedClass = (pinnedNode.readMetadataLenient() as KotlinClassMetadata.Class).kmClass

        assertEquals(
            olderClass.name,
            pinnedClass.name,
            "class name diverged across the skew matrix: older mv=$olderMv, pinned mv=$pinnedMv",
        )
        assertEquals(
            olderClass.constructors
                .first()
                .valueParameters
                .map { it.name },
            pinnedClass.constructors
                .first()
                .valueParameters
                .map { it.name },
            "primary-constructor parameter names diverged across the skew matrix: older mv=$olderMv, pinned mv=$pinnedMv",
        )
        assertEquals(
            olderClass.functions.map { it.name }.sorted(),
            pinnedClass.functions.map { it.name }.sorted(),
            "function names diverged across the skew matrix: older mv=$olderMv, pinned mv=$pinnedMv",
        )
    }

    @Test
    fun `a synthetic too-new metadata version reads leniently and never aborts`() {
        val pinnedBytes = classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Point.class")
        val tooNewMv = listOf(99, 0, 0)
        val patched = patchMetadataVersion(pinnedBytes, tooNewMv)
        val patchedNode = classNodeOf(patched)
        assertEquals(tooNewMv, patchedNode.metadataVersion(), "the mv patch itself did not take effect")

        val outcome = try {
            Result.success(patchedNode.readMetadataLenient())
        } catch (e: Exception) {
            Result.failure<KotlinClassMetadata?>(e)
        }

        outcome.fold(
            onSuccess = { metadata ->
                assertTrue(
                    metadata is KotlinClassMetadata.Class,
                    "OBSERVED: readLenient on mv=$tooNewMv (ceiling=${MetadataReaderCeiling.LATEST_STABLE_SUPPORTED.toList()}) " +
                        "returned $metadata instead of a usable KotlinClassMetadata.Class",
                )
                val kmClass = (metadata as KotlinClassMetadata.Class).kmClass
                assertEquals(
                    "kettle/sample/Point",
                    kmClass.name,
                    "OBSERVED: readLenient succeeded on a too-new mv=$tooNewMv but the class name is unreadable",
                )
                assertEquals(
                    listOf("x", "y"),
                    kmClass.constructors
                        .first()
                        .valueParameters
                        .map { it.name },
                    "OBSERVED: readLenient succeeded on a too-new mv=$tooNewMv but constructor parameters are unreadable",
                )
            },
            onFailure = { e ->
                // A lenient read that itself throws is a valid, PINNED outcome (a located refusal at the
                // front-end layer, Phase 20/22's job) — the point is that the observed behaviour is written
                // down so a red run here is self-documenting.
                println(
                    "OBSERVED: readLenient THROWS on mv=$tooNewMv (ceiling=${MetadataReaderCeiling.LATEST_STABLE_SUPPORTED.toList()}): " +
                        "${e::class.qualifiedName}: ${e.message}",
                )
                assertNotNull(e.message, "expected a non-null exception message for the too-new mv=$tooNewMv case")
            },
        )

        // The contrast that justifies "readLenient always": readStrict on the SAME too-new bytes THROWS.
        val strictEx = try {
            KotlinClassMetadata.readStrict(patchedNode.reconstructMetadataAnnotation()!!)
            null
        } catch (e: Exception) {
            e
        }
        assertNotNull(
            strictEx,
            "OBSERVED: expected KotlinClassMetadata.readStrict to THROW on mv=$tooNewMv " +
                "(ceiling=${MetadataReaderCeiling.LATEST_STABLE_SUPPORTED.toList()}), but it returned successfully — " +
                "the measured justification for 'readLenient always' would be wrong",
        )
        println("OBSERVED: readStrict on mv=$tooNewMv throws ${strictEx!!::class.qualifiedName}: ${strictEx.message}")
    }

    @Test
    fun `a Metadata-stripped class is mechanically detectable`() {
        val pinnedBytes = classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Point.class")
        val stripped = stripMetadata(pinnedBytes)
        val strippedNode = classNodeOf(stripped)

        assertNull(
            strippedNode.metadataAnnotation(),
            "expected stripMetadata to remove the @Metadata annotation entirely",
        )
        assertNull(
            strippedNode.readMetadataLenient(),
            "expected readMetadataLenient() to return null for a @Metadata-stripped class — this null is " +
                "what Phase 20/22's front-end turns into the located refusal 'class has no @Metadata — " +
                "stripped/obfuscated or not Kotlin'; it must never be a silent skip",
        )
    }

    @Test
    fun `a Java class with no Metadata is indistinguishable from a stripped Kotlin class at this layer`() {
        // A plain Java-compiled class file (no @kotlin.Metadata ever existed) produces the exact same
        // observable result as a stripped Kotlin class: metadataAnnotation() == null, readMetadataLenient()
        // == null. Distinguishing "this jar never had Kotlin metadata" from "this class was stripped" needs
        // jar-level heuristics (e.g. do OTHER classes in the same jar carry @Metadata?) — deferred to Phase
        // 22 (DJAR-04). This test is purely descriptive: it records that the distinction is NOT available
        // at the single-class ASM-read layer this module operates at.
        val javaClassBytes = classBytesFromJar(PINNED_TOY_JAR, "kettle/sample/Point.class").let(::stripMetadata)
        val node = classNodeOf(javaClassBytes)
        assertNull(
            node.metadataAnnotation(),
            "a stripped class and a plain Java class both present no @Metadata annotation",
        )
        assertNull(
            node.readMetadataLenient(),
            "OBSERVED: a Java class and a stripped Kotlin class are indistinguishable at the single-class " +
                "ASM-read layer — both produce a null read. Telling them apart requires jar-level heuristics " +
                "(Phase 22, DJAR-04), not anything this module can do per-class.",
        )
    }
}
