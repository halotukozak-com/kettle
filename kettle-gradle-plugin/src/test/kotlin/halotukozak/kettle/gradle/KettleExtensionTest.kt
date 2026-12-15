package halotukozak.kettle.gradle

import halotukozak.kettle.model.KettleFeatures
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test

class KettleExtensionTest {
    @Test
    fun `the producer plugin registers the kettle extension with every feature on`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.findByType(KettleExtension::class.java).shouldNotBeNull()
        extension.settings().resolve() shouldEqual KettleFeatures.DEFAULT
        extension.renderedProjectFeatures().get() shouldEqual ""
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
    fun `switching suspendLambdaOverloads on renders the compiler option value`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.getByType(KettleExtension::class.java)
        extension.features { it.suspendLambdaOverloads.set(true) }
        extension.renderedProjectFeatures().get() shouldEqual "suspendLambdaOverloads=true"
        KettleFeatures.parse(extension.renderedProjectFeatures().get()) shouldEqual
            KettleFeatures(suspendLambdaOverloads = true)
    }

    @Test
    fun `switching curriedInline on renders the compiler option value and the consumer flag value`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.getByType(KettleExtension::class.java)
        extension.features { it.curriedInline.set(true) }
        extension.renderedProjectFeatures().get() shouldEqual "curriedInline=true"
        KettleFeatures.parse(extension.renderedProjectFeatures().get()) shouldEqual
            KettleFeatures(curriedInline = true)
    }

    @Test
    fun `a library block overrides the global setting and the project path keeps the global one`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.getByType(KettleExtension::class.java)
        extension.features { it.curriedInline.set(true) }
        extension.library("org.example:lib") { it.features { spec -> spec.curriedInline.set(false) } }

        extension.settings().resolve("org.example:lib") shouldEqual KettleFeatures(curriedInline = false)
        extension.settings().resolve("org.example:other") shouldEqual KettleFeatures(curriedInline = true)
        extension.renderedProjectFeatures().get() shouldEqual "curriedInline=true"
        extension.renderedGlobalOverrides().get() shouldEqual "curriedInline=true"
        extension.renderedLibraryOverrides().get() shouldEqual mapOf("org.example:lib" to "curriedInline=false")
    }

    @Test
    fun `a library block that sets nothing is left out of the rendered libraries`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.getByType(KettleExtension::class.java)
        extension.library("org.example:lib") { }
        extension.renderedLibraryOverrides().get() shouldEqual emptyMap()
    }

    @Test
    fun `a library coordinate with a version or without an artifact is refused with the expected shape`() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        val extension = project.extensions.getByType(KettleExtension::class.java)
        for (bad in listOf("org.example:lib:1.0", "org.example", ":lib", "")) {
            shouldThrow<IllegalArgumentException> { extension.library(bad) { } }
                .message
                .orEmpty() shouldContain "'group:artifact' without a version"
        }
    }
}
