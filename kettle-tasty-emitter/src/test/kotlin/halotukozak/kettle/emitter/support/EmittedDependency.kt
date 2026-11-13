package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path

/**
 * Assembles a Kettle-pickled [Scala3SourceUnit] into a classpath directory a real scalac can consume.
 *
 * Test-only: production emission is `Scala3TastyEmitter` (plan 03-07). This exists so the pickler can be
 * proven against a real compiler before the emitter facade is written, using the same production
 * [KettleClassFileWriter] the real emitter will use.
 */
object EmittedDependency {
    /** Writes [unit] into [outDir] and returns [outDir], ready to pass as `extraClasspath`. */
    @IgnorableReturnValue
    fun write(unit: Scala3SourceUnit, outDir: Path): Path {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        val tastyBytes = TastyFileWriter.assemble(names, asts)
        val uuid = TastyFileWriter.uuidBytes(names, asts)

        val tastyPath = outDir.resolve(unit.tastyPath)
        Files.createDirectories(tastyPath.parent)
        Files.write(tastyPath, tastyBytes)

        // The root class file carries the TASTY + Scala attributes; without them scalac 3.3.8 never opens
        // the sibling .tasty at all (02-01 ground truth). Measured placement (Scala3ShapeGroundTruthTest):
        // the root class file is the ONLY carrier — module class files get none.
        val rootBytes = KettleClassFileWriter.emptyClass(
            KettleClassFileWriter.internalName(unit.packageName, unit.rootName),
        )
        Files.write(outDir.resolve(unit.classPath), CompanionClassWriter.addTastyAttributes(rootBytes, uuid))

        // Kotlin/Scala module classes (`Solo$`, `Tops$package$`) exist as class files in real scalac output
        // (03-01 Shapes 4/5/6) and no Kotlin compiler emits them, so Kettle authors them.
        unit.moduleClassPath?.let { modulePath ->
            val moduleName = unit.objectDef.shouldNotBeNull().moduleClassName
            Files.write(
                outDir.resolve(modulePath),
                KettleClassFileWriter.emptyClass(
                    KettleClassFileWriter.internalName(unit.packageName, moduleName),
                ),
            )
        }
        return outDir
    }

    /** Writes every [units] entry into the same [outDir] — e.g. a class and an unrelated dependency. */
    fun write(units: List<Scala3SourceUnit>, outDir: Path): Path {
        for (unit in units) write(unit, outDir)
        return outDir
    }
}
