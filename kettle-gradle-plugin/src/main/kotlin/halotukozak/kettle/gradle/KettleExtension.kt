package halotukozak.kettle.gradle

import halotukozak.kettle.model.KettleFeatures
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import javax.inject.Inject

/**
 * The `kettle { }` block both Kettle plugins read. Applying either plugin, or both, registers it once.
 *
 * ```kotlin
 * kettle {
 *     features {
 *         curriedInline = false
 *     }
 * }
 * ```
 */
public abstract class KettleExtension
    @Inject
    constructor(objects: ObjectFactory) {
        /** The optional parts of the derived surface. Every one is on until a build switches it off. */
        public val features: KettleFeaturesSpec = objects.newInstance(KettleFeaturesSpec::class.java)

        public fun features(action: Action<in KettleFeaturesSpec>) {
            action.execute(features)
        }

        /** The features in [KettleFeatures.render] form: what the compiler plugin option and the consumer flag carry. */
        internal fun renderedFeatures(): Provider<String> = features.curriedInline.map { KettleFeatures(it).render() }

        internal companion object {
            const val NAME: String = "kettle"

            @IgnorableReturnValue
            fun of(project: Project): KettleExtension = project.extensions.findByType(KettleExtension::class.java)
                ?: project.extensions.create(NAME, KettleExtension::class.java)
        }
    }

/** One property per [KettleFeatures] field, each defaulting to [KettleFeatures.DEFAULT]. */
public abstract class KettleFeaturesSpec
    @Inject
    constructor() {
        /**
         * Whether a Kotlin function with a trailing lambda also gets the `inline` second-parameter-list twin, so
         * `body("c") { b => ... }` compiles next to `body("c", b => ...)`. Each twin is one more declaration: about 600 for
         * kotlinx-html, which is roughly 30% more TASTy and 3% more consumer compile time. Switch it off when the Scala
         * code calls such functions only in the flat form.
         */
        public abstract val curriedInline: Property<Boolean>

        init {
            curriedInline.convention(KettleFeatures.DEFAULT.curriedInline)
        }
    }
