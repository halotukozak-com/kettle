package halotukozak.kettle.gradle.consumer

import halotukozak.kettle.consumer.support.KotlinJarClassifier
import halotukozak.kettle.model.KettleFeatureSettings
import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.InputArtifactDependencies
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.FileCollection
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.CompileClasspath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

/**
 * Shells out to `halotukozak.kettle.consumer.ConsumerMain` via [ExecOperations] so `tasty-core`/
 * `kotlin-metadata-jvm`/ASM never land on the consumer build's own buildscript/runtime classpath --
 * mirroring [halotukozak.kettle.gradle.KettleGradlePlugin]'s `registerAttributionTask` out-of-process
 * discipline.
 *
 * Registered against a dedicated `halotukozak.kettle.derived` custom attribute (a same-value `jar`->`jar`
 * `artifactType` self-transform never fires) by [halotukozak.kettle.gradle.KettleConsumerGradlePlugin].
 *
 * `@CacheableTransform` + [PathSensitivity.NONE] on the input artifact + `@Classpath`/`@CompileClasspath`
 * normalization on the dependency parameters/artifacts lets Gradle's transform identity (input content
 * hash + these `@Input`/`@Nested` parameters) be shared via the remote build cache -- the local,
 * same-machine transform cache already applies unconditionally.
 */
@CacheableTransform
internal abstract class KettleDerivedJarTransform : TransformAction<KettleDerivedJarTransform.Parameters> {
    public interface Parameters : TransformParameters {
        @get:Input
        public val kettleVersion: Property<String>

        @get:Input
        public val scalaVersion: Property<String>

        /** The global `kettle { features { } }` entries, in [halotukozak.kettle.model.KettleFeatureOverrides.render] form. */
        @get:Input
        public val globalFeatures: Property<String>

        /** Each `library(...)` block's own entries, by `group:artifact`. */
        @get:Input
        public val libraryFeatures: MapProperty<String, String>

        /** The `group:artifact` of each jar that has a `library(...)` block, by jar file name. */
        @get:Input
        public val libraryCoordinates: MapProperty<String, String>

        @get:Classpath
        public val toolClasspath: ConfigurableFileCollection

        // An always-on classifier-resolution root (kotlin-stdlib) for ConsumerMain, threaded by
        // KettleConsumerGradlePlugin. @InputArtifactDependencies carries only COMPILE-scope transitive
        // deps; a runtime-only kotlin-stdlib dependency (as real Arrow declares it) would otherwise leave
        // derived package facades referencing kotlin.jvm.functions.FunctionN / kotlin.Unit mapped against
        // an incomplete classpath, emitting malformed names that break the consumer's own :compileScala.
        @get:Classpath
        public val resolutionClasspath: ConfigurableFileCollection
    }

    @get:PathSensitive(PathSensitivity.NONE)
    @get:InputArtifact
    public abstract val inputArtifact: Provider<FileSystemLocation>

    // The resolved artifact's OWN transitive dependencies (e.g. kotlin-stdlib for a fixture that needs
    // it) -- passed through to ConsumerMain's [classpathRoot...] varargs for supertype/classifier
    // resolution, mirroring DerivedJarAssembler.assemble's classpath parameter.
    @get:CompileClasspath
    @get:InputArtifactDependencies
    public abstract val dependencyArtifacts: FileCollection

    @get:Inject
    public abstract val execOperations: ExecOperations

    override fun transform(outputs: TransformOutputs) {
        val input = inputArtifact.get().asFile

        // A real Kotlin runtime jar (kotlin-stdlib and its JDK7/8/common siblings, kotlin-reflect,
        // org.jetbrains:annotations) HAS @Metadata and IS an MRJAR, so it would
        // otherwise pass KotlinJarClassifier.carriesKotlinMetadata below and be sent to ConsumerMain --
        // catastrophic (stdlib is huge, full of constructs the front-end refuses, and a Scala 3 consumer
        // never consumes Kotlin stdlib types as native Scala; it stays on the classpath as plain Java
        // interop for kotlin.jvm.internal.Intrinsics etc.). This guard MUST run before the @Metadata check.
        when {
            KotlinJarClassifier.isKotlinRuntimeJar(input) -> outputs.file(input)

            // The plugin requests halotukozak.kettle.derived=true on the WHOLE compile/runtime classpath, so this
            // transform is asked to run on EVERY jar -- including jars the `scala` plugin itself contributes
            // (scala3-library_3, scala-library) and any plain-Java transitive dependency. A jar carrying no
            // Kotlin @Metadata has nothing to derive, and delivery is by SUBSTITUTION, so its derived variant
            // must be the original jar's full contents unchanged; returning the input file itself is Gradle's
            // documented no-op transform result. Without this check, ConsumerMain aborts on scala3-library_3
            // ("emitter wrote no runtime-backing sidecar" -- DerivedJarAssembler's Pitfall-1 guard is correct
            // for a Kotlin jar but wrong as a hard error for a non-Kotlin one).
            !KotlinJarClassifier.carriesKotlinMetadata(input) -> outputs.file(input)

            else -> {
                val outJar = outputs.file(input.name.removeSuffix(".jar") + "-kettle-derived.jar")
                val classpathRoots = dependencyArtifacts.files
                    .plus(parameters.resolutionClasspath.files)
                    .distinct()
                    .map { it.absolutePath }
                execOperations.javaexec {
                    it.classpath(parameters.toolClasspath)
                    it.mainClass.set(CONSUMER_MAIN_CLASS)
                    it.args = featuresFlag(input) + listOf(input.absolutePath, outJar.absolutePath) + classpathRoots
                } // throws ExecException on non-zero exit -- do not set isIgnoreExitValue}
            }
        }
    }

    /** The `--features` argument for [jar]: its library's own setting over the global one, nothing when all defaults. */
    private fun featuresFlag(jar: File): List<String> {
        val features = KettleFeatureSettings
            .parse(parameters.globalFeatures.get(), parameters.libraryFeatures.get())
            .resolve(parameters.libraryCoordinates.get()[jar.name])
        return features
            .render()
            .takeIf(String::isNotEmpty)
            ?.let { listOf("--features=$it") }
            .orEmpty()
    }

    companion {
        public const val CONSUMER_MAIN_CLASS: String = "halotukozak.kettle.consumer.ConsumerMain"
    }
}
