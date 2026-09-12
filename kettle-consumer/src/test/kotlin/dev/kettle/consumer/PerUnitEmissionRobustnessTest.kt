package dev.kettle.consumer

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * ROBUST-01's regression proof, driven over the REAL `DerivedJarAssembler.assemble(...)` entry point (never
 * the private `assembleFromModule`) against a real, in-process-compiled fixture jar carrying three good units
 * and one intended-to-be-throwing unit.
 *
 * STALENESS MARKER — READ BEFORE "FIXING" THIS TEST:
 * This fixture's intended-to-be-throwing unit is `LensInjector`, whose intended trigger is the still-open
 * LENS-01 bug (a method type parameter whose bound references an enclosing class type parameter --
 * `requireNotNull(owner)` at Scala3TreePickler.typeRef).
 *
 * BLOCKER (36-01 Task 2, measured 2026-09-12): AS WRITTEN, this fixture does NOT reach that throw site.
 * `kettle-mapper`'s `KotlinToScala3Mapper` (`KotlinToScala3Mapper.kt:1620-1644`, added Phase 31 per
 * PROJECT.md's 2026-09-09 decision) already REFUSES a method/constructor type parameter whose bound
 * references an enclosing class type parameter -- `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND` --
 * BEFORE the member ever reaches `Scala3TastyEmitter().writeTo(...)`. Four fixture shapes were measured
 * against the REAL pipeline (see `.planning/phases/36-per-unit-derivation-robustness/evidence/
 * 36-01-red-before-fix.txt` for verbatim output of all four): a plain `inject` member, an `operator invoke`
 * member, `operator invoke` + a `BiDiLens`-shaped companion, and 36-RESEARCH.md's own literal recommended
 * `invoke(extract: (IN) -> R): R` shape. ALL FOUR are refused at the mapper layer (confirmed via a
 * `result.mapperUnsupported` diagnostic read), so `LensInjector`'s class-level unit still maps and emits
 * cleanly minus the refused method -- `assemble(...)` returns 0 skips, not 1, and never throws.
 *
 * LENS-01 is therefore structurally INVISIBLE to `DerivedJarAssembler`'s emission-time catch site TODAY,
 * exactly like the A1 tag-confusion family already was for a different reason. This is a SCOPE decision (a
 * synthetic fault-injection seam, per CONTEXT.md's own sanctioned fallback, or a different still-open
 * emission-time-throwing construct) -- NOT an executor decision. The four `@Test` methods below are left in
 * their RED state (all fail) pending that decision; do NOT proceed to a Task 3 GREEN fix on top of this
 * unproven fixture.
 */
class PerUnitEmissionRobustnessTest {
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private val fixtureSource =
        """
        package kettle.robustness

        class GoodOne(val x: Int) { fun describe(): String = "GoodOne(" + x + ")" }

        class GoodTwo(val y: String) { fun describe(): String = "GoodTwo(" + y + ")" }

        class GoodThree(val z: Boolean) { fun describe(): String = "GoodThree(" + z + ")" }

        // The intended-to-be-throwing unit: a METHOD type parameter `R` whose bound references the
        // ENCLOSING class type parameter `OUT`. This is 36-RESEARCH.md's own literal recommended minimized
        // shape for org.http4k.lens.LensInjector -- the still-open LENS-01 root cause, WHICH THIS CLASS'S
        // KDOC BLOCKER NOTE ABOVE EXPLAINS DOES NOT ACTUALLY REACH THE EMITTER TODAY (kettle-mapper's own
        // Phase 31 refuse intercepts it first). Kept as-is, unresolved, pending the re-chosen-trigger scope
        // decision -- do not "fix" this shape without also re-reading the blocker note above.
        class LensInjector<IN, OUT> {
            fun <R : OUT> invoke(extract: (IN) -> R): R = TODO()
        }
        """.trimIndent()

