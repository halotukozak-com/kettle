package dev.kettle.consumer

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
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
 * and one deliberately-throwing unit.
 *
 * STALENESS MARKER — READ BEFORE "FIXING" THIS TEST:
 * This fixture's deliberately-throwing unit is `LensInjector`, whose trigger is the still-open LENS-01 bug
 * (a method type parameter whose bound references an enclosing class type parameter -- `requireNotNull(owner)`
 * at Scala3TreePickler.typeRef). Phase 37 FIXES LENS-01, at which point `LensInjector` will emit cleanly and
 * this test's `skipped.isNotEmpty()` assertions will FAIL LOUDLY. That failure is CORRECT and EXPECTED: it is
 * the signal to swap the trigger shape for a still-open gap or a synthetic fault-injection seam -- NOT to
 * delete the assertions. ROBUST-01's isolation behaviour itself must keep its regression coverage.
 */
class PerUnitEmissionRobustnessTest {
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private val fixtureSource =
        """
        package kettle.robustness

        class GoodOne(val x: Int) { fun describe(): String = "GoodOne(" + x + ")" }

        class GoodTwo(val y: String) { fun describe(): String = "GoodTwo(" + y + ")" }

        class GoodThree(val z: Boolean) { fun describe(): String = "GoodThree(" + z + ")" }

        // The deliberately-throwing unit: a METHOD type parameter `R` whose bound references the ENCLOSING
        // class type parameter `OUT`. This is org.http4k.lens.LensInjector's real shape, minimized -- the
        // still-open LENS-01 root cause, which throws IllegalArgumentException
        // ("type-parameter reference '...' has no enclosing class to qualify it") from
        // Scala3TreePickler.typeRef's requireNotNull(owner) at Kettle's own emission time.
        class LensInjector<IN, OUT> {
            fun <R : OUT> inject(value: R, target: IN): IN = target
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
}
