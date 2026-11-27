package halotukozak.kettle.consumer

import halotukozak.kettle.emitter.Scala3TastyEmitter
import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.mapper.KotlinToScala3Mapper
import halotukozak.kettle.mapper.MappedUnit
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.metadata.ClasspathIndex
import halotukozak.kettle.metadata.MetadataDiagnostic
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.UnsupportedFeature
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * Production orchestration for an already-published, plain Kotlin jar: extract a [KModule] via the
 * metadata front-end, map it through `KotlinToScala3Mapper`, emit `.tasty` (+ carrier class files, +
 * `.kettle-backing` sidecars) through `Scala3TastyEmitter`, then attribute and runtime-back every affected
 * `.class` through `RuntimeBackingPass`/`TastyAttributionPass` (the latter runs the former internally).
 * This class contributes no new byte-level logic of its own -- only the orchestration and jar-in/jar-out
 * shape a real consumer needs.
 *
 * COPY-FIRST is mandatory: [assemble] explodes the input jar into a fresh, Kettle-owned work directory
 * under `workRoot` before any pass runs, and every subsequent pass operates on that copy alone -- never on
 * the resolved artifact's own directory. A resolved dependency-manager artifact (e.g. a Coursier-cached jar)
 * is a shared, immutable cache entry; patching it in place would corrupt every other consumer of that
 * artifact. The re-jar step is deterministic (sorted entry names, `ZipEntry.time = 0L`) so byte-identical
 * input always produces a byte-identical derived jar.
 */
public object DerivedJarAssembler {
    /** Production worker count for per-unit emission: the available processors, capped at 4. */
    private val DEFAULT_EMISSION_WORKERS = minOf(Runtime.getRuntime().availableProcessors(), 4)

    /** The derived jar plus everything a caller needs to judge it. `skipped` non-empty means a unit did not
     *  make it into a fully-formed derived jar, on either of two channels: a runtime-backing forwarder could
     *  not be verified against the real class, or the emitter itself threw while pickling that unit and the
     *  unit was isolated rather than aborting the whole assembly. Both carry the same `"kettle: "` message
     *  prefix `ConsumerMain` prints as `"Kettle: skipped $it"`, and emission failures are listed first (in
     *  `mapped.units` order) followed by runtime-backing skips.
     *  `frontEndDiagnostics` surfaces every located refusal the metadata front-end recorded while extracting
     *  [plainJar]; `mapperUnsupported` surfaces every construct [KotlinToScala3Mapper] could not represent
     *  (a known, already-tracked representability limit, not a bug this module can fix). Neither channel is
     *  silently swallowed, and neither aborts the assembly: the mapper itself already degrades gracefully
     *  past a non-fatal refusal, so this assembler must too -- a real, arbitrary published jar will
     *  legitimately carry constructs this project cannot yet represent. */
    public data class DerivedJar(
        val jar: Path,
        val skipped: List<String>,
        val report: TastyAttributionPass.Report,
        val frontEndDiagnostics: List<MetadataDiagnostic>,
        val mapperUnsupported: List<UnsupportedFeature>,
        /** What [MultiReleaseJarSupport.patchVersionedCopies] did to every `META-INF/versions/N/`
         *  versioned class copy. Empty [MultiReleaseJarSupport.Report] for an ordinary single-release jar. */
        val multiReleaseVersionedCopies: MultiReleaseJarSupport.Report = MultiReleaseJarSupport.Report(),
    )

    /**
     * Assembles a derived jar from [plainJar] alone -- no caller-supplied [KModule]; one is extracted
     * internally via [MetadataModuleExtractor.extractFrom]. [classpath] is passed straight through for
     * supertype/classifier resolution (e.g. kotlin-stdlib). [workRoot] must be a real, disposable temp
     * directory -- never the directory the resolved [plainJar] itself lives in.
     */
    public fun assemble(
        plainJar: Path,
        classpath: List<Path> = [],
        workRoot: Path,
        outJar: Path,
    ): DerivedJar = assemble(
        plainJar,
        classpath,
        workRoot,
        outJar,
        specsFor = { RuntimeBackingSpec.allFor(it) },
    )

