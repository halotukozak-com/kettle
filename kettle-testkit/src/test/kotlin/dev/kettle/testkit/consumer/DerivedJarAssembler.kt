package dev.kettle.testkit.consumer

import dev.kettle.emitter.Scala3TastyEmitter
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.mapper.KotlinToScala3Mapper
import dev.kettle.model.intermediate.KModule
import dev.kettle.testkit.DerivedJarResult
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * **THROWAWAY — NOT the real derived-jar assembler.** Phase 21 (DJAR-01) owns the production class in
 * `kettle-consumer`. This exists only to answer Blocker A: does a jar whose `.class` files carry an
 * externally-added `TASTY` attribute load in real scalac? It writes no new byte-level logic — it composes
 * the shipped `KotlinToScala3Mapper`, `Scala3TastyEmitter` and `TastyAttributionPass`.
 */
object DerivedJarAssembler {
    /**
     * Assembles a derived jar from [plainJar] (a plain-kotlinc jar, never touched) by exploding it into a
     * work directory under [workRoot], emitting [module]'s TASTY into that SAME directory, attributing it
     * with [TastyAttributionPass], and re-jarring the result to [outJar].
     */
    fun assemble(
        plainJar: Path,
        module: KModule,
        workRoot: Path,
        outJar: Path,
    ): DerivedJarResult {
        val (result, _) = assembleReporting(plainJar, module, workRoot, outJar)
        return result
    }

    /** [assemble], but also returns the full [TastyAttributionPass.Report] so structural tests can assert
     *  on [TastyAttributionPass.Report.patched] / [TastyAttributionPass.Report.created]. */
    fun assembleReporting(
        plainJar: Path,
        module: KModule,
        workRoot: Path,
        outJar: Path,
    ): Pair<DerivedJarResult, TastyAttributionPass.Report> {
        // 1. A fresh work dir under workRoot.
        val work = Files.createDirectories(workRoot.resolve("derived-work"))

        // 2. Explode plainJar into work FIRST. COPY-FIRST is mandatory: never point any pass at a
        // resolved artifact's own directory (it would corrupt the shared Gradle/Coursier cache).
        ZipFile(plainJar.toFile()).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.forEach { entry ->
                val target = work.resolve(entry.name)
                Files.createDirectories(target.parent)
                zip.getInputStream(entry).use { input ->
                    Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING)
                }
            }
        }

        // 3. Map the hand-built KModule to the emitter's Scala3SourceUnit model.
        val mapped = KotlinToScala3Mapper().map(module)
        check(mapped.unsupported.isEmpty()) { mapped.diagnostics.joinToString("\n") }

        // 4. Emit each unit's .tasty (+ carrier class files, + .kettle-backing sidecars) into the SAME
        // work dir the exploded jar lives in.
        for (unit in mapped.units) {
            Scala3TastyEmitter().writeTo(
                unit.unit,
                work,
                createRootClassFile = unit.kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.unit.classPath)),
            )
        }

        // 5. Pitfall-1 guard: the emitter must have written at least one runtime-backing sidecar, or
        // RuntimeBackingPass would silently no-op.
        check(
            Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
        ) { "emitter wrote no runtime-backing sidecar into $work — RuntimeBackingPass would silently no-op" }

        // 6. The unchanged attribution pass. Runs RuntimeBackingPass.run(work) first, then attributes
        // every .tasty's sibling .class with the TASTY/Scala attributes.
        val report = TastyAttributionPass.run(work)

        // 7. Re-jar work into outJar deterministically.
        writeJarDeterministically(work, outJar)

        return DerivedJarResult(outJar, report.runtimeBacking.skipped) to report
    }

    private fun writeJarDeterministically(
        work: Path,
        outJar: Path,
    ) {
        Files.createDirectories(outJar.parent)
        val entries =
            Files.walk(work).use { stream ->
                stream
                    .filter { Files.isRegularFile(it) }
                    .map { work.relativize(it).toString().replace('\\', '/') }
                    .sorted()
                    .toList()
            }
        ZipOutputStream(BufferedOutputStream(outJar.outputStream())).use { zos ->
            for (name in entries) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                Files.copy(work.resolve(name), zos)
                zos.closeEntry()
            }
        }
    }
}
