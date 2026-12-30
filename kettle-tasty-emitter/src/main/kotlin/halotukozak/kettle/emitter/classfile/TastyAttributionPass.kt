package halotukozak.kettle.emitter.classfile

import dotty.tools.tasty.TastyReader
import halotukozak.kettle.util.JvmInternalName
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.streams.asSequence

/**
 * Makes every `.tasty` under a compiler output directory visible to `scalac`.
 *
 * Measured directly: a `.tasty` with no TASTY-attributed sibling `.class` is **silently ignored** by
 * scalac 3.3.8 — no error, the file is simply never opened. So each `<Root>.tasty` needs a `<Root>.class`
 * carrying the `TASTY` (16 uuid bytes) and `Scala` (empty) attributes.
 *
 * This runs AFTER compilation, which is the whole reason it is a separate component from
 * [halotukozak.kettle.emitter.Scala3TastyEmitter]: the compiler plugin's `IrGenerationExtension` fires before
 * bytecode generation, so a class file kotlinc is about to write cannot be patched from there.
 *
 * Idempotent by construction: an already-attributed class file is left byte-for-byte alone, so running the
 * pass twice (e.g. an incremental Gradle build) changes nothing.
 *
 * [RuntimeBackingPass] runs FIRST, at the top of [run], before any TASTY attribution happens. This order
 * is mandatory, not incidental: runtime backing rewrites class files through ASM
 * ([ClassFileEditor.augment]), and an ASM `ClassReader`->`ClassWriter` round trip drops the non-standard
 * `TASTY`/`Scala` attributes this pass writes. Attributing first and backing second would silently
 * un-attribute every augmented class — the `.tasty` would then be invisible to scalac, as measured above,
 * even though the class file itself looked correctly augmented.
 */
public object TastyAttributionPass {
    /** What the pass did. Reported by the compiler plugin / Gradle task so the work is visible. */
    public data class Report(
        val patched: List<Path> = [],
        val created: List<Path> = [],
        val alreadyAttributed: List<Path> = [],
        val runtimeBacking: RuntimeBackingPass.Report = RuntimeBackingPass.Report(),
        /** Units whose attribution itself threw (e.g. a Kotlin-Multiplatform common-package facade whose
         *  file name carries a literal '.', illegal as a JVM internal name) -- isolated per unit rather than
         *  aborting the whole directory walk, mirroring `halotukozak.kettle.consumer.DerivedJarAssembler`'s own
         *  per-unit emission guard. */
        val skipped: List<String> = [],
        /** Units put back to their fallback because the bytecode rewrite refused a reified variant they declared. */
        val refusedVariantUnits: List<String> = [],
    ) {
        val total: Int get() = patched.size + created.size + alreadyAttributed.size
    }

    /** The extension, after `.tasty`, of a unit's fallback written by `Scala3TastyEmitter.writeFallbackTo`. */
    internal const val FALLBACK_EXTENSION: String = "kettle-fallback"

    private const val TASTY_ATTRIBUTE_NAME = "TASTY"

    /**
     * The 16 uuid bytes from a `.tasty` header.
     *
     * Header layout, written by [halotukozak.kettle.emitter.pickle.TastyFileWriter.assemble]: 4 magic bytes, then
     * nat major, nat minor, nat experimental, nat toolingLength, then toolingLength raw bytes, then the
     * uuid. Parsed rather than computed from a fixed offset because the tooling string's length is variable.
     */
    public fun uuidOf(tastyBytes: ByteArray): ByteArray {
        val reader = TastyReader(tastyBytes)
        repeat(4) { reader.readByte() } // magic
        reader.readNat() // major
        reader.readNat() // minor
        reader.readNat() // experimental
        val toolingLength = reader.readNat()
        repeat(toolingLength) { reader.readByte() }
        return ByteArray(16) { reader.readByte().toByte() }
    }

