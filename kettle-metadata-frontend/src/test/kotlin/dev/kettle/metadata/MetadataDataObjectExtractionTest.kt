package dev.kettle.metadata

import dev.kettle.model.intermediate.KDeclKind
import kotlin.metadata.ClassKind
import kotlin.metadata.isData
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 31 / DATAOBJ-01 — EXONERATES the extraction front end by measurement. 31-CONTEXT.md § "Frozen
 * boundary this phase" calls a `kettle-metadata-frontend` change "very unlikely"; this test makes that a
 * measured fact rather than an assumption, against the real compiled `dataObjectFixture` jar. The
 * `kotlin-metadata-jvm` reads are GREEN today; the full-module extraction is RED today, and RED for a
 * `kettle-model` reason (`KotlinDecls.kt:404`), not a front-end one.
 */
class MetadataDataObjectExtractionTest {
    private val dataObjectFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataObjectFixture.jar")
                ?: error(
                    "kettle.dataObjectFixture.jar is not set -- see kettle-metadata-frontend/build.gradle.kts " +
                        "(31-01 Task 1 wired this into THIS module's test task too)",
                ),
        )

    /** Reads one entry's raw bytes out of [dataObjectFixtureJar], mirroring [coreEntry]'s own idiom. */
    private fun dataObjectEntry(name: String): ByteArray =
        ZipFile(dataObjectFixtureJar.toFile()).use { zip ->
            val entry = zip.getEntry(name) ?: error("no entry '$name' in $dataObjectFixtureJar")
            zip.getInputStream(entry).use { it.readBytes() }
        }

    @Test
    fun `kotlin-metadata reads a data object's isData and ClassKind`() {
        for (entry in listOf("kettle/dataobj/BareSingleton.class", "kettle/dataobj/Body2\$Mem.class")) {
            val file = MetadataReader.read(dataObjectEntry(entry))
            val metadata =
                file.metadata as? KotlinClassMetadata.Class
                    ?: error("$entry has no KotlinClassMetadata.Class, got ${file.metadata}")
            val kmClass = metadata.kmClass

            assertTrue(kmClass.isData, "expected $entry to read kmClass.isData == true, got ${kmClass.isData}")
            assertEquals(
                ClassKind.OBJECT,
                kmClass.kind,
                "expected $entry to read kmClass.kind == ClassKind.OBJECT, got ${kmClass.kind}",
            )
            // A `data object` has NO copy/componentN by Kotlin's own design (unlike `data class`) --
            // 31-CONTEXT.md § "Scala 3 target shape" -- confirm the metadata itself carries neither.
            val functionNames = kmClass.functions.map { it.name }
            assertTrue(
                functionNames.none { it.startsWith("component") },
                "expected $entry's metadata to carry NO componentN function, got $functionNames",
            )
            assertTrue(
                functionNames.none { it == "copy" },
                "expected $entry's metadata to carry NO copy function, got $functionNames",
            )
        }
    }

    @Test
    fun `the real extraction front end produces a data object KClassDecl`() {
        // RED today: propagates IllegalArgumentException from KotlinDecls.kt:404, thrown deep inside
        // MetadataClassExtractor.extractClass -- deliberately NOT caught or asserted on here. The point of
        // this test is that the failure names the real kettle-model frame, not a front-end one; every
        // assertion below is the POST-31-03 target shape and simply never runs pre-fix.
        val result = MetadataModuleExtractor.extractFrom(dataObjectFixtureJar, listOf(kotlinStdlibJar))

        val topLevel = result.module.files.flatMap { it.classes }
        val bareSingleton = topLevel.single { it.simpleName == "BareSingleton" }
        val dot = topLevel.single { it.simpleName == "Dot" }
        val body2 = topLevel.single { it.simpleName == "Body2" }
        val mem = body2.nested.single { it.simpleName == "Mem" }
        val str = body2.nested.single { it.simpleName == "Str" }

        for (decl in listOf(bareSingleton, dot, mem, str)) {
            assertTrue(decl.isData, "expected ${decl.simpleName}.isData == true")
            assertEquals(KDeclKind.OBJECT, decl.kind, "expected ${decl.simpleName}.kind == KDeclKind.OBJECT")
        }
    }
}