    private fun compileFixtureJar(tmp: Path): Path {
        val compilation =
            KotlinCompilation().apply {
                sources = listOf(SourceFile.kotlin("RobustnessFixture.kt", fixtureSource))
                compilerPluginRegistrars = emptyList()
                inheritClassPath = true
                messageOutputStream = ByteArrayOutputStream()
                workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
                jvmTarget = "21"
            }
        val result = compilation.compile()
        check(result.exitCode == KotlinCompilation.ExitCode.OK) {
            "robustness fixture did not compile: ${result.messages}"
        }
        val classesDir = result.outputDirectory.toPath()
        val out = tmp.resolve("robustness-fixture.jar")
        val names =
            Files.walk(classesDir).use { s ->
                s.filter { Files.isRegularFile(it) }
                    .map { classesDir.relativize(it).toString().replace('\\', '/') }
                    .sorted()
                    .toList()
            }
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in names) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                Files.copy(classesDir.resolve(name), zos)
                zos.closeEntry()
            }
        }
        return out
    }

    private fun entryNames(jar: Path): Set<String> =
        ZipFile(jar.toFile()).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toSet()
        }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar =
        DerivedJarAssembler.assemble(
            plainJar = compileFixtureJar(tmp),
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("derived.jar"),
        )

    @Test
    fun `the in-process fixture jar compiles and carries all four units`(
        @TempDir tmp: Path,
    ) {
        val names = entryNames(compileFixtureJar(tmp))
        assertTrue(names.contains("kettle/robustness/GoodOne.class"), "missing GoodOne.class: $names")
        assertTrue(names.contains("kettle/robustness/GoodTwo.class"), "missing GoodTwo.class: $names")
        assertTrue(names.contains("kettle/robustness/GoodThree.class"), "missing GoodThree.class: $names")
        assertTrue(names.contains("kettle/robustness/LensInjector.class"), "missing LensInjector.class: $names")
        assertTrue(
            names.any { it.startsWith("META-INF/") && it.endsWith(".kotlin_module") },
            "missing a META-INF/*.kotlin_module entry: $names",
        )
    }

    // BLOCKED (see class KDoc): the fixture below does not currently reach the emission-time throw --
    // this test is left RED pending a re-chosen trigger shape (36-02+ scope decision).
    @Test
    fun `a throwing unit is recorded as a located skip instead of aborting the whole jar`(
        @TempDir tmp: Path,
    ) {
        val result = derive(tmp) // if this THROWS, ROBUST-01 is not implemented -- that is the RED signal
        assertTrue(Files.exists(result.jar), "expected assembly to complete and produce a derived jar at ${result.jar}")
        assertEquals(1, result.skipped.size, "expected exactly one located skip, got: ${result.skipped}")
    }

    // BLOCKED (see class KDoc): left RED pending a re-chosen trigger shape.
    @Test
    fun `the other units still derive into the completed jar despite the throwing unit`(
        @TempDir tmp: Path,
    ) {
        val result = derive(tmp)
        val out = entryNames(result.jar)
        assertTrue(out.contains("kettle/robustness/GoodOne.tasty"), "GoodOne lost its .tasty: $out")
        assertTrue(out.contains("kettle/robustness/GoodTwo.tasty"), "GoodTwo lost its .tasty: $out")
        assertTrue(out.contains("kettle/robustness/GoodThree.tasty"), "GoodThree lost its .tasty: $out")
        assertFalse(out.contains("kettle/robustness/LensInjector.tasty"), "the skipped unit must not have emitted a .tasty")
        assertTrue(out.contains("kettle/robustness/GoodOne.class"), "derived jar dropped an input .class entry")
        assertTrue(out.contains("kettle/robustness/LensInjector.class"), "the skipped unit's ORIGINAL .class must still ship")
    }

    // BLOCKED (see class KDoc): left RED pending a re-chosen trigger shape.
    @Test
    fun `the emission-failure skip message names the unit and the causing exception`(
        @TempDir tmp: Path,
    ) {
        val skip = derive(tmp).skipped.single()
        assertTrue(skip.startsWith("kettle: "), "skip message must match RuntimeBackingPass's 'kettle: ' convention: $skip")
        assertTrue(skip.contains("kettle.robustness.LensInjector"), "skip message must NAME the failed unit: $skip")
        assertTrue(skip.contains("IllegalArgumentException"), "skip message must name the causing exception type: $skip")
    }
}
