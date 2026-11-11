package dev.kettle.gradle

import dev.kettle.model.KettlePluginCoordinates
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import java.util.Properties

class KettleGradlePluginTest {
    private val expectedVersion: String = requireNotNull(System.getProperty("kettle.version")) {
        "kettle.version system property is not set — see tasks.test in kettle-gradle-plugin/build.gradle.kts"
    }

    @Test
    fun `the compiler plugin id is the shared constant, not a literal`() {
        KettleGradlePlugin().getCompilerPluginId() shouldBe KettlePluginCoordinates.PLUGIN_ID
    }

    @Test
    fun `the plugin artifact is the published compiler plugin coordinate at this build's version`() {
        val artifact = KettleGradlePlugin().getPluginArtifact()
        artifact.groupId shouldBe "dev.kettle"
        artifact.artifactId shouldBe "kettle-compiler-plugin"
        artifact.version shouldBe expectedVersion
    }

    @Test
    fun `the generated version resource ships inside the plugin jar`() {
        val stream = KettleGradlePlugin::class.java
            .getResourceAsStream(KettleGradlePlugin.VERSION_RESOURCE)
        val resource = withClue("${KettleGradlePlugin.VERSION_RESOURCE} missing from the runtime classpath") {
            stream.shouldNotBeNull()
        }
        val properties = Properties().also { p -> resource.use { p.load(it) } }
        properties.getProperty("version") shouldBe expectedVersion
    }

    @Test
    fun `the gradle plugin descriptor is generated for exactly GRADLE_PLUGIN_ID`() {
        val descriptor = javaClass.getResource(
            "/META-INF/gradle-plugins/${KettlePluginCoordinates.GRADLE_PLUGIN_ID}.properties",
        )
        val descriptorUrl = withClue(
            "no descriptor for id '${KettlePluginCoordinates.GRADLE_PLUGIN_ID}' — the gradlePlugin { } " +
                "block in build.gradle.kts has drifted from KettlePluginCoordinates.GRADLE_PLUGIN_ID",
        ) {
            descriptor.shouldNotBeNull()
        }
        val properties = Properties().also { p -> descriptorUrl.openStream().use { p.load(it) } }
        properties.getProperty("implementation-class") shouldBe "dev.kettle.gradle.KettleGradlePlugin"
    }

    @Test
    fun `applying the plugin without the Kotlin plugin present registers nothing and does not throw`() {
        val project = ProjectBuilder.builder().build()
        val tasksBefore = project.tasks.names.toSet()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        project.plugins.hasPlugin(KettleGradlePlugin::class.java).shouldBeTrue()
        withClue("all wiring must be per-compilation; apply() must not register tasks") {
            project.tasks.names.toSet() shouldBe tasksBefore
        }
    }
}
