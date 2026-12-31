package halotukozak.kettle.gradle

import halotukozak.kettle.model.KettlePluginCoordinates
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.file.Directory
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.JavaExec
import org.gradle.jvm.tasks.Jar
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import org.jetbrains.kotlin.gradle.tasks.KotlinCompileTool
import java.io.File
import java.util.Properties

/**
 * Applies Kettle's Kotlin compiler plugin to every JVM Kotlin compilation in a project, and makes the
 * `.tasty` files it emits visible to `scalac`.
 *
 * Two halves, split across the bytecode boundary:
 *  1. **During compilation** — the compiler plugin runs inside `IrGenerationExtension.generate`, before any
 *     `.class` exists. It writes `<Root>.tasty` and authors the class files kotlinc never produces
 *     (`Solo$.class`, `Tops$package.class`). It is put on kotlinc's classpath by the Kotlin Gradle Plugin
 *     itself, from [getPluginArtifact]'s Maven coordinate — this module has no code dependency on it.
 *  2. **After compilation** — `kettleAttachTasty<Compilation>` runs `TastyAttributionPass` over the same
 *     directory, patching the class files kotlinc did write with the `TASTY`/`Scala` attributes. Without
 *     that, scalac 3.3.8 silently ignores every `.tasty` — no error, the file is just never opened.
 */
internal class KettleGradlePlugin : KotlinCompilerPluginSupportPlugin {
    /**
     * Registers the `kettle { }` extension so a build script can switch features before any compilation exists.
     * Every other piece of wiring is per-compilation and happens in [applyToCompilation], which the Kotlin Gradle
     * Plugin calls for each compilation [isApplicable] accepts — including when this plugin is applied before the
     * Kotlin plugin itself.
     */
    override fun apply(target: Project) {
        KettleExtension.of(target)
    }

    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean =
        kotlinCompilation.platformType == KotlinPlatformType.jvm

    override fun getCompilerPluginId(): String = KettlePluginCoordinates.PLUGIN_ID

    override fun getPluginArtifact(): SubpluginArtifact = SubpluginArtifact(
        KettlePluginCoordinates.GROUP_ID,
        KettlePluginCoordinates.ARTIFACT_ID,
        KETTLE_VERSION,
    )

    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        // The compile task's own destination directory, not KotlinCompilationOutput.classesDirs: it is a
        // single directory and it is exactly where kotlinc's .class files land, which is what
        // "a .tasty alongside the normal .class output" means.
        val destinationDir: Provider<Directory> = kotlinCompilation.compileTaskProvider.flatMap { task ->
            (task as KotlinCompileTool).destinationDirectory
        }

        registerAttributionTask(kotlinCompilation, destinationDir)

