package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.model.MinimalClassDef
import halotukozak.kettle.emitter.pickle.ClassPickler
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.emitter.stdlib.StdlibSymbols
import java.nio.file.Files
import java.nio.file.Path

/** A pickled class: the complete `.tasty` bytes and the 16 UUID bytes its companion `.class` must carry. */
internal class EmittedClass(
    internal val classDef: MinimalClassDef,
    internal val tastyBytes: ByteArray,
    internal val uuid: ByteArray,
)

/**
 * Entry point: `MinimalClassDef` in, a `.tasty` file plus a TASTY-attributed companion `.class` out.
 *
 * [stdlib] is injected rather than constructed here because building a tasty-query `Context` is
 * expensive, and the classpath comes from the Kotlin compiler plugin's configuration rather than from a
 * test fixture.
 */
internal class TastyEmitter(private val stdlib: StdlibSymbols) {
    /** Pickles [classDef] into complete `.tasty` bytes. */
    @IgnorableReturnValue
    internal fun emit(classDef: MinimalClassDef): EmittedClass {
        val names = NameTableWriter()
        val parents = classDef.parents.map { stdlib.resolve(it) }
        val asts = ClassPickler(names).pickle(classDef, parents)
        // The NameTableWriter-taking assemble/uuidBytes overloads are the ONLY sanctioned emission entry
        // points — they guarantee the trailing zero-length KettlePadding section that keeps dotc's
        // TreeUnpickler lookaheads off physical EOF.
        return EmittedClass(
            classDef = classDef,
            tastyBytes = TastyFileWriter.assemble(names, asts),
            uuid = TastyFileWriter.uuidBytes(names, asts),
        )
    }

    /**
     * Emits [classDef] into [outDir], writing both `<pkg>/<Name>.tasty` and `<pkg>/<Name>.class`.
     *
     * [companionClassBytes] is an ordinary JVM class file for the same class — in tests produced by
     * `JavaClassStub`, in the real pipeline produced by `kotlinc`. It is rewritten with the `TASTY` and
     * `Scala` attributes; without them scalac silently ignores the `.tasty`.
     *
     * @return the path of the written `.tasty`
     */
    @IgnorableReturnValue
    public fun writeTo(
        classDef: MinimalClassDef,
        outDir: Path,
        companionClassBytes: ByteArray,
    ): Path {
        val emitted = emit(classDef)
        val tastyPath = outDir.resolve(classDef.tastyPath)
        val classPath = outDir.resolve(classDef.classPath)
        Files.createDirectories(tastyPath.parent)
        Files.write(tastyPath, emitted.tastyBytes)
        Files.write(classPath, CompanionClassWriter.addTastyAttributes(companionClassBytes, emitted.uuid))
        return tastyPath
    }
}
