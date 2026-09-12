package dev.kettle.consumer

import dev.kettle.emitter.Scala3TastyEmitter
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.mapper.KotlinToScala3Mapper
import dev.kettle.metadata.MetadataDiagnostic
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.UnsupportedFeature
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * DJAR-01's production orchestration for an already-published, plain Kotlin jar: extract a [KModule] via
 * the metadata front-end, map it through the UNCHANGED `KotlinToScala3Mapper`, emit `.tasty` (+ carrier
 * class files, + `.kettle-backing` sidecars) through the UNCHANGED `Scala3TastyEmitter`, then attribute and
 * runtime-back every affected `.class` through the UNCHANGED `RuntimeBackingPass`/`TastyAttributionPass`
 * (the latter runs the former internally) -- exactly the composition Phase 19 (`19-02`) and Phase 20
 * (`20-06`) already measured correct against a hand-built and then a real front-end-extracted `KModule`,
 * promoted here from a throwaway test-only helper (this module's own predecessor, kept as historical
 * Phase 19/20 evidence and otherwise untouched) to real production code.
 *
 * COPY-FIRST is mandatory and non-negotiable: [assemble] explodes the input jar into a fresh, Kettle-owned
 * work directory under `workRoot` BEFORE any pass runs, and every subsequent pass operates on that copy
 * alone -- never on the resolved artifact's own directory. A resolved dependency-manager artifact (e.g. a
 * Coursier-cached jar) is a SHARED, immutable cache entry; patching it in place would corrupt every other
 * consumer of that same artifact. The re-jar step is deterministic (sorted entry names, `ZipEntry.time = 0L`)
 * so byte-identical input always produces a byte-identical derived jar (DJAR-03).
 *
 * `RuntimeBackingPass`, `TastyAttributionPass`, `KotlinToScala3Mapper` and `Scala3TastyEmitter` are consumed
 * completely UNCHANGED here (`19-SPIKE-VERDICT.md` §6) -- this class contributes zero new byte-level logic,
 * only the orchestration and the jar-in/jar-out shape a real consumer needs.
 */
object DerivedJarAssembler {
    /** The derived jar plus everything a caller needs to judge it. `skipped` non-empty means a unit did not
     *  make it into a fully-formed derived jar, on either of two channels: a runtime-backing forwarder could
     *  not be verified against the real class (DJAR-02's bar is that this stays empty), or -- ROBUST-01 --
     *  the emitter itself threw while pickling that unit and the unit was isolated rather than aborting the
     *  whole assembly. Both are "here is what did not make it in, and why", both carry the same
     *  `"kettle: "` message prefix `ConsumerMain` prints as `"Kettle: skipped $it"`, and emission failures
     *  are listed FIRST (in `mapped.units` order) followed by runtime-backing skips.
     *  `frontEndDiagnostics` surfaces every located refusal the metadata front-end recorded
     *  while extracting [plainJar]; `mapperUnsupported` surfaces every construct
     *  [KotlinToScala3Mapper] could not represent (e.g. an enum entry's own per-entry method body, "04-02
     *  Decision A" -- a genuine, already-tracked v1 representability limit, not a bug this module can or
     *  should fix). Neither channel is silently swallowed, and neither aborts the assembly: the mapper
     *  itself already degrades gracefully past a non-fatal refusal (it records it and keeps mapping), so
     *  this assembler must too -- a real, arbitrary published jar WILL legitimately carry constructs this
     *  project cannot yet represent, and "refuse more, ship less" (this project's own established
     *  discipline) means surfacing that, never crashing the whole assembly over it. */
    data class DerivedJar(
        val jar: Path,
        val skipped: List<String>,
        val report: TastyAttributionPass.Report,
        val frontEndDiagnostics: List<MetadataDiagnostic>,
        val mapperUnsupported: List<UnsupportedFeature>,
        /** DJAR-04 (MRJAR half): what [MultiReleaseJarSupport.patchVersionedCopies] did to every
         *  `META-INF/versions/N/` versioned class copy. Empty [MultiReleaseJarSupport.Report] for an
         *  ordinary single-release jar. Surfaced so a versioned-copy patch or skip is never silently
         *  dropped from what the caller can observe. */
        val multiReleaseVersionedCopies: MultiReleaseJarSupport.Report = MultiReleaseJarSupport.Report(),
    )

    /**
     * Assembles a derived jar from [plainJar] alone -- no caller-supplied [KModule]; one is extracted
     * internally via [MetadataModuleExtractor.extractFrom]. [classpath] is passed straight through for
     * supertype/classifier resolution (e.g. kotlin-stdlib). [workRoot] must be a real, disposable temp
     * directory -- never the directory the resolved [plainJar] itself lives in.
     */
    fun assemble(
        plainJar: Path,
        classpath: List<Path> = emptyList(),
        workRoot: Path,
        outJar: Path,
    ): DerivedJar {
        val extracted = MetadataModuleExtractor.extractFrom(plainJar, classpath)
        return assembleFromModule(plainJar, extracted.module, extracted.diagnostics, workRoot, outJar)
    }

