package dev.kettle.metadata

import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.util.Name
import dev.kettle.util.asInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.metadata.ClassKind
import kotlin.metadata.isData
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind

/**
 * EXONERATES the extraction front end by measurement: a `kettle-metadata-frontend` change was thought
 * "very unlikely" to be needed for `data object` support, and this test makes that a measured fact rather
 * than an assumption, against the real compiled `dataObjectFixture` jar. The `kotlin-metadata-jvm` reads
 * were GREEN before the `data object` gap was fixed; the full-module extraction was RED, and RED for a
 * `kettle-model` reason, not a front-end one. Both are green now that the gap is fixed.
 */
class MetadataDataObjectExtractionTest {
    private val dataObjectFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataObjectFixture.jar")
            ?: error(
                "kettle.dataObjectFixture.jar is not set -- see kettle-metadata-frontend/build.gradle.kts",
            ),
    )

    /** Reads one entry's raw bytes out of [dataObjectFixtureJar], mirroring [coreEntry]'s own idiom. */
    private fun dataObjectEntry(name: String): ByteArray = ZipFile(dataObjectFixtureJar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: error("no entry '$name' in $dataObjectFixtureJar")
        zip.getInputStream(entry).use { it.readBytes() }
    }

    @Test
    fun `kotlin-metadata reads a data object's isData and ClassKind`() {
        for (entry in listOf("kettle/dataobj/BareSingleton.class", "kettle/dataobj/Body2\$Mem.class")) {
            val file = MetadataReader.read(dataObjectEntry(entry))
            val metadata = file.metadata.asInstanceOf<KotlinClassMetadata.Class>()
                ?: error("$entry has no KotlinClassMetadata.Class, got ${file.metadata}")
            val kmClass = metadata.kmClass

            assertTrue(kmClass.isData, "expected $entry to read kmClass.isData == true, got ${kmClass.isData}")
            assertEquals(
                ClassKind.OBJECT,
                kmClass.kind,
                "expected $entry to read kmClass.kind == ClassKind.OBJECT, got ${kmClass.kind}",
            )
            // A `data object` has NO copy/componentN by Kotlin's own design (unlike `data class`) --
            // confirm the metadata itself carries neither.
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
        val result = MetadataModuleExtractor.extractFrom(dataObjectFixtureJar, [kotlinStdlibJar])

        val topLevel = result.module.files.flatMap { it.classes }
        val bareSingleton = topLevel.single { it.simpleName == Name("BareSingleton") }
        val dot = topLevel.single { it.simpleName == Name("Dot") }
        val body2 = topLevel.single { it.simpleName == Name("Body2") }
        val mem = body2.nested.single { it.simpleName == Name("Mem") }
        val str = body2.nested.single { it.simpleName == Name("Str") }

        for (decl in [bareSingleton, dot, mem, str]) {
            assertTrue(decl.isData, "expected ${decl.simpleName}.isData == true")
            assertEquals(KDeclKind.OBJECT, decl.kind, "expected ${decl.simpleName}.kind == KDeclKind.OBJECT")
        }
    }
}
