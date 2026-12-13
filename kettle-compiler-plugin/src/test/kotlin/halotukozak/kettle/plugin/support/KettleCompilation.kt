package halotukozak.kettle.plugin.support

import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.KettleCommandLineProcessor
import halotukozak.kettle.plugin.KettleConfigurationKeys
import halotukozak.kettle.plugin.KettlePluginRegistrar
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** Result of compiling Kotlin sources with the Kettle plugin attached. */
class KettleCompilationResult(val result: JvmCompilationResult, val extractedModules: List<KModule>) {
    val success: Boolean get() = result.exitCode == KotlinCompilation.ExitCode.OK
    val messages: String get() = result.messages
    val outputDirectory: File get() = result.outputDirectory
    val outputDirectoryPath: Path get() = result.outputDirectory.toPath()
}

/**
 * Runs a real kotlinc in-process with Kettle's own registrar attached (kctfork, pin varies per line —
 * `0.14.0` for the default `test` task, `0.4.1`/`0.6.0` for `testKt19`/`testKt20`).
 *
 * kctfork exposes the K2 names `compilerPluginRegistrars` / `commandLineProcessors` on every pinned line.
 * The `compilerPlugins` / `ComponentRegistrar` fields the public README shows are stale K1 API and do not
 * exist — verified by javap.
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
        extraArgs: List<String> = [],
        features: KettleFeatures = KettleFeatures.DEFAULT,
    ): KettleCompilationResult = run(
        sources.map { [name, text] -> SourceFile.kotlin(name, text) },
        workingDir = workingDir,
        outputDir = outputDir,
        onIrModule = onIrModule,
        extraArgs = extraArgs,
        jvmTarget = jvmTarget,
        features = features,
    )

    /**
     * Compiles real `.kt` FILES from disk, rather than inline source strings.
     *
     * Each file is handed to kctfork as [SourceFile.new] under its path relative to the files' deepest common
     * directory, so kctfork writes a copy to `<workingDir>/sources/<relative path>`. That layout is
     * predictable, which is what lets `-Xcommon-sources` name the copies. Same-named files in different
     * directories stay distinct.
     *
     * Everything downstream of that (the registrar, the command-line processor, `inheritClassPath`, the
     * captured `KModule` list) is identical to [compile], so a real external library's source tree runs
     * through exactly the same pipeline as every hand-written fixture.
     */
    fun compileFiles(
        inputFiles: List<Path>,
        workingDir: File? = null,
        outputDir: File? = null,
        onIrModule: (IrModuleFragment) -> Unit = {},
        features: KettleFeatures = KettleFeatures.DEFAULT,
    ): KettleCompilationResult {
        // Real Arrow source needs three experimental flags kotlinc's defaults disable/forbid:
        //  - `-Xreturn-value-checker=check`: Either.kt uses `@IgnorableReturnValue`, whose mere
        //    presence is itself a compile error while the checker is DISABLED (kotlinc's default).
        //  - `-Xmulti-platform` + `-Xcommon-sources=<paths>`: arrow-core's real Kotlin Multiplatform
        //    source tree has genuine `expect`/`actual` pairs (Atomic/AtomicInt/NonFatal/
        //    RaiseCancellationException — the same shape as the already-known ArrowCoreInternalException
        //    overlap). Files are split into fragments by their copied paths under kctfork's sources
        //    directory. Every vendored file EXCEPT the small
        //    number of JVM `actual`-only files is, by upstream provenance, a `commonMain` file — so the
        //    split is: any file containing a top-level `actual` declaration is the "platform" fragment
        //    (the default, left off `-Xcommon-sources`); every other file — including one like
        //    `raise/Fold.kt` that mixes ordinary code with 2 embedded `expect` declarations — is the
        //    "common" fragment. This mirrors Arrow's real commonMain/androidAndJvmMain split exactly:
        //    common code freely references other common declarations (Raise, Effect, Trace, ..., which
        //    live in the same commonMain source set), and only the tiny `actual` bodies live outside it.
        // None of this changes `compile()`'s inline-string path at all — it is baked into
        // `compileFiles` only, since real external library source is what needs it.
        val files = inputFiles.map { it.toAbsolutePath().normalize() }
        val base = commonDirectory(files)
        val kctforkWorkingDir = workingDir ?: Files.createTempDirectory("kettle-compile-files").toFile()
        val sourcesDir = kctforkWorkingDir.resolve("sources")
        val platformSources = files.filter { ACTUAL_DECLARATION.containsMatchIn(it.toFile().readText()) }
        val commonSources = files - platformSources.toSet()
        val extraArgs = buildList {
            add("-Xreturn-value-checker=check")
            addAll(holdsInContractFlagArgs())
            if (platformSources.isNotEmpty()) {
                add("-Xmulti-platform")
                add(
                    "-Xcommon-sources=" +
                        commonSources.joinToString(",") {
                            sourcesDir.resolve(base.relativize(it).toString()).absolutePath
                        },
                )
            }
        }
        return run(
            files.map { SourceFile.new(base.relativize(it).toString(), it.toFile().readText()) },
            workingDir = kctforkWorkingDir,
            outputDir = outputDir,
            onIrModule = onIrModule,
            extraArgs = extraArgs,
            features = features,
        )
    }

    /** The deepest directory that contains every one of [files]. */
    private fun commonDirectory(files: List<Path>): Path = files.map { it.parent }.reduce { a, b ->
        var common = a
        while (!b.startsWith(common)) common = common.parent
        common
    }

    /** Matches a top-level `actual class`/`fun`/`object`/`interface`/`val`/`var`/`typealias` declaration. */
    private val ACTUAL_DECLARATION = Regex(
        """(?m)^\s*(public\s+|internal\s+|private\s+|protected\s+)?actual\s+""" +
            """(class|fun|object|interface|val|var|typealias|constructor|sealed)\b""",
    )

    private fun run(
        sources: List<SourceFile>,
        workingDir: File?,
        outputDir: File?,
        onIrModule: (IrModuleFragment) -> Unit,
        extraArgs: List<String> = [],
        jvmTarget: String? = null,
        features: KettleFeatures = KettleFeatures.DEFAULT,
    ): KettleCompilationResult {
        val extracted = mutableListOf<KModule>()
        val compilation = KotlinCompilation().apply {
            this.sources = sources
            compilerPluginRegistrars = [
                KettlePluginRegistrar(
                    onModuleExtracted = { extracted.add(it) },
                    configure = { configuration ->
                        if (outputDir != null) {
                            configuration.put(KettleConfigurationKeys.OUTPUT_DIR, outputDir.absolutePath)
                        }
                        configuration.put(KettleConfigurationKeys.FEATURES, features.render())
                    },
                    onIrModule = onIrModule,
                ),
            ]
            commandLineProcessors = [KettleCommandLineProcessor()]
            applyStdlibClasspathOverride()
            messageOutputStream = ByteArrayOutputStream()
            if (workingDir != null) {
                this.workingDir = workingDir
            }
            if (extraArgs.isNotEmpty()) kotlincArguments = kotlincArguments + extraArgs
            // kctfork defaults to an older JVM bytecode target unless explicitly
            // overridden -- kotlinc only emits a real `PermittedSubclasses` attribute (JEP 409) for
            // its own `sealed class` at `-jvm-target 17` or higher, which is exactly the condition
            // that exposes the MODULE_FACADE/sealed-parent conflict this parameter lets a test opt into.
            if (jvmTarget != null) {
                this.jvmTarget = jvmTarget
            }
        }
        return KettleCompilationResult(compilation.compile(), extracted)
    }
}

