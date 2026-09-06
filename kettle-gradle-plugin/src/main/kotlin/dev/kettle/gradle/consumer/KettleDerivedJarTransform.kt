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
import java.util.zip.ZipFile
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

        // 24-03: an always-on classifier-resolution root (kotlin-stdlib) for ConsumerMain, threaded by
        // KettleConsumerGradlePlugin. @InputArtifactDependencies carries only COMPILE-scope transitive
        // deps; real Arrow declares kotlin-stdlib as an implementation (runtime-only) dependency, so
        // arrow-core-jvm's derived package facades (which reference kotlin.jvm.functions.FunctionN /
        // kotlin.Unit off Comparison.kt/EitherKt) would otherwise map against an incomplete classpath and
        // emit malformed names that break the consumer's own :compileScala.
        @get:Classpath
        val resolutionClasspath: ConfigurableFileCollection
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

        // Pitfall D (24-RESEARCH.md §2): a real Kotlin runtime jar (kotlin-stdlib and its JDK7/8/common
        // siblings, kotlin-reflect, kotlinx-coroutines-*, org.jetbrains:annotations) HAS @Metadata and IS an
        // MRJAR, so it would otherwise pass carriesKotlinMetadata below and be sent to ConsumerMain --
        // catastrophic (stdlib is huge, full of constructs the front-end refuses, and a Scala 3 consumer
        // never consumes Kotlin stdlib types as native Scala; it stays on the classpath as plain Java
        // interop for kotlin.jvm.internal.Intrinsics etc.). This guard MUST run before the @Metadata check.
        if (isKotlinRuntimeJar(input)) {
            outputs.file(input)
            return
        }

        // The plugin requests dev.kettle.derived=true on the WHOLE compile/runtime classpath, so this
        // transform is asked to run on EVERY jar -- including jars the `scala` plugin itself contributes
        // (scala3-library_3, scala-library) and any plain-Java transitive dependency. CONTEXT.md's locked
        // decision is "no-op silently on any jar with no @Metadata": a jar carrying no Kotlin @Metadata has
        // nothing to derive, and delivery is by SUBSTITUTION, so its derived variant must be the original
        // jar's full contents unchanged. Returning the input file itself is Gradle's documented no-op
        // transform result. (Measured: without this, ConsumerMain aborts on scala3-library_3 with
        // "emitter wrote no runtime-backing sidecar" -- DerivedJarAssembler's Pitfall-1 guard, correct for
        // a Kotlin jar, wrong as a hard error for a non-Kotlin one. Detecting @Metadata here keeps
        // kettle-consumer/src/main byte-unchanged this phase.)
        if (!carriesKotlinMetadata(input)) {
            outputs.file(input)
            return
        }

        val outJar = outputs.file(input.name.removeSuffix(".jar") + "-kettle-derived.jar")
        val classpathRoots =
            (dependencyArtifacts.files + parameters.resolutionClasspath.files)
                .distinct()
                .map { it.absolutePath }
        execOperations.javaexec {
            it.classpath(parameters.toolClasspath)
            it.mainClass.set(CONSUMER_MAIN_CLASS)
            it.args = listOf(input.absolutePath, outJar.absolutePath) + classpathRoots
        } // throws ExecException on non-zero exit -- do not set isIgnoreExitValue (23-RESEARCH.md Q2)
    }

    private fun carriesKotlinMetadata(jar: java.io.File): Boolean {
        if (!jar.isFile) return false
        return ZipFile(jar).use { zip ->
            zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.endsWith(".class") }
                .any { entry ->
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    KOTLIN_METADATA_MARKER.let { marker ->
                        // constant-pool scan: every Kotlin-compiled class file references Lkotlin/Metadata;
                        indexOfBytes(bytes, marker) >= 0
                    }
                }
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    companion object {
        const val CONSUMER_MAIN_CLASS: String = "dev.kettle.consumer.ConsumerMain"
        private val KOTLIN_METADATA_MARKER: ByteArray = "kotlin/Metadata".toByteArray(Charsets.UTF_8)

        // 24-RESEARCH.md §2's filename-prefix half of the denylist. Deliberately includes the
        // subsumed-by-"kotlin-stdlib" jdk7/8/common prefixes verbatim (matches the research citation
        // exactly, harmless redundancy) plus kotlin-reflect / kotlinx-coroutines / org.jetbrains:annotations.
        private val KOTLIN_RUNTIME_JAR_NAME_PREFIXES: List<String> =
            listOf(
                "kotlin-stdlib-jdk7",
                "kotlin-stdlib-jdk8",
                "kotlin-stdlib-common",
                "kotlin-stdlib",
                "kotlin-reflect",
                "kotlinx-coroutines-",
                "annotations-",
            )

        // kotlin-stdlib-2.4.0.jar's manifest carries this line verbatim (Implementation-Title:
        // kotlin-stdlib, Kotlin-Runtime-Component: Main, Kotlin-Version: 2.4) -- stdlib-exclusive, survives
        // a filename rename/relocation (24-RESEARCH.md §2).
        private const val KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX = "Kotlin-Runtime-Component:"
        private const val KOTLIN_MODULE_ENTRY_PREFIX = "META-INF/kotlin-stdlib"
        private const val KOTLIN_MODULE_ENTRY_SUFFIX = ".kotlin_module"

        /**
         * The three-signal Kotlin-runtime-jar denylist (24-RESEARCH.md §2) -- ANY ONE signal alone is
         * sufficient (StdlibPassThroughTest asserts each independently, so a rename alone still trips it):
         * (1) the jar's own filename starts with a known Kotlin-runtime prefix; (2) its
         * META-INF/MANIFEST.MF carries a "Kotlin-Runtime-Component:" line; (3) it contains a
         * META-INF/kotlin-stdlib*.kotlin_module entry. Lives on the companion object (not as a private
         * instance method) so it is directly unit-testable without bootstrapping a Gradle TransformAction
         * instance via ObjectFactory.
         */
        internal fun isKotlinRuntimeJar(jar: java.io.File): Boolean {
            if (!jar.isFile) return false
            if (KOTLIN_RUNTIME_JAR_NAME_PREFIXES.any { jar.name.startsWith(it) }) return true
            return ZipFile(jar).use { zip ->
                val manifestEntry = zip.getEntry("META-INF/MANIFEST.MF")
                val manifestHasMarker =
                    manifestEntry != null &&
                        zip.getInputStream(manifestEntry).use { it.readBytes() }
                            .toString(Charsets.UTF_8)
                            .lineSequence()
                            .any { it.startsWith(KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX) }
                manifestHasMarker ||
                    zip.entries().asSequence().any { entry ->
                        entry.name.startsWith(KOTLIN_MODULE_ENTRY_PREFIX) &&
                            entry.name.endsWith(KOTLIN_MODULE_ENTRY_SUFFIX)
                    }
            }
        }
    }
}
