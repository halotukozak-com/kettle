package dev.kettle.emitter

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.model.scala3.Scala3SourceUnit
import java.nio.file.Files
import java.nio.file.Path

/** A pickled source unit: the complete `.tasty` bytes and the 16 uuid bytes its carrier `.class` must hold. */
data class EmittedSourceUnit(
    val unit: Scala3SourceUnit,
    val tastyBytes: ByteArray,
    val uuid: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (
            other is EmittedSourceUnit && unit == other.unit &&
                tastyBytes.contentEquals(other.tastyBytes) && uuid.contentEquals(other.uuid)
        )

    override fun hashCode(): Int = 31 * (31 * unit.hashCode() + tastyBytes.contentHashCode()) + uuid.contentHashCode()
}

/**
 * Phase 3's emission facade: a [Scala3SourceUnit] in, a `.tasty` file plus the class files only Kettle can
 * author out.
 *
 * Phase 2's [TastyEmitter] is deliberately NOT extended — its class-shaped input model has no field for
 * type parameters, multiple parents, members or objects (03-RESEARCH.md Pattern 4). This is its sibling.
 *
 * What this does NOT do: patch a kotlinc-produced `.class` file. This runs inside
 * `IrGenerationExtension.generate`, i.e. BEFORE bytecode generation, so any attribute written onto a class
 * file kotlinc is about to emit would be overwritten. Patching is
 * [dev.kettle.emitter.classfile.TastyAttributionPass]'s job, after compilation.
 */
class Scala3TastyEmitter {
    /** Pickles [unit] into complete `.tasty` bytes plus the uuid its carrier class file must carry. */
    fun emit(unit: Scala3SourceUnit): EmittedSourceUnit {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        // Phase 30 / CORRUPT-01: the NameTableWriter-taking assemble/uuidBytes overloads are the ONLY
        // sanctioned emission entry points — they guarantee the trailing zero-length KettlePadding
        // section that keeps dotc's TreeUnpickler lookaheads off physical EOF (see 30-RESEARCH.md).
        return EmittedSourceUnit(
            unit = unit,
            tastyBytes = TastyFileWriter.assemble(names, asts),
            uuid = TastyFileWriter.uuidBytes(names, asts),
        )
    }

