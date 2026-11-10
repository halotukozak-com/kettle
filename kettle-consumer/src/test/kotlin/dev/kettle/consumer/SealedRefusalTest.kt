package dev.kettle.consumer

import dev.kettle.mapper.mapped
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.NES
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * A cross-class refuse-to-seal negative control: two already-shipped, unchanged mechanisms --
 * `MetadataClassExtractor.toKSealedSubclass`'s "skip with warning, never abort" degrade and
 * `KotlinToScala3Mapper.sealedChildMappingFailureReason`'s downstream lookup miss -- compose for free into
 * a located `SEALED_HIERARCHY_NOT_EMITTABLE` refusal when a sealed subclass's own `.class` entry is
 * genuinely MISSING from the jar. This test adds ZERO production code; it only proves the composition
 * already works, and records which direction, if any, the refusal cascades up the two-level
 * `Shape`/`Polygon` hierarchy.
 *
 * Deliberately lives in `kettle-consumer`, not `kettle-metadata-frontend/src/test`: it drives BOTH the
 * front end and `kettle-mapper` directly, and `checkFrontendPurity` forbids `kettle-metadata-frontend` from
 * depending on `kettle-mapper`.
 */
class SealedRefusalTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private val omittedEntry = "kettle/dataenum/Square.class"

    /**
     * A fresh COPY of [dataEnumSealedFixtureJar] with exactly [omit] missing -- every other entry copied
     * byte-for-byte. The ORIGINAL fixture jar handed to this method is never opened for writing and is
     * never mutated.
     */
    private fun mutilatedJar(out: Path, omit: String): Path {
        val survivingEntries = ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
            zip
                .files()
                .filterNot { it.name == omit }
                .associate { entry -> entry.name to zip.getBytes(entry.name)!! }
        }
        Files.createDirectories(out.parent)
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in survivingEntries.keys.sorted()) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                zos.write(survivingEntries.getValue(name))
                zos.closeEntry()
            }
        }
        return out
    }

    @Test
    fun `a missing sealed subclass jar entry is skipped with a located diagnostic, module still extracts fully`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val result = MetadataModuleExtractor.extractFrom(mutilated, [kotlinStdlibJar])

        // A genuinely missing `.class` entry is reported TWICE for the same root cause -- once by
        // `toKSealedSubclass`'s own explicit `diagnostics.skip(..., "unresolved sealed subclass on the
        // classpath", ...)`, and once more when that same call immediately builds the subclass's own
        // `KTypeRef` via `MetadataTypeMapper.classifierRef`, which independently re-resolves the identical
        // missing classifier and reports its own generic "unresolved classifier on the classpath". Both
        // diagnostics name Square, both are non-fatal, and this is recorded verbatim here rather than
        // papered over with a front-end change (not a dangling-@Child bug -- see the tests below).
        val squareDiagnostics = result.diagnostics.filter { "Square" in it.subject }
        assertEquals(
            2,
            squareDiagnostics.size,
            "expected exactly two diagnostics naming Square (measured double-report, see comment), got: ${result.diagnostics}",
        )
        val reasons = squareDiagnostics.map { it.reason }.toSet()
        reasons.shouldExist { "unresolved sealed subclass" in it }
        withClue("measured double-report") { reasons.shouldExist { "unresolved classifier" in it } }

        // Skip-with-warning, never abort: every OTHER class in the fixture still extracts.
        val extractedSimpleNames = result.module.files
            .flatMap { it.classes }
            .map { it.simpleName }
            .toSet()
        val expectedSurvivors = ["Money", "Palette", "Suit", "Shape", "Circle", "Polygon", "Triangle"].map {
            NES(it)
        }
        extractedSimpleNames shouldContainAll expectedSurvivors
        withClue("Square's own top-level declaration must be absent -- its .class entry was never in the jar at all") {
            extractedSimpleNames shouldNotContain NES("Square")
        }
    }

    @Test
    fun `the mapper refuses to seal Polygon with a located SEALED_HIERARCHY_NOT_EMITTABLE diagnostic`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val module = MetadataModuleExtractor.extractFrom(mutilated, [kotlinStdlibJar]).module
        val mapped = module.mapped()

        val sealedRefusals = mapped.unsupported.filter {
            it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        }
        assertEquals(
            1,
            sealedRefusals.size,
            "expected exactly one SEALED_HIERARCHY_NOT_EMITTABLE refusal, got: ${mapped.unsupported}",
        )
        val refusal = sealedRefusals.single()
        withClue("expected the refusal to name Polygon (the hierarchy level that lost a child)") {
            refusal.declarationName.toString() shouldContain "Polygon"
        }

        val rendered = refusal.render()
        rendered.shouldNotBeBlank()
        println("[SealedRefusalTest] UnsupportedFeature.render() for the missing-Square control: $rendered")
    }

    @Test
    fun `no dangling Child -- Polygon is emitted unsealed and no mapped unit references Square`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val module = MetadataModuleExtractor.extractFrom(mutilated, [kotlinStdlibJar]).module
        val mapped = module.mapped()

        val polygonUnit =
            withClue("expected a mapped unit for Polygon, got units: ${mapped.units.map { it.unit.rootName }}") {
                mapped.units.singleOrNull { it.unit.classDef?.simpleName == NES("Polygon") }.shouldNotBeNull()
            }
        val polygonClassDef = polygonUnit.unit.classDef!!
        withClue(
            "expected Polygon to be emitted UNSEALED (emitSealed = decl.isSealed && sealedReason == null) " +
                "rather than carry a dangling @Child",
        ) {
            polygonClassDef.isSealed.shouldBeFalse()
        }
        withClue(
            "expected zero annotations on an unsealed Polygon -- no dangling @Child pointing at the missing Square",
        ) {
            polygonClassDef.annotations.shouldBeEmpty()
        }

        withClue("no mapped unit may reference the missing Square -- it was never extracted into the module at all") {
            mapped.units
                .filter {
                    it.unit.rootName == NES("Square") ||
                        it.unit.classDef?.simpleName == NES("Square")
                }.shouldBeEmpty()
        }
    }

    /**
     * Level-1 control: does the refusal cascade from `Polygon` up to `Shape`? No:
     * `SealedHierarchySynthesis.unrepresentableReason`'s `childMappingFailureReason` check, called from
     * `Shape`'s own mapping with `Polygon` as the subclass under test, looks `Polygon` up in
     * `topLevelDeclsByFullName` (it IS present -- only `Polygon`'s OWN child `Square` is missing, `Polygon`
     * itself still fully extracted) and finds it public with fully representable supertypes/ctor params, so
     * it returns `null` -- unrelated to whether `Polygon` itself lost ITS OWN sealed status. `Shape` stays
     * sealed; only `Polygon` (the level that directly lost a child) is demoted to unsealed.
     */
    @Test
    fun `the refusal does not cascade -- Shape stays sealed even though its child Polygon does not`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val module = MetadataModuleExtractor.extractFrom(mutilated, [kotlinStdlibJar]).module
        val mapped = module.mapped()

        val shapeUnit =
            withClue("expected a mapped unit for Shape, got units: ${mapped.units.map { it.unit.rootName }}") {
                mapped.units.singleOrNull { it.unit.classDef?.simpleName == NES("Shape") }.shouldNotBeNull()
            }
        val shapeClassDef = shapeUnit.unit.classDef!!

        val shapeRefusal = mapped.unsupported.any { "Shape" in it.declarationName.toString() }
        withClue("measured: Shape itself is not named in any refusal") { shapeRefusal.shouldBeFalse() }
        withClue(
            "measured: the refusal does NOT cascade up a two-level hierarchy -- Shape (level 1) stays sealed " +
                "even though Polygon (level 2, its direct child) is demoted to unsealed",
        ) {
            shapeClassDef.isSealed.shouldBeTrue()
        }
        println(
            "[SealedRefusalTest] measured cascade behavior: Shape.isSealed=${shapeClassDef.isSealed} " +
                "(refusal does NOT cascade from Polygon up to Shape)",
        )
    }

    /**
     * The real, production `DerivedJarAssembler`'s own behavior on this input, recorded rather than
     * designed around: a production caller over an arbitrary published jar must surface, never abort on, a
     * non-fatal mapper refusal the mapper itself already tolerates and continues past. So `assemble()` does
     * NOT throw here: it succeeds, and the refusal is surfaced via `DerivedJar.mapperUnsupported`, the same
     * "skip with warning, never abort" channel exercised elsewhere for `Palette.GREEN`. This is NOT a
     * dangling-`@Child` leak (the previous test already proves `Polygon` is emitted unsealed) -- it is an
     * expected, recorded fact, not a blocking finding.
     */
    @Test
    fun `the real assembler surfaces the refusal via mapperUnsupported without aborting the whole assembly`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val result = DerivedJarAssembler.assemble(
            plainJar = mutilated,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )

        val sealedRefusals = result.mapperUnsupported.filter {
            it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        }
        assertEquals(
            1,
            sealedRefusals.size,
            "expected the assembler to surface exactly one SEALED_HIERARCHY_NOT_EMITTABLE refusal via " +
                "mapperUnsupported, got: ${result.mapperUnsupported}",
        )
        sealedRefusals
            .single()
            .declarationName
            .toString() shouldContain "Polygon"
        withClue("expected assembly to succeed (never abort) and produce a derived jar") { result.jar.shouldExist() }
        println(
            "[SealedRefusalTest] measured: DerivedJarAssembler.assemble() does NOT throw on this input -- " +
                "it surfaces the refusal via mapperUnsupported=${result.mapperUnsupported} and still produces a jar",
        )
    }
}
