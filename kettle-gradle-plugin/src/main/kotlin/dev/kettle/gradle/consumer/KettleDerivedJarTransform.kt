package dev.kettle.gradle.consumer

import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.InputArtifactDependencies
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.FileCollection
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.CompileClasspath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * The out-of-process delivery mechanism (DELIVER-01): shells out to `dev.kettle.consumer.ConsumerMain`
 * via [ExecOperations] so `tasty-core`/`kotlin-metadata-jvm`/ASM never land on the consumer build's own
 * buildscript/runtime classpath — mirroring [dev.kettle.gradle.KettleGradlePlugin]'s
 * `registerAttributionTask` out-of-process discipline (23-RESEARCH.md Q2, measured).
 *
 * Registered against a dedicated `dev.kettle.derived` custom attribute (never a same-value `jar`→`jar`
 * `artifactType` self-transform, which 23-RESEARCH.md Q1 measured as never firing) by
 * [dev.kettle.gradle.KettleConsumerGradlePlugin].
 *
 * `@CacheableTransform` + [PathSensitivity.NONE] on the input artifact + `@Classpath`/`@CompileClasspath`
 * normalization on the dependency parameters/artifacts is what additionally lets Gradle's transform
 * identity (input content hash + these `@Input`/`@Nested` parameters) be shared via the remote build
 * cache (DELIVER-02) — the local, same-machine transform cache already applies unconditionally.
 */
@CacheableTransform
abstract class KettleDerivedJarTransform : TransformAction<KettleDerivedJarTransform.Parameters> {
    interface Parameters : TransformParameters {
        @get:Input
        val kettleVersion: Property<String>

        @get:Input
        val scalaVersion: Property<String>

        @get:Classpath
        val toolClasspath: ConfigurableFileCollection
    }

    @get:PathSensitive(PathSensitivity.NONE)
    @get:InputArtifact
    abstract val inputArtifact: Provider<FileSystemLocation>

    // The resolved artifact's OWN transitive dependencies (e.g. kotlin-stdlib for a fixture that needs
    // it) -- passed through to ConsumerMain's [classpathRoot...] varargs for supertype/classifier
    // resolution, mirroring DerivedJarAssembler.assemble's classpath parameter. Not directly measured by
    // 23-RESEARCH.md's minimal probe; a planning-time extension of the measured pattern -- Task 2's
    // sanity probe is the first real check that this resolves to a sane, non-empty file collection.
    @get:CompileClasspath
    @get:InputArtifactDependencies
    abstract val dependencyArtifacts: FileCollection

    @get:Inject
    abstract val execOperations: ExecOperations

    override fun transform(outputs: TransformOutputs) {
        val input = inputArtifact.get().asFile
        val outJar = outputs.file(input.name.removeSuffix(".jar") + "-kettle-derived.jar")
        val classpathRoots = dependencyArtifacts.files.map { it.absolutePath }
        execOperations.javaexec {
            it.classpath(parameters.toolClasspath)
            it.mainClass.set(CONSUMER_MAIN_CLASS)
            it.args = listOf(input.absolutePath, outJar.absolutePath) + classpathRoots
        } // throws ExecException on non-zero exit -- do not set isIgnoreExitValue (23-RESEARCH.md Q2)
    }

    companion object {
        const val CONSUMER_MAIN_CLASS: String = "dev.kettle.consumer.ConsumerMain"
    }
}
