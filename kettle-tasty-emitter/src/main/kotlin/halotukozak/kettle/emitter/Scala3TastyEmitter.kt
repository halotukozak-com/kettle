package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.classfile.sidecarKindTag
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import java.nio.file.Files
import java.nio.file.Path

/** A pickled source unit: the complete `.tasty` bytes and the 16 uuid bytes its carrier `.class` must hold. */
internal class EmittedSourceUnit(
    internal val unit: Scala3SourceUnit,
    internal val tastyBytes: ByteArray,
    internal val uuid: ByteArray,
)

/**
 * True when a class or method of this unit has a type parameter with several bounds, which dotc erases through
 * `erasedGlb` unless the file is marked as Scala 2 sourced (see [TastyFileWriter]).
 */
private fun Scala3SourceUnit.declaresMultiBoundTypeParam(): Boolean =
    listOfNotNull(classDef).any { it.declaresMultiBoundTypeParam() } ||
        listOfNotNull(objectDef).any { it.declaresMultiBoundTypeParam() }

private fun List<Scala3DefDef>.declareMultiBoundTypeParam(): Boolean =
    any { method -> method.typeParams.any { it.needsScala2Erasure } }

private fun Scala3ClassDef.declaresMultiBoundTypeParam(): Boolean =
    typeParams.any { it.needsScala2Erasure } || methods.declareMultiBoundTypeParam()

private fun Scala3ObjectDef.declaresMultiBoundTypeParam(): Boolean = methods.declareMultiBoundTypeParam() ||
    nestedClasses.any { it.declaresMultiBoundTypeParam() } ||
    nestedObjects.any { it.declaresMultiBoundTypeParam() }

/**
 * Emission facade: a [Scala3SourceUnit] in, a `.tasty` file plus the class files only Kettle can author
 * out.
 *
 * [TastyEmitter] is deliberately NOT extended — its class-shaped input model has no field for type
 * parameters, multiple parents, members or objects. This is its sibling.
 *
 * What this does NOT do: patch a kotlinc-produced `.class` file. This runs inside
 * `IrGenerationExtension.generate`, i.e. BEFORE bytecode generation, so any attribute written onto a class
 * file kotlinc is about to emit would be overwritten. Patching is
 * [halotukozak.kettle.emitter.classfile.TastyAttributionPass]'s job, after compilation.
 */
public class Scala3TastyEmitter {
    /** Pickles [unit] into complete `.tasty` bytes plus the uuid its carrier class file must carry. */
    internal fun emit(unit: Scala3SourceUnit): EmittedSourceUnit {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        // The NameTableWriter-taking assemble/uuidBytes overloads are the ONLY sanctioned emission entry
        // points — they guarantee the trailing zero-length KettlePadding section that keeps dotc's
        // TreeUnpickler lookaheads off physical EOF.
        val scala2Erasure = unit.declaresMultiBoundTypeParam()
        return EmittedSourceUnit(
            unit = unit,
            tastyBytes = TastyFileWriter.assemble(names, asts, scala2Erasure),
            uuid = TastyFileWriter.uuidBytes(names, asts, scala2Erasure),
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
     * method runs before kotlinc has emitted any bytecode at all. `TastyAttributionPass` consumes the
     * sidecar after compilation, when the real class file exists, and deletes it — it never reaches a jar.
     */
    @IgnorableReturnValue
    public fun writeTo(
        unit: Scala3SourceUnit,
        outDir: Path,
        createRootClassFile: Boolean,
    ): List<Path> = writeTo(unit, RuntimeBackingSpec.allFor(unit), outDir, createRootClassFile)

    /**
     * Writes [unit] beside the `.tasty` of the same path as its fallback, which
     * [halotukozak.kettle.emitter.classfile.TastyAttributionPass] puts in place of that `.tasty` when the bytecode
     * rewrite refuses a reified variant the unit declares, and deletes otherwise.
     */
    @IgnorableReturnValue
    public fun writeFallbackTo(unit: Scala3SourceUnit, outDir: Path): Path {
        val path = outDir.resolve("${unit.tastyPath}.${TastyAttributionPass.FALLBACK_EXTENSION}")
        Files.createDirectories(path.parent)
        Files.write(path, emit(unit).tastyBytes)
        return path
    }

    /**
     * Same as the three-argument [writeTo], but takes the unit's runtime-backing specs from the caller so a
     * caller that also needs them (for example to count the sidecars it expects) computes them only once.
     *
     * @param specs must be exactly `RuntimeBackingSpec.allFor(unit)` for this same [unit]; one sidecar is
     *   written per entry.
     */
    @IgnorableReturnValue
    public fun writeTo(
        unit: Scala3SourceUnit,
        specs: List<RuntimeBackingSpec>,
        outDir: Path,
        createRootClassFile: Boolean,
    ): List<Path> {
        val emitted = emit(unit)

        val tastyPath = outDir.resolve(unit.tastyPath)
        Files.createDirectories(tastyPath.parent)
        Files.write(tastyPath, emitted.tastyBytes)

        return buildList {
            add(tastyPath)
            if (createRootClassFile) {
                // Attributed straight away: nothing else will ever write this file.
                val bytes = KettleClassFileWriter.emptyClass(
                    KettleClassFileWriter.internalName(unit.packageName, unit.rootName),
                )
                val path = outDir.resolve(unit.classPath)
                Files.write(path, CompanionClassWriter.addTastyAttributes(bytes, emitted.uuid))
                add(path)
            }

            // A module class file (`Solo$`, `Pair$`, `Tops$package$`) exists in real scalac output but no Kotlin
            // compiler emits one, and it is left unattributed: real scalac attributes TASTY/Scala only onto the
            // root class file for object, companion-pair and $package shapes.
            //
            // The empty class written here is only a placeholder: at `IrGenerationExtension` time no real
            // Kotlin host class exists yet to back, so there's nothing genuine to build. The
            // `RuntimeBackingSpec` sidecar written below drives `RuntimeBackingPass` ->
            // `ModuleFacadeRuntimeBacking.apply` after kotlinc has run, which overwrites this placeholder with a
            // real `MODULE$` plus forwarder bodies.
            unit.objectDef?.let { objectDef ->
                val path = tastyPath.resolveSibling("${objectDef.moduleClassName}.class")
                Files.write(
                    path,
                    KettleClassFileWriter.emptyClass(
                        KettleClassFileWriter.internalName(unit.packageName, objectDef.moduleClassName),
                    ),
                )
                add(path)
            }

            // One sidecar per RuntimeBackingSpec.allFor(unit) entry: the unit's own spec (if any) plus one per
            // nested case class. The filename includes `kind`, not just rootInternalName, because different
            // specs (e.g. PLAIN_ACCESSORS vs DEFAULT_FORWARD vs MODULE_FACADE) commonly target the same outer
            // class -- naming by rootInternalName alone let `Files.writeString` silently overwrite one spec's
            // sidecar with another's.
            for (spec in specs) {
                val path = outDir.resolve(
                    "${spec.rootInternalName}.${RuntimeBackingSpec.sidecarKindTag(
                        spec,
                    )}.${RuntimeBackingSpec.SIDECAR_EXTENSION}",
                )
                Files.createDirectories(path.parent)
                Files.writeString(path, RuntimeBackingSpec.render(spec))
                add(path)
            }
        }
    }
}