    /**
     * Walks [rootDir] and ensures every `.tasty` has an attributed sibling `.class`. [externalClassBytes]
     * reads classes outside [rootDir] (the derivation classpath) for the reified rewriter's access checks;
     * [compilerClasspath] is where the Kotlin compiler jar of kotlinc's coroutine transformer is searched for.
     */
    @IgnorableReturnValue
    public fun run(
        rootDir: Path,
        compilerClasspath: List<Path> = [],
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): Report {
        if (!Files.isDirectory(rootDir)) return Report()
        val backing = RuntimeBackingPass.run(rootDir, compilerClasspath, externalClassBytes)
        val refusedVariantUnits = applyFallbacks(rootDir, backing.refusedReifiedHosts)
        val patched = mutableListOf<Path>()
        val created = mutableListOf<Path>()
        val untouched = mutableListOf<Path>()
        val skipped = mutableListOf<String>()
        Files.walk(rootDir).use { stream ->
            val tastyFiles = stream
                .filter { Files.isRegularFile(it) && it.extension == "tasty" }
                .sorted()
                .asSequence()
            for (tasty in tastyFiles) {
                // One try per unit, never around the whole walk: a real, arbitrary published jar (e.g. a
                // Kotlin-Multiplatform common-package facade whose file name itself carries a literal
                // '.') will legitimately carry a unit this pass cannot attribute, and that must become a
                // located skip, not an aborted whole-jar attribution. Mirrors
                // DerivedJarAssembler.assembleFromModule's own per-unit emission guard, including the
                // RuntimeException rationale documented there.
                try {
                    val uuid = uuidOf(Files.readAllBytes(tasty))
                    val classFile = tasty.resolveSibling(tasty.nameWithoutExtension + ".class")
                    when {
                        !Files.exists(classFile) -> {
                            val bytes = KettleClassFileWriter.emptyClass(internalNameOf(rootDir, classFile))
                            Files.write(classFile, CompanionClassWriter.addTastyAttributes(bytes, uuid))
                            created.add(classFile)
                        }

                        hasTastyAttribute(Files.readAllBytes(classFile)) -> {
                            untouched.add(classFile)
                        }

                        else -> {
                            val bytes = Files.readAllBytes(classFile)
                            Files.write(classFile, CompanionClassWriter.addTastyAttributes(bytes, uuid))
                            patched.add(classFile)
                        }
                    }
                } catch (e: RuntimeException) {
                    skipped += "kettle: ${rootDir.relativize(tasty)} attribution failed " +
                        "(${e::class.simpleName}: ${e.message}); unit skipped from the derived jar"
                }
            }
        }
        return Report(patched, created, untouched, backing, skipped, refusedVariantUnits)
    }

    /**
     * Puts each unit that declares a refused reified variant back to its fallback and deletes every other fallback.
     * The carrier class Kettle created for such a unit holds the replaced `.tasty`'s uuid, so it is deleted and
     * created again by the attribution walk.
     */
    private fun applyFallbacks(rootDir: Path, refused: List<RuntimeBackingPass.RefusedReifiedHost>): List<String> {
        val refusedByUnit = refused.groupBy { it.unitRoot }
        val fallbacks = Files.walk(rootDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.name.endsWith(".tasty.$FALLBACK_EXTENSION") }
                .sorted()
                .toList()
        }
        return buildList {
            for (fallback in fallbacks) {
                val tasty = fallback.resolveSibling(fallback.name.removeSuffix(".$FALLBACK_EXTENSION"))
                val unitRoot = internalNameOf(rootDir, tasty)
                val hosts = refusedByUnit[unitRoot]
                if (hosts == null) {
                    Files.delete(fallback)
                } else {
                    restoreFallback(fallback, tasty)
                    add(
                        "kettle: $unitRoot: declared without the evidence-taking variants of its reified functions, " +
                            "because the bytecode rewrite refused ${hosts.joinToString { "${it.owner}.${it.name}" }}",
                    )
                }
            }
        }
    }

    /** The internal name of the class [file] (a `.class` or `.tasty`) under [rootDir] stands for. */
    private fun internalNameOf(rootDir: Path, file: Path): JvmInternalName = rootDir
        .relativize(file.resolveSibling(file.nameWithoutExtension))
        .toString()
        .replace(java.io.File.separatorChar, '/')
        .let(::JvmInternalName)

    private fun restoreFallback(fallback: Path, tasty: Path) {
        Files.move(fallback, tasty, StandardCopyOption.REPLACE_EXISTING)
        val classFile = tasty.resolveSibling(tasty.nameWithoutExtension + ".class")
        if (Files.exists(classFile) && hasTastyAttribute(Files.readAllBytes(classFile))) Files.delete(classFile)
    }

    /**
     * True when [classBytes] already carries a `TASTY` attribute.
     *
     * Detected by scanning for the constant-pool UTF8 entry rather than by re-walking the whole class file:
     * `CompanionClassWriter` appends `TASTY` as a fresh UTF8 constant, so its presence anywhere in the byte
     * stream is a sufficient and cheap signal. The name is long enough (and specific enough) that a false
     * positive would require a Kotlin declaration literally named `TASTY`, which would be harmless anyway —
     * the pass would just skip a file that then goes unattributed, surfacing as a scalac resolution failure
     * rather than as silently wrong TASTY.
     */
    private fun hasTastyAttribute(classBytes: ByteArray): Boolean =
        TASTY_ATTRIBUTE_NAME in classBytes.toString(Charsets.ISO_8859_1)
}
