package dev.kettle.emitter

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.pickle.ClassPickler
import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.stdlib.StdlibSymbols
import java.nio.file.Files
import java.nio.file.Path

/** A pickled class: the complete `.tasty` bytes and the 16 UUID bytes its companion `.class` must carry. */
data class EmittedClass(
    val classDef: MinimalClassDef,
    val tastyBytes: ByteArray,
    val uuid: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (
            other is EmittedClass && classDef == other.classDef &&
                tastyBytes.contentEquals(other.tastyBytes) && uuid.contentEquals(other.uuid)
        )

    override fun hashCode(): Int = 31 * (31 * classDef.hashCode() + tastyBytes.contentHashCode()) + uuid.contentHashCode()
}

/**
 * The Phase 2 entry point: `MinimalClassDef` in, a `.tasty` file plus a TASTY-attributed companion
 * `.class` out.
 *
 * [stdlib] is injected rather than constructed here because building a tasty-query `Context` is
 * expensive and, from Phase 3 on, the classpath comes from the Kotlin compiler plugin's configuration
 * rather than from a test fixture.
 */
class TastyEmitter(
    private val stdlib: StdlibSymbols,
) {
    /** Pickles [classDef] into complete `.tasty` bytes. */
    fun emit(classDef: MinimalClassDef): EmittedClass {
        val names = NameTableWriter()
        val parents = classDef.parents.map { stdlib.resolve(it) }
        val asts = ClassPickler(names).pickle(classDef, parents)
        // Phase 30 / CORRUPT-01: the NameTableWriter-taking assemble/uuidBytes overloads are the ONLY
        // sanctioned emission entry points — they guarantee the trailing zero-length KettlePadding
        // section that keeps dotc's TreeUnpickler lookaheads off physical EOF (see 30-RESEARCH.md).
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
     * `JavaClassStub`, from Phase 3 on produced by `kotlinc`. It is rewritten with the `TASTY` and
     * `Scala` attributes; without them scalac silently ignores the `.tasty` (see 02-02's ground truth).
     *
     * @return the path of the written `.tasty`
     */
    fun writeTo(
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
