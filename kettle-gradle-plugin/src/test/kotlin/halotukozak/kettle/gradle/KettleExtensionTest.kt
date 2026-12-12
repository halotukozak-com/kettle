package halotukozak.kettle.gradle

import halotukozak.kettle.model.KettleFeatures
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test

class KettleExtensionTest {
    @Test
    fun `the producer plugin registers the kettle extension with every feature on`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.findByType(KettleExtension::class.java).shouldNotBeNull()
        extension.features.curriedInline.get() shouldEqual KettleFeatures.DEFAULT.curriedInline
        extension.renderedFeatures().get() shouldEqual ""
    }

    @Test
    fun `the consumer plugin registers the same extension`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("java")
        project.pluginManager.apply(KettleConsumerGradlePlugin::class.java)
        project.extensions.findByType(KettleExtension::class.java).shouldNotBeNull()
    }

    @Test
    fun `both plugins on one project share one extension`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("java")
        project.pluginManager.apply(KettleConsumerGradlePlugin::class.java)
        val first = project.extensions.getByType(KettleExtension::class.java)
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        project.extensions.getByType(KettleExtension::class.java) shouldEqual first
    }

    @Test
    fun `switching curriedInline off renders the compiler option value and the consumer flag value`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.getByType(KettleExtension::class.java)
        extension.features { it.curriedInline.set(false) }
        extension.renderedFeatures().get() shouldEqual "curriedInline=false"
        KettleFeatures.parse(extension.renderedFeatures().get()) shouldEqual KettleFeatures(curriedInline = false)
    }
}
