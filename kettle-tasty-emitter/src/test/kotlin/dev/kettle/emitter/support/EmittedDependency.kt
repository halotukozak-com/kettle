package dev.kettle.emitter.support

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.model.scala3.Scala3SourceUnit
import java.nio.file.Files
import java.nio.file.Path

/**
 * Assembles a Kettle-pickled [Scala3SourceUnit] into a classpath directory a real scalac can consume.
 *
 * Test-only: production emission is `Scala3TastyEmitter` (plan 03-05). This exists so the pickler can be
 * proven against a real compiler before the emitter facade is written.
 */
object EmittedDependency {

    /** Writes [unit] into [outDir] and returns [outDir], ready to pass as `extraClasspath`. */
    fun write(unit: Scala3SourceUnit, outDir: Path): Path {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        val nameTable = names.toByteArray()
        val tastyBytes = TastyFileWriter.assemble(nameTable, asts)
        val uuid = TastyFileWriter.uuidBytes(nameTable, asts)

        val tastyPath = outDir.resolve(unit.tastyPath)
        Files.createDirectories(tastyPath.parent)
        Files.write(tastyPath, tastyBytes)

        // A .tasty with no TASTY-attributed sibling .class is invisible to scalac 3.3.8 (02-01 ground truth).
        // The stub is compiled into a sibling temp directory, not under outDir, so its own package tree
        // (identical package/class name) never lands on the classpath alongside the real, TASTY-attributed
        // .class this method writes.
        val stubDir = Files.createTempDirectory("kettle-emitted-dependency-stub")
        val stub = Files.readAllBytes(
            JavaClassStub.compile(unit.packageName, unit.rootName, stubDir),
        )
        Files.write(outDir.resolve(unit.classPath), CompanionClassWriter.addTastyAttributes(stub, uuid))
        return outDir
    }

    /** Writes every [units] entry into the same [outDir] — e.g. a class and an unrelated dependency. */
    fun write(units: List<Scala3SourceUnit>, outDir: Path): Path {
        units.forEach { write(it, outDir) }
        return outDir
    }
}
