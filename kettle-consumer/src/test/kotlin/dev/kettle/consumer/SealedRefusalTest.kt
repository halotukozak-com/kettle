package dev.kettle.consumer

import dev.kettle.mapper.KotlinToScala3Mapper
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.UnsupportedConstruct
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * Criterion 3's cross-class refuse-to-seal negative control, per `21-RESEARCH.md`'s Pattern 3: two
 * ALREADY-SHIPPED, unchanged mechanisms -- `MetadataClassExtractor.toKSealedSubclass`'s "skip with warning,
 * never abort" degrade and `KotlinToScala3Mapper.sealedChildMappingFailureReason`'s downstream lookup miss
 * -- compose for free into a located `SEALED_HIERARCHY_NOT_EMITTABLE` refusal when a sealed subclass's own
 * `.class` entry is genuinely MISSING from the jar. This test adds ZERO production code; it only proves the
 * composition already works, and records exactly what it measures (including which direction, if any, the
 * refusal cascades up the two-level `Shape`/`Polygon` hierarchy).
 *
 * Deliberately lives in `kettle-consumer`, not `kettle-metadata-frontend/src/test`: it drives BOTH the
 * front end and `kettle-mapper` directly, and `checkFrontendPurity` forbids `kettle-metadata-frontend` from
 * depending on `kettle-mapper`.
 */
class SealedRefusalTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private val omittedEntry = "kettle/dataenum/Square.class"

    /**
     * A fresh COPY of [dataEnumSealedFixtureJar] with exactly [omit] missing -- every other entry copied
     * byte-for-byte. The ORIGINAL fixture jar handed to this method is never opened for writing and is
     * never mutated.
     */
    private fun mutilatedJar(out: Path, omit: String): Path {
        val survivingEntries =
            ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .filterNot { it.isDirectory }
                    .filterNot { it.name == omit }
                    .associate { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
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
        val result = MetadataModuleExtractor.extractFrom(mutilated, listOf(kotlinStdlibJar))

        // MEASURED (not the plan's original one-diagnostic assumption): a genuinely missing `.class` entry
        // is reported TWICE for the same root cause -- once by `toKSealedSubclass`'s own explicit
        // `diagnostics.skip(..., "unresolved sealed subclass on the classpath", ...)`, and once more when
        // that same call immediately builds the subclass's own `KTypeRef` via
        // `MetadataTypeMapper.classifierRef`, which independently re-resolves the identical missing
        // classifier and reports its own generic "unresolved classifier on the classpath". Both diagnostics
        // name Square, both are non-fatal, and this is recorded verbatim here rather than papered over with
        // a front-end change (out of this plan's "zero production code" scope, and not a dangling-@Child
        // bug -- see the tests below).
        val squareDiagnostics = result.diagnostics.filter { it.subject.contains("Square") }
        assertEquals(
            2,
            squareDiagnostics.size,
            "expected exactly two diagnostics naming Square (measured double-report, see comment), got: ${result.diagnostics}",
        )
        val reasons = squareDiagnostics.map { it.reason }.toSet()
        assertTrue(
            reasons.any { it.contains("unresolved sealed subclass") },
            "expected one diagnostic with the 'unresolved sealed subclass' reason, got: $reasons",
        )
        assertTrue(
            reasons.any { it.contains("unresolved classifier") },
            "expected one diagnostic with the 'unresolved classifier' reason (measured double-report), got: $reasons",
        )

        // Skip-with-warning, never abort: every OTHER class in the fixture still extracts.
        val extractedSimpleNames = result.module.files.flatMap { it.classes }.map { it.simpleName }.toSet()
        val expectedSurvivors = setOf("Money", "Palette", "Suit", "Shape", "Circle", "Polygon", "Triangle")
        assertTrue(
            extractedSimpleNames.containsAll(expectedSurvivors),
            "expected every other class to still extract, got: $extractedSimpleNames",
        )
        assertFalse(
            "Square" in extractedSimpleNames,
            "Square's own top-level declaration must be absent -- its .class entry was never in the jar at all",
        )
    }

    @Test
    fun `the mapper refuses to seal Polygon with a located SEALED_HIERARCHY_NOT_EMITTABLE diagnostic`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val module = MetadataModuleExtractor.extractFrom(mutilated, listOf(kotlinStdlibJar)).module
        val mapped = KotlinToScala3Mapper().map(module)

        val sealedRefusals = mapped.unsupported.filter {
            it.construct ==
                UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        }
        assertEquals(
            1,
            sealedRefusals.size,
            "expected exactly one SEALED_HIERARCHY_NOT_EMITTABLE refusal, got: ${mapped.unsupported}",
        )
        val refusal = sealedRefusals.single()
        assertTrue(
            refusal.declarationName.contains("Polygon"),
            "expected the refusal to name Polygon (the hierarchy level that lost a child), got: ${refusal.declarationName}",
        )

        val rendered = refusal.render()
        assertTrue(rendered.isNotBlank(), "expected a non-empty rendered diagnostic")
        // Recorded verbatim for the SUMMARY, per this plan's own output spec.
        println("[SealedRefusalTest] UnsupportedFeature.render() for the missing-Square control: $rendered")
    }

    @Test
    fun `no dangling Child -- Polygon is emitted unsealed and no mapped unit references Square`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val module = MetadataModuleExtractor.extractFrom(mutilated, listOf(kotlinStdlibJar)).module
        val mapped = KotlinToScala3Mapper().map(module)

        val polygonUnit = mapped.units.singleOrNull { it.unit.classDef?.simpleName == "Polygon" }
        assertTrue(
            polygonUnit != null,
            "expected a mapped unit for Polygon, got units: ${
                mapped.units.map {
                    it.unit.rootName
                }
            }",
        )
        val polygonClassDef = requireNotNull(polygonUnit!!.unit.classDef)
        assertFalse(
            polygonClassDef.isSealed,
            "expected Polygon to be emitted UNSEALED (emitSealed = decl.isSealed && sealedReason == null) rather than carry a dangling @Child",
        )
        assertTrue(
            polygonClassDef.annotations.isEmpty(),
            "expected zero annotations on an unsealed Polygon -- no dangling @Child pointing at the missing Square",
        )

        assertFalse(
            mapped.units.any { it.unit.rootName == "Square" || it.unit.classDef?.simpleName == "Square" },
            "no mapped unit may reference the missing Square -- it was never extracted into the module at all",
        )
    }

    /**
     * Level-1 control: does the refusal cascade from `Polygon` up to `Shape`? MEASURED, not assumed:
     * `SealedHierarchySynthesis.unrepresentableReason`'s `childMappingFailureReason` check, called from
     * `Shape`'s own mapping with `Polygon` as the subclass under test, looks `Polygon` up in
     * `topLevelDeclsByFullName` (it IS present -- only `Polygon`'s OWN child `Square` is missing, `Polygon`
     * itself still fully extracted) and finds it public with fully representable supertypes/ctor params, so
     * it returns `null` -- unrelated to whether `Polygon` itself lost ITS OWN sealed status. The measured
     * result: the refusal does NOT cascade. `Shape` stays sealed; only `Polygon` (the level that directly
     * lost a child) is demoted to unsealed.
     */
    @Test
    fun `the refusal does not cascade -- Shape stays sealed even though its child Polygon does not`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val module = MetadataModuleExtractor.extractFrom(mutilated, listOf(kotlinStdlibJar)).module
        val mapped = KotlinToScala3Mapper().map(module)

        val shapeUnit = mapped.units.singleOrNull { it.unit.classDef?.simpleName == "Shape" }
        assertTrue(
            shapeUnit != null,
            "expected a mapped unit for Shape, got units: ${
                mapped.units.map {
                    it.unit.rootName
                }
            }",
        )
        val shapeClassDef = requireNotNull(shapeUnit!!.unit.classDef)

        val shapeRefusal = mapped.unsupported.any { it.declarationName.contains("Shape") }
        assertFalse(shapeRefusal, "measured: Shape itself is not named in any refusal")
        assertTrue(
            shapeClassDef.isSealed,
            "measured: the refusal does NOT cascade up a two-level hierarchy -- Shape (level 1) stays sealed " +
                "even though Polygon (level 2, its direct child) is demoted to unsealed",
        )
        println(
            "[SealedRefusalTest] measured cascade behavior: Shape.isSealed=${shapeClassDef.isSealed} " +
                "(refusal does NOT cascade from Polygon up to Shape)",
        )
    }

    /**
     * The real, production `DerivedJarAssembler`'s own behavior on this input, RECORDED rather than
     * designed around. **Measured finding, not the plan's original assumption**: 21-03 deliberately removed
     * the throwaway helper's hard `check(mapped.unsupported.isEmpty())` (see `21-03-SUMMARY.md`'s own
     * key-decision) -- a production caller over an arbitrary published jar must surface, never abort on, a
     * non-fatal mapper refusal the mapper itself already tolerates and continues past. So `assemble()` does
     * NOT throw here: it succeeds, and the refusal is surfaced via `DerivedJar.mapperUnsupported`, exactly
     * the same "skip with warning, never abort" channel 21-04 already exercised for `Palette.GREEN`. This is
     * NOT a dangling-`@Child` leak (the previous test already proves `Polygon` is emitted unsealed), so it is
     * recorded here as a measured, expected fact -- not escalated as a blocking finding.
     */
    @Test
    fun `the real assembler surfaces the refusal via mapperUnsupported without aborting the whole assembly`(
        @TempDir tmp: Path,
    ) {
        val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
        val result =
            DerivedJarAssembler.assemble(
                plainJar = mutilated,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("derived.jar"),
            )

        val sealedRefusals =
            result.mapperUnsupported.filter { it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE }
        assertEquals(
            1,
            sealedRefusals.size,
            "expected the assembler to surface exactly one SEALED_HIERARCHY_NOT_EMITTABLE refusal via " +
                "mapperUnsupported, got: ${result.mapperUnsupported}",
        )
        assertTrue(
            sealedRefusals.single().declarationName.contains("Polygon"),
            "expected the surfaced refusal to name Polygon, got: ${sealedRefusals.single().declarationName}",
        )
        assertTrue(
            Files.exists(result.jar),
            "expected assembly to succeed (never abort) and produce a derived jar at ${result.jar}",
        )
        println(
            "[SealedRefusalTest] measured: DerivedJarAssembler.assemble() does NOT throw on this input -- " +
                "it surfaces the refusal via mapperUnsupported=${result.mapperUnsupported} and still produces a jar",
        )
    }
}