/**
 * `testKt19`/`testKt20` (build.gradle.kts) set these two system properties to a version-matched
 * `kotlin-stdlib`/`kotlin-reflect` jar; the default `test` task sets neither. kctfork's own
 * `HostEnvironment` scan otherwise always resolves this repo's current-pin stdlib off the host JVM's
 * own classpath regardless of `inheritClassPath`, since that scan runs unconditionally before
 * `inheritClassPath` is even checked -- overriding all five stdlib-family properties (not just
 * `inheritClassPath`) is required.
 *
 * Top-level (not a member of [KettleCompilation]) so any hand-rolled `KotlinCompilation()` in this
 * module's own test sources -- not just [KettleCompilation]'s own `run` -- can apply the identical
 * override, rather than re-implementing it.
 */
internal fun KotlinCompilation.applyStdlibClasspathOverride() {
    val stdlibJar = System.getProperty("kettle.kctfork.stdlibJar")
    inheritClassPath = stdlibJar == null

    if (stdlibJar != null) {
        kotlinStdLibJar = File(stdlibJar)
        kotlinReflectJar = System.getProperty("kettle.kctfork.reflectJar")?.let(::File)
        kotlinStdLibCommonJar = null
        kotlinStdLibJdkJar = null
        kotlinScriptRuntimeJar = null
    }
}

/**
 * `-Xcontext-parameters` when this line's Test task opts into the flag (lines where context parameters are
 * still Preview), otherwise no arguments. Pass it as `extraArgs` for fixtures that use `context(...)` syntax.
 */
internal fun contextParametersFlagArgs(): List<String> =
    if (System.getProperty("kettle.kctfork.contextParametersFlag") == "true") ["-Xcontext-parameters"] else []

/**
 * `-Xallow-holdsin-contract` when this line's Test task opts into the flag (the line whose contracts DSL gates
 * `holdsIn` behind it, which the vendored Arrow sources use), otherwise no arguments.
 */
internal fun holdsInContractFlagArgs(): List<String> =
    if (System.getProperty("kettle.kctfork.holdsInContractFlag") == "true") ["-Xallow-holdsin-contract"] else []
