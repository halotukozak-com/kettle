package halotukozak.kettle.gradle

import halotukozak.kettle.consumer.support.MissingRuntimeWarning
import halotukozak.kettle.gradle.consumer.KettleDerivedJarTransform
import halotukozak.kettle.gradle.consumer.KettleDoctorTask
import halotukozak.kettle.gradle.consumer.libraryCoordinatesByFile
import halotukozak.kettle.model.KettlePluginCoordinates
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.attributes.Attribute
import org.gradle.api.plugins.scala.ScalaPluginExtension
import org.gradle.api.tasks.scala.ScalaCompile
import java.util.Properties

/**
 * The `com.halotukozak.kettle.consumer` plugin — a plain `Plugin<Project>`, NOT a `KotlinCompilerPluginSupportPlugin`,
 * applied by a Scala 3 project that depends on a Kettle-built Kotlin library. Delivers the derived
 * (TASTY-carrying) jar to `compileClasspath`/`runtimeClasspath` via a Gradle artifact transform
 * ([KettleDerivedJarTransform]) keyed on a dedicated custom attribute, never a same-value `jar`->`jar`
 * `artifactType` self-transform — the latter never fires, since Gradle's variant selection always prefers
 * the zero-length, untransformed match when the requested and natural attribute values are identical.
 *
 * If no `scala` plugin is ever applied, this plugin is inert — the attribute is still registered on the
 * schema/artifactTypes, but nothing ever requests it on a configuration, so the transform never runs for
 * such a project.
 */