    /**
     * Writes [unit] under [outDir] and returns every path written, in write order.
     *
     * @param createRootClassFile true only when no Kotlin compiler will produce a class file named after
     *   [Scala3SourceUnit.rootName] — i.e. the `<FileBase>$package` facade, for which kotlinc emits
     *   `TopsKt.class` instead. Comes straight from `MappedUnit.kettleMustCreateRootClassFile`; do not
     *   re-derive it here.
     *
     * For a case-class or enum [unit] this also writes a `<Root>.kettle-backing` sidecar
     * ([RuntimeBackingSpec]) beside the `.tasty`. The sidecar exists because runtime backing (real
     * `apply`/`copy`/`productElement`/... method bodies, real enum `values`/`valueOf`/... bodies) needs
     * kotlinc's own real `.class` file, which does not exist yet at `IrGenerationExtension` time — this
     * method runs before kotlinc has emitted any bytecode at all. `TastyAttributionPass` (04-11/04-12)
     * consumes the sidecar after compilation, when the real class file exists, and deletes it — it never
     * reaches a jar.
     */
    fun writeTo(
        unit: Scala3SourceUnit,
        outDir: Path,
        createRootClassFile: Boolean,
    ): List<Path> {
        val emitted = emit(unit)
        val written = mutableListOf<Path>()

        val tastyPath = outDir.resolve(unit.tastyPath)
        Files.createDirectories(tastyPath.parent)
        Files.write(tastyPath, emitted.tastyBytes)
        written.add(tastyPath)

        if (createRootClassFile) {
            // Attributed straight away: nothing else will ever write this file.
            val bytes =
                KettleClassFileWriter.emptyClass(
                    KettleClassFileWriter.internalName(unit.packageName, unit.rootName),
                )
            val path = outDir.resolve(unit.classPath)
            Files.write(path, CompanionClassWriter.addTastyAttributes(bytes, emitted.uuid))
            written.add(path)
        }

        // A module class file (`Solo$`, `Pair$`, `Tops$package$`) exists in real scalac output (03-01 Shapes
        // 4/5/6) and no Kotlin compiler emits one. It is NOT attributed: measured (Scala3ShapeGroundTruthTest,
        // 03-05) that real scalac attributes TASTY/Scala onto ONLY the root class file for object,
        // companion-pair and $package shapes — Solo$/Pair$/Tops$package$ carry neither attribute on either
        // matrix leg.
        //
        // `KettleClassFileWriter.emptyClass()` here is deliberately only a PRE-BACKING PLACEHOLDER, never
        // the final bytecode: at `IrGenerationExtension` time no real Kotlin host class exists yet for a
        // runtime-backing forwarder to target, so there is nothing genuine to build. The
        // `RuntimeBackingSpec.of(unit)` sidecar written below (now covering every MODULE_FACADE unit too,
        // 08-05) drives `RuntimeBackingPass` -> `ModuleFacadeRuntimeBacking.apply` AFTER kotlinc has run,
        // which OVERWRITES this placeholder with a real `MODULE$` plus forwarder bodies. Do not "fix" the
        // placeholder itself — the class it augments does not exist yet.
        unit.moduleClassPath?.let { relative ->
            val moduleName = requireNotNull(unit.objectDef).moduleClassName
            val path = outDir.resolve(relative)
            Files.write(
                path,
                KettleClassFileWriter.emptyClass(
                    KettleClassFileWriter.internalName(unit.packageName, moduleName),
                ),
            )
            written.add(path)
        }

        // 08-07: one sidecar per RuntimeBackingSpec.allFor(unit) entry -- the unit's own spec (if any) PLUS
        // one per nested case class (Either.Left). Each spec's own rootInternalName already carries the
        // full `$`-joined nested name (JvmDescriptors.internalNameOf), and it is BYTE-IDENTICAL to the
        // directory+name `unit.tastyPath` itself uses for the OWN spec.
        //
        // Sidecar-collision bug (found 2026-08-29, verifying FIDELITY-05): naming a sidecar after ONLY its
        // spec's rootInternalName -- the pre-fix shape -- silently drops every EARLIER spec's backing the
        // moment two DIFFERENT specs (different `kind`s) target the SAME rootInternalName, which is a very
        // common shape: a plain class with both constructor properties (PLAIN_ACCESSORS) and a defaulted or
        // operator member method (DEFAULT_FORWARD/OPERATOR_ALIAS) and/or a companion (MODULE_FACADE) all
        // share the outer class's own rootInternalName. `Files.writeString` overwrites, so only the
        // LAST-written spec's sidecar survived on disk -- e.g. `class Box(val width: Int, val height: Int)
        // { fun handle(n: Int, x: Int = 5) }` lost its PLAIN_ACCESSORS sidecar entirely (`width()`/`height()`
        // never got backed), a real, reproduced silent data loss with no error at all. The `kind` is always
        // already part of each sidecar's OWN rendered text, so folding it into the filename too costs
        // nothing at parse time and guarantees every spec for a unit gets its own file, unconditionally --
        // simpler than disambiguating only on actual collision.
        RuntimeBackingSpec.allFor(unit).forEach { spec ->
            val path =
                outDir.resolve(
                    "${spec.rootInternalName}.${spec.kind.name.lowercase()}.${RuntimeBackingSpec.SIDECAR_EXTENSION}",
                )
            Files.createDirectories(path.parent)
            Files.writeString(path, RuntimeBackingSpec.render(spec))
            written.add(path)
        }

        return written
    }
}