    /**
     * [assemble] with an injectable spec function and, for tests, an [emissionWorkers] count and a
     * [beforeEmission] hook run inside each unit's emission guard.
     */
    internal fun assemble(
        plainJar: Path,
        classpath: List<Path>,
        workRoot: Path,
        outJar: Path,
        specsFor: (Scala3SourceUnit) -> List<RuntimeBackingSpec>,
        emissionWorkers: Int = DEFAULT_EMISSION_WORKERS,
        beforeEmission: (Scala3SourceUnit) -> Unit = {},
    ): DerivedJar {
        val extracted = MetadataModuleExtractor.extractFrom(plainJar, classpath)
        val classpathIndex = ClasspathIndex.of(classpath)

        fun assembleFrom(module: KModule, root: Path) = assembleFromModule(
            plainJar,
            module,
            extracted.diagnostics,
            root,
            outJar,
            classpathIndex::bytesOf,
            specsFor,
            emissionWorkers,
            beforeEmission,
        )

        val derived = assembleFrom(extracted.module, workRoot)
        val refused = derived.report.runtimeBacking.refusedReifiedHosts
        if (refused.isEmpty()) return derived
        val rederived = assembleFrom(extracted.module.refusingReifiedVariants(refused), workRoot.resolve("rederived"))
        val stillRefused = rederived.report.runtimeBacking.refusedReifiedHosts
        check(stillRefused.isEmpty()) {
            "kettle: reified functions still declared without their evidence-taking variant: " +
                stillRefused.joinToString { "${it.owner}.${it.name}" }
        }
        return rederived.copy(skipped = rederived.skipped + refused.map { it.reason })
    }

    private fun assembleFromModule(
        plainJar: Path,
        module: KModule,
        frontEndDiagnostics: List<MetadataDiagnostic>,
        workRoot: Path,
        outJar: Path,
        classpathClassBytes: (JvmInternalName) -> ByteArray?,
        specsFor: (Scala3SourceUnit) -> List<RuntimeBackingSpec>,
        emissionWorkers: Int,
        beforeEmission: (Scala3SourceUnit) -> Unit,
    ): DerivedJar {
        val work = Files.createDirectories(workRoot.resolve("derived-work"))

        explodeIntoWorkDir(plainJar, work)

        // Deliberately not a hard check(mapped.unsupported.isEmpty()): the mapper's own refuse() already
        // degrades gracefully past a non-fatal refusal and keeps mapping everything else, so a production
        // caller over a real, arbitrary published jar must surface -- not abort on -- whatever it could
        // not represent.
        val mapped = module.mapped()

        // One try per unit, never around the whole loop: a single unit whose emission throws becomes a
        // located skip, not an aborted whole-jar derivation, since a real published jar will legitimately
        // carry constructs this emitter cannot yet pickle.
        //
        // Catch RuntimeException specifically, not a narrower pair or Throwable: the emission call graph
        // throws through require/requireNotNull (IllegalArgumentException), error(...)
        // (IllegalStateException), and StdlibResolutionException, which extends RuntimeException directly
        // rather than IllegalArgumentException -- catching only the first two would let that one reopen
        // the whole-jar abort this guard exists to close. Error-class problems (OutOfMemoryError,
        // StackOverflowError) deliberately stay uncaught.
        //
        // The spec list is computed once per unit, before the try: a throwing spec function escapes the
        // assembly right away, and a unit whose pickling throws still counts toward the expected sidecars.
        //
        // The positive signal for the sidecar guard below: how many RuntimeBackingSpec sidecars the mapper's
        // own output says this module NEEDS. Zero is a legitimate outcome for a jar whose every class is
        // plain (no constructor property, companion, enum, or default/operator member).
        val emission = emitUnits(mapped.units, work, specsFor, emissionWorkers, beforeEmission)
        val emissionFailures = emission.failures
        val expectedSidecarCount = emission.expectedSidecarCount

        checkRuntimeBackingSidecarExpectation(work, expectedSidecarCount)

        // Runs RuntimeBackingPass.run(work) first, then attributes every .tasty's sibling .class with the
        // TASTY/Scala attributes.
        val report = TastyAttributionPass.run(work, classpathClassBytes)

        // TastyAttributionPass matches a .tasty to its sibling .class by directory-relative path only, so
        // a META-INF/versions/N/ versioned copy is structurally invisible to it. Patch every versioned copy
        // whose base sibling has a .tasty with that same .tasty's UUID, so a real JDK >= N doesn't load an
        // unattributed versioned copy. A byte-for-byte no-op for an ordinary single-release jar.
        val mrjarReport = MultiReleaseJarSupport.patchVersionedCopies(work)

        writeJarDeterministically(work, outJar)

        return DerivedJar(
            outJar,
            emissionFailures + report.skipped + report.runtimeBacking.skipped,
            report,
            frontEndDiagnostics,
            mapped.unsupported,
            mrjarReport,
        )
    }

    private class Emission(val failures: List<String>, val expectedSidecarCount: Int)

    /** What emitting one unit produced: how many sidecars it expects, and its skip message if pickling threw. */
    private class UnitOutcome(val sidecarCount: Int, val failure: String?)

