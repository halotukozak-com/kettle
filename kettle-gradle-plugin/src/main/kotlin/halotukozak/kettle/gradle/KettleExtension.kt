package halotukozak.kettle.gradle

import halotukozak.kettle.model.KettleFeatureOverrides
import halotukozak.kettle.model.KettleFeatureSettings
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import javax.inject.Inject

/**
 * The `kettle { }` block both Kettle plugins read. Applying either plugin, or both, registers it once.
 *
 * ```kotlin
 * kettle {
 *     features { curriedInline = true }
 *     library("org.jetbrains.kotlinx:kotlinx-html-jvm") {
 *         features { curriedInline = false }
 *     }
 * }
 * ```
 *
 * `features` is the global setting. A `library` block overrides it for one dependency on the consumer path, keyed by
 * `group:artifact`. The author-side plugin derives the project's own code and uses the global setting only.
 */
public abstract class KettleExtension
    @Inject
    constructor(
        private val objects: ObjectFactory,
        private val providers: ProviderFactory,
    ) {
        /** The global features: unset ones stay at their default. */
        public val features: KettleFeaturesSpec = objects.newInstance(KettleFeaturesSpec::class.java)

        private val libraries: MutableMap<String, KettleLibrarySpec> = linkedMapOf()

        public fun features(action: Action<in KettleFeaturesSpec>) {
            action.execute(features)
        }

        /**
         * Overrides the global features for the dependency [coordinates] (`group:artifact`, no version). A coordinate that
         * matches no dependency on the compile or runtime classpath is reported with a warning when the classpath resolves.
         */
        public fun library(coordinates: String, action: Action<in KettleLibrarySpec>) {
            require(COORDINATES.matches(coordinates)) {
                "kettle: library('$coordinates') must be 'group:artifact' without a version"
            }
            action.execute(libraries.getOrPut(coordinates) { objects.newInstance(KettleLibrarySpec::class.java) })
        }

        internal fun settings(): KettleFeatureSettings = KettleFeatureSettings(
            global = features.overrides(),
            libraries = libraries.mapValues { (_, library) -> library.features.overrides() },
        )

        /** What the project's own derivation uses, in [halotukozak.kettle.model.KettleFeatures.render] form. */
        internal fun renderedProjectFeatures(): Provider<String> = providers.provider { settings().resolve().render() }

        /** The global entries as the consumer transform carries them, in [KettleFeatureOverrides.render] form. */
        internal fun renderedGlobalOverrides(): Provider<String> = providers.provider { features.overrides().render() }

        /** Each library's own entries; a library that sets nothing is left out. */
        internal fun renderedLibraryOverrides(): Provider<Map<String, String>> = providers.provider {
            libraries
                .mapValues { (_, library) -> library.features.overrides().render() }
                .filterValues(String::isNotEmpty)
        }

        internal companion object {
            const val NAME: String = "kettle"

            private val COORDINATES: Regex = Regex("[^:\\s]+:[^:\\s]+")

            @IgnorableReturnValue
            fun of(project: Project): KettleExtension = project.extensions.findByType(KettleExtension::class.java)
                ?: project.extensions.create(NAME, KettleExtension::class.java)
        }
    }

/** The settings of one `library(...)` block. */
public abstract class KettleLibrarySpec
    @Inject
    constructor(objects: ObjectFactory) {
        public val features: KettleFeaturesSpec = objects.newInstance(KettleFeaturesSpec::class.java)

        public fun features(action: Action<in KettleFeaturesSpec>) {
            action.execute(features)
        }
    }

/** One property per [halotukozak.kettle.model.KettleFeatures] field. A property nobody sets means "no opinion". */
public abstract class KettleFeaturesSpec
    @Inject
    constructor() {
        /**
         * Whether a Kotlin function with a trailing lambda also gets the `inline` second-parameter-list twin, so
         * `body("c") { b => ... }` compiles next to `body("c", b => ...)`. Each twin is one more declaration: about 560 for
         * kotlinx-html. Switch it off when the Scala
         * code calls such functions only in the flat form. On unless set.
         */
        public abstract val curriedInline: Property<Boolean>

        /**
         * Whether a Kotlin function with a `suspend (A) -> R` parameter also gets an `inline` overload taking
         * `A => Suspend[R]`, so `flow.map(_ * 2)` compiles next to the literal `Function2` form. Off unless set.
         */
        public abstract val suspendLambdaOverloads: Property<Boolean>

        /**
         * Whether a Kotlin `@JvmInline value class` of a supported shape (non-generic, top-level, no supertype,
         * primitive underlying value) is derived as a Scala `AnyVal` class. Every library whose signatures name such a
         * class needs the same setting. Off unless set.
         */
        public abstract val valueClassAnyVal: Property<Boolean>

        internal fun overrides(): KettleFeatureOverrides = KettleFeatureOverrides(
            curriedInline = curriedInline.orNull,
            suspendLambdaOverloads = suspendLambdaOverloads.orNull,
            valueClassAnyVal = valueClassAnyVal.orNull,
        )
    }
