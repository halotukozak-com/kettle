package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.emitter.Scala3TastyEmitter
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * A throwaway helper, not the real derived-jar assembler (`kettle-consumer` owns the production class).
 * Exists only to answer: does a jar whose `.class` files carry an externally-added `TASTY` attribute load
 * in real scalac? It writes no new byte-level logic -- it composes the shipped `KotlinToScala3Mapper`,
 * `Scala3TastyEmitter` and `TastyAttributionPass`.
 */
object DerivedJarAssembler {
    data class Assembled(val result: DerivedJarResult, val report: TastyAttributionPass.Report)

    /** [assemble], but also returns the full [TastyAttributionPass.Report] so structural tests can assert
     *  on [TastyAttributionPass.Report.patched] / [TastyAttributionPass.Report.created]. */
    fun assembleReporting(
        plainJar: Path,
        module: KModule,
        workRoot: Path,
        outJar: Path,
    ): Assembled {
        // 1. A fresh work dir under workRoot.
        val work = Files.createDirectories(workRoot.resolve("derived-work"))

        // 2. Explode plainJar into work FIRST. COPY-FIRST is mandatory: never point any pass at a
        // resolved artifact's own directory (it would corrupt the shared Gradle/Coursier cache).
        ZipFile(plainJar.toFile()).use { zip ->
            for (entry in zip.files()) {
                val target = work.resolve(entry.name)
                Files.createDirectories(target.parent)
                zip.getInputStream(entry).use { input ->
                    Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING)
                }
            }
        }

        // 3. Map the hand-built KModule to the emitter's Scala3SourceUnit model.
        val mapped = module.mapped()
        withClue({ mapped.diagnostics.joinToString("\n") }) { mapped.unsupported.shouldBeEmpty() }

        // 4. Emit each unit's .tasty (+ carrier class files, + .kettle-backing sidecars) into the SAME
        // work dir the exploded jar lives in.
        for ((unit, kettleMustCreateRootClassFile) in mapped.units) {
            Scala3TastyEmitter().writeTo(
                unit,
                work,
                createRootClassFile =
                    kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.classPath)),
            )
        }

        // 5. The emitter must have written at least one runtime-backing sidecar, or RuntimeBackingPass
        // would silently no-op.
        val sidecars = Files.walk(work).use { s -> s.filter { it.toString().endsWith(".kettle-backing") }.toList() }
        withClue({
            "emitter wrote no runtime-backing sidecar into $work — RuntimeBackingPass would silently no-op"
        }) {
            sidecars.shouldNotBeEmpty()
        }

        // 6. The unchanged attribution pass. Runs RuntimeBackingPass.run(work) first, then attributes
        // every .tasty's sibling .class with the TASTY/Scala attributes.
        val report = TastyAttributionPass.run(work)

        // 7. Re-jar work into outJar deterministically.
        writeJarDeterministically(work, outJar)

        return Assembled(DerivedJarResult(outJar, report.runtimeBacking.skipped), report)
    }

    private fun writeJarDeterministically(work: Path, outJar: Path) {
        Files.createDirectories(outJar.parent)
        val entries = Files.walk(work).use { stream ->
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