        // No OUTPUT_DIR_OPTION here: destinationDirectory is one of compileKotlin's own OUTPUT properties,
        // and Gradle refuses to let a task's own input (pluginOptions) be computed from that same task's
        // own output before the task has run — a real GradleRunner build fails with "Querying the mapped
        // value ... before task ':compileKotlin' has completed is not supported".
        // KettleTastyPipeline.resolveOutputDir() already falls back to JVMConfigurationKeys.OUTPUT_DIRECTORY,
        // which kotlinc sets from its own `-d` argument (wired from this exact destinationDirectory by the
        // Kotlin Gradle Plugin) — so the fallback alone is sufficient and carries no self-reference problem,
        // since the compiler plugin reads it from inside kotlinc's own process, after compileKotlin's inputs
        // are already resolved.
        // Only a build that switched a feature off carries the option, so the default build's task inputs are unchanged.
        return KettleExtension.of(kotlinCompilation.project).renderedProjectFeatures().map { rendered ->
            if (rendered.isEmpty()) [] else [SubpluginOption(KettlePluginCoordinates.FEATURES_OPTION, rendered)]
        }
    }

    /**
     * Registers the post-compile attribution task and wires it into the compilation's `classes` task.
     *
     * `finalizedBy` would be wrong: Gradle orders a finalizer after the finalized task but not against
     * tasks that *depend* on it, so `jar` could legally package unattributed class files. Depending on it
     * from [KotlinCompilation.compileAllTaskName] gives one unambiguous chain
     * `compileKotlin -> kettleAttachTastyMain -> classes -> jar`.
     *
     * Run out of process because `TastyAttributionPass` reads TASTY headers with `dotty.tools.tasty`, and
     * dragging `tasty-core`/`scala3-library` onto every consumer's buildscript classpath to do that would
     * be a poor trade. `TastyAttributionMain` exists for exactly this.
     */
    private fun registerAttributionTask(kotlinCompilation: KotlinCompilation<*>, destinationDir: Provider<Directory>) {
        val project = kotlinCompilation.project
        // Not kotlinCompilation.disambiguatedName: for the plain kotlin("jvm") plugin's single implicit
        // target, KotlinTarget.disambiguationClassifier is null, and upstream's implementation builds the
        // name with a raw StringBuilder.append(String?) — Java's null-to-"null" string coercion turns that
        // into "nullMain", not "main". Multiplatform targets still disambiguate correctly since a non-null
        // classifier is used as-is.
        val classifier = kotlinCompilation.target.disambiguationClassifier.orEmpty()
        val taskName = ATTRIBUTION_TASK_PREFIX + classifier +
            kotlinCompilation.name.replaceFirstChar { it.uppercase() }
        if (taskName in project.tasks.names) return

        val toolClasspath = project.configurations.detachedConfiguration(
            project.dependencies.create(
                KettlePluginCoordinates.GROUP_ID + ":" +
                    KettlePluginCoordinates.EMITTER_ARTIFACT_ID + ":" + KETTLE_VERSION,
            ),
        )

        // The project's toolchain may be older than the Java Kettle is built for (a library targeting Java 8, say),
        // so the tool runs on the Java version that runs Gradle itself, not on the toolchain JavaExec would pick.
        val gradleJavaLauncher = project.extensions.getByType(JavaToolchainService::class.java).launcherFor {
            it.languageVersion.set(JavaLanguageVersion.of(JavaVersion.current().majorVersion))
        }

        val dependencies = kotlinCompilation.compileDependencyFiles

        // kotlinx.atomicfu moves kotlinc's output to a directory of its own and rewrites it into the one that is packaged. The
        // rewrite resolves every supertype of every class, so class files already patched with Scala supertypes would fail it;
        // the pass runs on the rewritten classes instead.
        val atomicfuTransform = project.tasks.named { it == atomicfuTransformName(classifier, kotlinCompilation) }
        // The rewrite also loads the supertypes of the classes it meets in the dependencies, which Kettle has patched with Scala
        // ones, so the Scala library has to be on its classpath. The task type is not on this plugin's classpath, hence reflection.
        atomicfuTransform.configureEach { transform ->
            transform.doFirst {
                val read = transform.javaClass.getMethod("getClassPath")
                val write = transform.javaClass.getMethod("setClassPath", FileCollection::class.java)
                write.invoke(transform, (read.invoke(transform) as FileCollection) + toolClasspath)
            }
        }
        val classesDir: Provider<File> = project.provider {
            val transform = atomicfuTransform.singleOrNull()
            if (transform == null) destinationDir.get().asFile else transform.outputs.files.singleFile
        }

        val attribution = project.tasks.register(taskName, JavaExec::class.java) { task ->
            task.group = "kettle"
            task.description = "Attaches TASTy attributes to the class files beside Kettle-emitted .tasty output"
            task.dependsOn(kotlinCompilation.compileTaskProvider, atomicfuTransform)
            task.classpath = toolClasspath
            task.javaLauncher.set(gradleJavaLauncher)
            task.mainClass.set(TASTY_ATTRIBUTION_MAIN_CLASS)
            // The dependencies go through a file: a real project's classpath does not fit on a command line.
            val classpathFile = task.temporaryDir.resolve("dependencies.txt")
            task.inputs.files(dependencies).withPropertyName("dependencies")
            // The Kotlin compiler of the build is listed first: kotlinc's own coroutine transformer is run from the
            // first compiler jar, so a compiler among the project's own dependencies must not win over it.
            val compilerFiles: FileCollection = kotlinCompilerFiles(project)
            task.inputs.files(compilerFiles).withPropertyName("kotlinCompiler")
            task.doFirst {
                val jars = compilerFiles.files + dependencies.files
                classpathFile.writeText(jars.joinToString("\n") { it.absolutePath })
            }
            task.argumentProviders.add(
                CommandLineArgumentProvider {
                    ["--classpath-file", classpathFile.absolutePath, classesDir.get().absolutePath]
                },
            )
            // The pass is idempotent by construction (it skips already-attributed class files), so always
            // running it is cheap and it must run even when the compile task was UP-TO-DATE or restored
            // from the build cache — in both cases the .class files on disk may be unattributed.
            task.outputs.upToDateWhen { false }
        }

        // The transform itself depends on the compilation's classes task, so that one cannot wait for the attribution; the jar does,
        // and only the main compilation is packaged. Which case applies is decided when the task graph is built, once the build has
        // registered every task.
        val hasTransform = project.provider { !atomicfuTransform.isEmpty() }
        val isMain = kotlinCompilation.name == KotlinCompilation.MAIN_COMPILATION_NAME
        project.tasks.named(kotlinCompilation.compileAllTaskName).configure { classes ->
            classes.dependsOn(project.provider { if (hasTransform.get()) emptyList() else listOf(attribution) })
        }
        if (isMain) {
            project.tasks.withType(Jar::class.java).configureEach { jar ->
                jar.dependsOn(project.provider { if (hasTransform.get()) listOf(attribution) else emptyList() })
            }
        }
    }

    private fun atomicfuTransformName(classifier: String, kotlinCompilation: KotlinCompilation<*>): String =
        "transform" + classifier.replaceFirstChar { it.uppercase() } +
            kotlinCompilation.name.replaceFirstChar { it.uppercase() } + "Atomicfu"

    companion {
        public const val TASTY_ATTRIBUTION_MAIN_CLASS: String =
            "halotukozak.kettle.emitter.classfile.TastyAttributionMain"
        private const val KOTLIN_COMPILER_CONFIGURATION: String = "kotlinCompilerClasspath"

        private fun kotlinCompilerFiles(project: Project): FileCollection {
            val compiler: Configuration? = project.configurations.findByName(KOTLIN_COMPILER_CONFIGURATION)
            return if (compiler == null) project.files() else project.files(compiler)
        }

        public const val ATTRIBUTION_TASK_PREFIX: String = "kettleAttachTasty"
        public const val VERSION_RESOURCE: String = "/halotukozak/kettle/gradle/kettle-version.properties"

        /** This plugin's own version, which is also the version of the compiler plugin it pulls in. */
        public val KETTLE_VERSION: String by lazy {
            val properties = Properties()
            val stream = KettleGradlePlugin::class.java.getResourceAsStream(VERSION_RESOURCE) ?: error(
                "Kettle: $VERSION_RESOURCE is missing from the plugin jar — the kettleVersionResource " +
                    "task did not run before processResources",
            )
            stream.use { properties.load(it) }
            properties.getProperty("version") ?: error("Kettle: $VERSION_RESOURCE has no 'version' key")
        }
    }
}