internal class KettleConsumerGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val kettleDerived = Attribute.of(KETTLE_DERIVED_ATTRIBUTE_NAME, Boolean::class.javaObjectType)
        val toolClasspath = project.configurations.detachedConfiguration(
            project.dependencies.create("${KettlePluginCoordinates.GROUP_ID}:kettle-consumer:$KETTLE_VERSION"),
        )

        // An always-on kotlin-stdlib classifier-resolution root for KettleDerivedJarTransform.
        // A real published Kotlin library (Arrow) declares kotlin-stdlib as an implementation dependency,
        // so it is absent from @InputArtifactDependencies (compile scope only) -- and the derived package
        // facades reference kotlin.jvm.functions.FunctionN / kotlin.Unit. Any stdlib resolves those stable
        // names; pin to the version this plugin was built with (KETTLE_KOTLIN_VERSION) for determinism.
        val resolutionClasspath = project.configurations.detachedConfiguration(
            project.dependencies.create("org.jetbrains.kotlin:kotlin-stdlib:$KETTLE_KOTLIN_VERSION"),
        )

        val scalaVersionProvider = project.provider {
            project.extensions
                .findByType(ScalaPluginExtension::class.java)
                ?.scalaVersion
                ?.orNull ?: "unknown"
        }

        val extension = KettleExtension.of(project)
        val libraryFeatures = extension.renderedLibraryOverrides()
        val libraryCoordinates = project.provider {
            project.libraryCoordinatesByFile(kettleDerived, libraryFeatures.get().keys)
        }

        project.dependencies.attributesSchema { it.attribute(kettleDerived) }
        project.dependencies.artifactTypes.getByName(ArtifactTypeDefinition.JAR_TYPE) {
            it.attributes.attribute(kettleDerived, false)
        }
        project.dependencies.registerTransform(KettleDerivedJarTransform::class.java) { spec ->
            spec.from
                .attribute(kettleDerived, false)
                .attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
            spec.to
                .attribute(kettleDerived, true)
                .attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
            spec.parameters { params ->
                params.kettleVersion.set(KETTLE_VERSION)
                params.scalaVersion.set(scalaVersionProvider)
                params.globalFeatures.set(extension.renderedGlobalOverrides())
                params.libraryFeatures.set(libraryFeatures)
                params.libraryCoordinates.set(libraryCoordinates)
                params.toolClasspath.from(toolClasspath)
                params.resolutionClasspath.from(resolutionClasspath)
            }
        }

        // The read-only kettleDoctor task -- never resolves halotukozak.kettle.derived=true, so registering it
        // never triggers KettleDerivedJarTransform.
        val kettleDoctor = project.tasks.register("kettleDoctor", KettleDoctorTask::class.java) { task ->
            task.group = "help"
            task.description = "Prints would-substitute/would-skip decisions for the compile and runtime classpaths."
            task.kettleVersion.set(KETTLE_VERSION)
            task.scalaVersion.set(scalaVersionProvider)
        }

        // Both compileClasspath AND runtimeClasspath -- each Configuration has its own independent
        // requested-attribute set, and setting one does NOT propagate to the other. If no `scala` plugin is
        // ever applied, this callback simply never fires (inert, not an error) -- withId is lazy regardless
        // of apply order.
        project.plugins.withId("scala") {
            project.tasks.withType(ScalaCompile::class.java).configureEach { task ->
                task.doFirst {
                    val files = (it as ScalaCompile).classpath.files.toList()
                    MissingRuntimeWarning.of(files, KETTLE_VERSION)?.let(it.logger::warn)
                }
            }
            for (name in ["compileClasspath", "runtimeClasspath"]) {
                project.configurations.named(name) { config ->
                    config.attributes { it.attribute(kettleDerived, true) }
                }
            }
            kettleDoctor.configure { task ->
                task.compileEntries.from(
                    project.configurations.named("compileClasspath").map { config ->
                        config.incoming
                            .artifactView { view ->
                                view.attributes { it.attribute(kettleDerived, false) }
                            }.files
                    },
                )
                task.runtimeEntries.from(
                    project.configurations.named("runtimeClasspath").map { config ->
                        config.incoming
                            .artifactView { view ->
                                view.attributes { it.attribute(kettleDerived, false) }
                            }.files
                    },
                )
            }
        }
    }

    companion {
        /** Shared, literal string: the nested test fixtures' generated build scripts reference this
         *  SAME name textually to build an equal `Attribute.of(...)` for the substitution negative
         *  control -- Gradle compares attributes by name+type, not object identity. */
        public const val KETTLE_DERIVED_ATTRIBUTE_NAME: String = "halotukozak.kettle.derived"

        // Deliberately NOT KettleGradlePlugin.KETTLE_VERSION: KettleGradlePlugin implements
        // KotlinCompilerPluginSupportPlugin (kotlin-gradle-plugin-api, compileOnly on this module), so
        // merely REFERENCING that class from here forces the JVM to load and verify it -- which throws
        // NoClassDefFoundError the moment a project applies com.halotukozak.kettle.consumer WITHOUT also applying the
        // Kotlin JVM plugin (exactly a Scala-only consumer, this plugin's whole reason to exist). Reading
        // the SAME version-resource file (kettleVersionResource writes it once, into the one jar both
        // plugin classes ship in) through an independent lazy property avoids ever loading
        // KettleGradlePlugin's class from this one.
        private const val VERSION_RESOURCE: String = "/halotukozak/kettle/gradle/kettle-version.properties"

        private val versionProperties: Properties by lazy {
            val properties = Properties()
            val stream = KettleConsumerGradlePlugin::class.java.getResourceAsStream(VERSION_RESOURCE)
                ?: error(
                    "Kettle: $VERSION_RESOURCE is missing from the plugin jar — the kettleVersionResource " +
                        "task did not run before processResources",
                )
            stream.use { properties.load(it) }
            properties
        }

        public val KETTLE_VERSION: String by lazy {
            versionProperties.getProperty("version")
                ?: error("Kettle: $VERSION_RESOURCE has no 'version' key")
        }

        /** The Kotlin version this plugin was built with — used only to pin the always-on
         *  kotlin-stdlib classifier-resolution root for [KettleDerivedJarTransform]. */
        public val KETTLE_KOTLIN_VERSION: String by lazy {
            versionProperties.getProperty("kotlinVersion")
                ?: error("Kettle: $VERSION_RESOURCE has no 'kotlinVersion' key")
        }
    }
}