    private fun assembleFromModule(
        plainJar: Path,
        module: KModule,
        frontEndDiagnostics: List<MetadataDiagnostic>,
        workRoot: Path,
        outJar: Path,
    ): DerivedJar {
        // 1. A fresh work dir under workRoot.
        val work = Files.createDirectories(workRoot.resolve("derived-work"))

        // 2. Explode plainJar into work FIRST. COPY-FIRST is mandatory: never point any pass at a
        // resolved artifact's own directory (it would corrupt the shared dependency-manager cache).
        //
        // DJAR-04 (signed-jar half): if -- and ONLY if -- the input jar is genuinely signed (carries at
        // least one META-INF/<ALIAS>.SF|.RSA|.DSA|.EC entry), route the explode through SignedJarHygiene:
        // drop every signature file and regenerate META-INF/MANIFEST.MF (per-entry *-Digest + any Sealed:
        // removed, Multi-Release preserved -- Pitfall 5). For an ordinary UNSIGNED jar `signed` is false
        // and every entry is copied straight through exactly as before -- a byte-for-byte no-op.
        ZipFile(plainJar.toFile()).use { zip ->
            val entries = zip.entries().asSequence().filterNot { it.isDirectory }.toList()
            val signed = entries.any { SignedJarHygiene.isSignatureFile(it.name) }
            for (entry in entries) {
                if (signed && SignedJarHygiene.isSignatureFile(entry.name)) continue // never copied into work
                val target = work.resolve(entry.name)
                Files.createDirectories(target.parent)
                if (signed && entry.name == "META-INF/MANIFEST.MF") {
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    Files.write(target, SignedJarHygiene.stripSignature(bytes))
                } else {
                    zip.getInputStream(entry).use { input ->
                        Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING)
                    }
                }
            }
        }

        // 3. Map the extracted KModule to the emitter's Scala3SourceUnit model. Deliberately NOT a hard
        // check(mapped.unsupported.isEmpty()) here (unlike the Phase 19/20 throwaway helper this promotes
        // from): the mapper's own refuse() already degrades gracefully past a non-fatal refusal (e.g. an
        // enum entry's dropped per-entry body, "04-02 Decision A") and keeps mapping everything else, so a
        // production caller over a real, arbitrary published jar must surface -- not abort on -- whatever
        // it could not represent.
        val mapped = KotlinToScala3Mapper().map(module)

        // 4. Emit each unit's .tasty (+ carrier class files, + .kettle-backing sidecars) into the SAME
        // work dir the exploded jar lives in.
        //
        // ROBUST-01: one unopened try PER UNIT, never around the whole loop. A single unit whose emission
        // throws must become a located skip, not an aborted whole-jar derivation -- a real, arbitrary
        // published jar WILL legitimately carry a construct this emitter cannot yet pickle (today: LENS-01's
        // enclosing-class-type-parameter bound), and "refuse more, ship less" means surfacing that on the
        // SAME channel a runtime-backing skip already uses, never crashing every other unit over it.
        //
        // RuntimeException, not a narrower pair, and not Throwable: the emission call graph throws through
        // THREE measured mechanisms -- require/requireNotNull (IllegalArgumentException, e.g.
        // Scala3TreePickler.typeRef's requireNotNull(owner)), error(...) (IllegalStateException, e.g.
        // CompanionClassWriter's unsupported constant-pool tag), and dev.kettle.emitter.stdlib.
        // StdlibResolutionException, which extends RuntimeException DIRECTLY (not IllegalArgumentException).
        // Catching only the first two would silently let StdlibResolutionException reopen exactly the
        // whole-jar-abort this guard exists to close. Error-class problems (OutOfMemoryError,
        // StackOverflowError) deliberately stay UNCAUGHT.
        val emissionFailures = mutableListOf<String>()
        for (unit in mapped.units) {
            try {
                Scala3TastyEmitter().writeTo(
                    unit.unit,
                    work,
                    createRootClassFile = unit.kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.unit.classPath)),
                )
            } catch (e: RuntimeException) {
                emissionFailures +=
                    "kettle: ${unit.unit.packageName}.${unit.unit.rootName} emission failed " +
                        "(${e::class.simpleName}: ${e.message}); unit skipped from the derived jar"
            }
        }

        // 5. Pitfall-1 guard: the emitter must have written at least one runtime-backing sidecar, or
        // RuntimeBackingPass would silently no-op.
        check(
            Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
        ) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }

        // 6. The unchanged attribution pass. Runs RuntimeBackingPass.run(work) first, then attributes
        // every .tasty's sibling .class with the TASTY/Scala attributes.
        val report = TastyAttributionPass.run(work)

        // 6.5 DJAR-04 (MRJAR half): TastyAttributionPass.run above matches a .tasty to its sibling .class
        // by directory-relative path only, so a META-INF/versions/N/ versioned copy is structurally
        // invisible to it. Patch every versioned copy whose base sibling has a .tasty with that SAME
        // .tasty's UUID, so a multi-release dependency jar is handled correctly rather than silently
        // shipping an unattributed versioned copy a real JDK >= N would actually load. A byte-for-byte
        // no-op for an ordinary single-release jar.
        val mrjarReport = MultiReleaseJarSupport.patchVersionedCopies(work)

        // 7. Re-jar work into outJar deterministically.
        writeJarDeterministically(work, outJar)

        return DerivedJar(
            outJar,
            emissionFailures + report.runtimeBacking.skipped,
            report,
            frontEndDiagnostics,
            mapped.unsupported,
            mrjarReport,
        )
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