    /**
     * Emits every unit on at most [emissionWorkers] threads. Units write disjoint files and share no mutable
     * state, and the outcomes are awaited in [units] order, so the skip list and the expected sidecar count do
     * not depend on completion order. An `Error` (or a throwing [specsFor]) cancels the siblings and escapes.
     */
    private fun emitUnits(
        units: List<MappedUnit>,
        work: Path,
        specsFor: (Scala3SourceUnit) -> List<RuntimeBackingSpec>,
        emissionWorkers: Int,
        beforeEmission: (Scala3SourceUnit) -> Unit,
    ): Emission {
        require(emissionWorkers >= 1) { "emissionWorkers must be at least 1, was $emissionWorkers" }
        val outcomes = runBlocking {
            val dispatcher = Dispatchers.Default.limitedParallelism(emissionWorkers)
            units
                .map { mapped ->
                    async(dispatcher) {
                        val specs = specsFor(mapped.unit)
                        val failure = emitUnit(
                            mapped.unit,
                            mapped.kettleMustCreateRootClassFile,
                            specs,
                            work,
                            beforeEmission,
                        )
                        UnitOutcome(specs.size, failure)
                    }
                }.awaitAll()
        }
        return Emission(outcomes.mapNotNull { it.failure }, outcomes.sumOf { it.sidecarCount })
    }

    /** Emits one unit; returns the located skip message when its pickling throws, null otherwise. */
    private fun emitUnit(
        unit: Scala3SourceUnit,
        kettleMustCreateRootClassFile: Boolean,
        specs: List<RuntimeBackingSpec>,
        work: Path,
        beforeEmission: (Scala3SourceUnit) -> Unit,
    ): String? {
        try {
            beforeEmission(unit)
            Scala3TastyEmitter().writeTo(
                unit,
                specs,
                work,
                createRootClassFile =
                    kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.classPath)),
            )
            return null
        } catch (e: RuntimeException) {
            return "kettle: ${unit.packageName}.${unit.rootName} emission failed " +
                "(${e::class.simpleName}: ${e.message}); unit skipped from the derived jar"
        }
    }

    // Explode plainJar into work first (COPY-FIRST): never point any pass at the resolved artifact's
    // own directory, since that would corrupt the shared dependency-manager cache. If the input jar is
    // genuinely signed, route the explode through SignedJarHygiene to strip signature files and
    // regenerate the manifest; an unsigned jar copies straight through as a byte-for-byte no-op.
    private fun explodeIntoWorkDir(plainJar: Path, work: Path) {
        ZipFile(plainJar.toFile()).use { zip ->
            val entries = zip.files().toList()
            val signed = entries.any { SignedJarHygiene.isSignatureFile(it.name) }
            for (entry in entries) {
                if (!signed || !SignedJarHygiene.isSignatureFile(entry.name)) {
                    val target = work.resolve(entry.name)
                    Files.createDirectories(target.parent)
                    if (signed && entry.name == "META-INF/MANIFEST.MF") {
                        val bytes = zip.getBytes(entry)
                        Files.write(target, SignedJarHygiene.stripSignature(bytes))
                    } else {
                        zip.getInputStream(entry).use { input ->
                            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING)
                        }
                    }
                }
            }
        }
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

/**
 * This module with every reified function in [refused] marked as having markers the variant rewrite cannot
 * replay, so the mapper refuses it with a located diagnostic instead of declaring a variant that has no body.
 */
internal fun KModule.refusingReifiedVariants(refused: List<RuntimeBackingPass.RefusedReifiedHost>): KModule {
    val hosts = refused.map { it.owner to it.name }.toSet()

    fun KFunctionDecl.refused(): KFunctionDecl {
        val owner = jvmOwnerInternalName ?: return this
        return if (owner to (jvmMethodName ?: name) in hosts) copy(reifiedMarkersAreSimple = false) else this
    }

    fun KClassDecl.refused(): KClassDecl =
        copy(functions = functions.map { it.refused() }, nested = nested.map { it.refused() })

    return copy(
        files = files.map { file ->
            file.copy(
                classes = file.classes.map { it.refused() },
                topLevelFunctions = file.topLevelFunctions.map { it.refused() },
            )
        },
    )
}

/**
 * The guard: when at least one [RuntimeBackingSpec] sidecar was expected, the emitter must have actually
 * written one into [work], or RuntimeBackingPass would silently no-op over a mapper/emission regression
 * that dropped backing it should have produced. Skipped when [expectedSidecarCount] is zero -- a jar whose
 * every class is plain legitimately needs no sidecar at all, and that is not a sign anything went wrong.
 * This is a separate function so the guard's own decision boundary -- both the "nothing expected, nothing
 * required" case and the "something expected but absent" case -- is directly unit-testable without a full
 * real-jar derivation.
 */
internal fun checkRuntimeBackingSidecarExpectation(work: Path, expectedSidecarCount: Int) {
    if (expectedSidecarCount > 0) {
        check(
            Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
        ) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }
    }
}
