package dev.kettle.plugin.support

import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.KettleCommandLineProcessor
import dev.kettle.plugin.KettleConfigurationKeys
import dev.kettle.plugin.KettlePluginRegistrar
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Path

/** Result of compiling Kotlin sources with the Kettle plugin attached. */
data class KettleCompilationResult(
    val result: JvmCompilationResult,
    val extractedModules: List<KModule>,
) {
    val success: Boolean get() = result.exitCode == KotlinCompilation.ExitCode.OK
    val messages: String get() = result.messages
    val outputDirectory: File get() = result.outputDirectory
    val outputDirectoryPath: Path get() = result.outputDirectory.toPath()
}

/**
 * Runs a real kotlinc in-process with Kettle's own registrar attached (kctfork 0.13.0).
 *
 * kctfork 0.13.0 exposes the K2 names `compilerPluginRegistrars` / `commandLineProcessors`. The
 * `compilerPlugins` / `ComponentRegistrar` fields the public README shows are stale K1 API and do not
 * exist — verified by javap during Phase 3 planning (03-RESEARCH.md Open Question 3).
 *
 * [KettlePluginRegistrar] takes `onModuleExtracted` as a constructor parameter rather than being
 * subclassed here — simpler than an anonymous `ExtensionStorage.registerExtensions` override, and it
 * keeps this test harness from re-implementing registration.
 */
object KettleCompilation {
    fun compile(
        vararg sources: Pair<String, String>,
        workingDir: File? = null,
        outputDir: File? = null,
        onIrModule: (IrModuleFragment) -> Unit = {},
        jvmTarget: String? = null,
    ): KettleCompilationResult =
        run(
            sources.map { (name, text) -> SourceFile.kotlin(name, text) },
            workingDir = workingDir,
            outputDir = outputDir,
            onIrModule = onIrModule,
            jvmTarget = jvmTarget,
        )

    /**
     * Compiles real `.kt` FILES from disk, rather than inline source strings.
     *
     * kctfork 0.13.0 exposes the `fromPath` factory on [SourceFile]'s companion, taking `java.io.File` —
     * javap-verified against the pinned jar during 08-01 planning (08-RESEARCH.md Open Question 3,
     * resolved). Note the parameter type is `java.io.File`, not `java.nio.file.Path`.
     *
     * This is the only difference from [compile]: everything downstream (the registrar, the command-line
     * processor, `inheritClassPath`, the captured `KModule` list) is identical, so a real external library's
     * source tree runs through exactly the same pipeline as every hand-written fixture since Phase 1.
     */
    fun compileFiles(
        files: List<Path>,
        workingDir: File? = null,
        outputDir: File? = null,
        onIrModule: (IrModuleFragment) -> Unit = {},
    ): KettleCompilationResult {
        // Real Arrow source needs three experimental flags kotlinc's defaults disable/forbid:
        //  - `-Xreturn-value-checker=check`: Either.kt uses `@IgnorableReturnValue`, whose mere
        //    presence is itself a compile error while the checker is DISABLED (kotlinc's default).
        //  - `-Xmulti-platform` + `-Xcommon-sources=<paths>`: arrow-core's real Kotlin Multiplatform
        //    source tree has genuine `expect`/`actual` pairs (Atomic/AtomicInt/NonFatal/
        //    RaiseCancellationException, measured during 08-01 Task 2's closure loop — the same shape
        //    as the already-known ArrowCoreInternalException overlap). `SourceFile.fromPath` compiles
        //    files from their ORIGINAL on-disk path unmodified (kctfork does not copy them), so files
        //    can be split into fragments by their own real paths. Every vendored file EXCEPT the small
        //    number of JVM `actual`-only files is, by upstream provenance, a `commonMain` file — so the
        //    split is: any file containing a top-level `actual` declaration is the "platform" fragment
        //    (the default, left off `-Xcommon-sources`); every other file — including one like
        //    `raise/Fold.kt` that mixes ordinary code with 2 embedded `expect` declarations — is the
        //    "common" fragment. This mirrors Arrow's real commonMain/androidAndJvmMain split exactly:
        //    common code freely references other common declarations (Raise, Effect, Trace, ..., which
        //    live in the same commonMain source set), and only the tiny `actual` bodies live outside it.
        // None of this changes `compile()`'s inline-string path at all — it is baked into
        // `compileFiles` only, since real external library source is what needs it.
        val platformSources = files.filter { ACTUAL_DECLARATION.containsMatchIn(it.toFile().readText()) }
        val commonSources = files - platformSources.toSet()
        val extraArgs =
            buildList {
                add("-Xreturn-value-checker=check")
                if (platformSources.isNotEmpty()) {
                    add("-Xmulti-platform")
                    add("-Xcommon-sources=" + commonSources.joinToString(",") { it.toFile().absolutePath })
                }
            }
        return run(
            files.map { SourceFile.fromPath(it.toFile()) },
            workingDir = workingDir,
            outputDir = outputDir,
            onIrModule = onIrModule,
            extraArgs = extraArgs,
        )
    }

    /** Matches a top-level `actual class`/`fun`/`object`/`interface`/`val`/`var`/`typealias` declaration. */
    private val ACTUAL_DECLARATION =
        Regex(
            """(?m)^\s*(public\s+|internal\s+|private\s+|protected\s+)?actual\s+""" +
                """(class|fun|object|interface|val|var|typealias|constructor|sealed)\b""",
        )

    private fun run(
        sources: List<SourceFile>,
        workingDir: File?,
        outputDir: File?,
        onIrModule: (IrModuleFragment) -> Unit,
        extraArgs: List<String> = emptyList(),
        jvmTarget: String? = null,
    ): KettleCompilationResult {
        val extracted = mutableListOf<KModule>()
        val compilation =
            KotlinCompilation().apply {
                this.sources = sources
                compilerPluginRegistrars =
                    listOf(
                        KettlePluginRegistrar(
                            onModuleExtracted = { extracted.add(it) },
                            configure = { configuration ->
                                outputDir?.let {
                                    configuration.put(KettleConfigurationKeys.OUTPUT_DIR, it.absolutePath)
                                }
                            },
                            onIrModule = onIrModule,
                        ),
                    )
                commandLineProcessors = listOf(KettleCommandLineProcessor())
                inheritClassPath = true
                messageOutputStream = ByteArrayOutputStream()
                workingDir?.let { this.workingDir = it }
                if (extraArgs.isNotEmpty()) kotlincArguments = kotlincArguments + extraArgs
                // FIDELITY-12: kctfork defaults to an older JVM bytecode target unless explicitly
                // overridden -- kotlinc only emits a real `PermittedSubclasses` attribute (JEP 409) for
                // its own `sealed class` at `-jvm-target 17` or higher, which is exactly the condition
                // that exposes the MODULE_FACADE/sealed-parent conflict this parameter lets a test opt into.
                jvmTarget?.let { this.jvmTarget = it }
            }
        return KettleCompilationResult(compilation.compile(), extracted)
    }
}
