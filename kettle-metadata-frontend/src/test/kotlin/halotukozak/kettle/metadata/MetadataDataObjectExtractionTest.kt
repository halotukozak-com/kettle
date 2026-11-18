package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import java.nio.file.Path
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
        withClue("kettle.dataObjectFixture.jar is not set -- see kettle-metadata-frontend/build.gradle.kts") {
            System.getProperty("kettle.dataObjectFixture.jar").shouldNotBeNull()
        },
    )

    /** Reads one entry's raw bytes out of [dataObjectFixtureJar], mirroring [coreEntry]'s own idiom. */
    private fun dataObjectEntry(name: String): ByteArray = withClue({ "no entry '$name' in $dataObjectFixtureJar" }) {
        ZipFile(dataObjectFixtureJar.toFile()).getBytes(name).shouldNotBeNull()
    }

    @Test
    fun `kotlin-metadata reads a data object's isData and ClassKind`() {
        for (entry in listOf("kettle/dataobj/BareSingleton.class", $$"kettle/dataobj/Body2$Mem.class")) {
            val file = MetadataReader.read(dataObjectEntry(entry))
            val metadata = withClue({ "$entry has no KotlinClassMetadata.Class, got ${file.metadata}" }) {
                (file.metadata as? KotlinClassMetadata.Class).shouldNotBeNull()
            }
            val kmClass = metadata.kmClass

            kmClass.isData.shouldBeTrue()
            withClue("expected $entry to read kmClass.kind == ClassKind.OBJECT, got ${kmClass.kind}") {
                kmClass.kind shouldEqual ClassKind.OBJECT
            }
            // A `data object` has NO copy/componentN by Kotlin's own design (unlike `data class`) --
            // confirm the metadata itself carries neither.
            val functionNames = kmClass.functions.map { it.name }
            withClue("expected $entry's metadata to carry NO componentN function") {
                functionNames.filter { it.startsWith("component") }.shouldBeEmpty()
            }
            withClue("expected $entry's metadata to carry NO copy function") {
                functionNames.filter { it == "copy" }.shouldBeEmpty()
            }
        }
    }

    @Test
    fun `the real extraction front end produces a data object KClassDecl`() {
        val result = MetadataModuleExtractor.extractFrom(dataObjectFixtureJar, [kotlinStdlibJar])

        val topLevel = result.module.files.flatMap { it.classes }
        val bareSingleton = topLevel.single { it.simpleName == NES("BareSingleton") }
        val dot = topLevel.single { it.simpleName == NES("Dot") }
        val body2 = topLevel.single { it.simpleName == NES("Body2") }
        val mem = body2.nested.single { it.simpleName == NES("Mem") }
        val str = body2.nested.single { it.simpleName == NES("Str") }

        listOf(bareSingleton, dot, mem, str).forAll { decl ->
            decl.isData.shouldBeTrue()
            decl.kind shouldEqual KDeclKind.OBJECT
        }
    }
}
