package dev.kettle.gradle

import dev.kettle.model.KettlePluginCoordinates
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Properties

class KettleGradlePluginTest {
    private val expectedVersion: String =
        requireNotNull(System.getProperty("kettle.version")) {
            "kettle.version system property is not set — see tasks.test in kettle-gradle-plugin/build.gradle.kts"
        }

    @Test
    fun `the compiler plugin id is the shared constant, not a literal`() {
        assertEquals(KettlePluginCoordinates.PLUGIN_ID, KettleGradlePlugin().getCompilerPluginId())
    }

    @Test
    fun `the plugin artifact is the published compiler plugin coordinate at this build's version`() {
        val artifact = KettleGradlePlugin().getPluginArtifact()
        assertEquals("dev.kettle", artifact.groupId)
        assertEquals("kettle-compiler-plugin", artifact.artifactId)
        assertEquals(expectedVersion, artifact.version)
    }

    @Test
    fun `the generated version resource ships inside the plugin jar`() {
        val stream =
            KettleGradlePlugin::class.java
                .getResourceAsStream(KettleGradlePlugin.VERSION_RESOURCE)
        assertNotNull(stream, "${KettleGradlePlugin.VERSION_RESOURCE} missing from the runtime classpath")
        val properties = Properties().also { p -> stream!!.use { p.load(it) } }
        assertEquals(expectedVersion, properties.getProperty("version"))
    }

    @Test
    fun `the gradle plugin descriptor is generated for exactly GRADLE_PLUGIN_ID`() {
        val descriptor =
            javaClass.getResource(
                "/META-INF/gradle-plugins/${KettlePluginCoordinates.GRADLE_PLUGIN_ID}.properties",
            )
        assertNotNull(
            descriptor,
            "no descriptor for id '${KettlePluginCoordinates.GRADLE_PLUGIN_ID}' — the gradlePlugin { } " +
                "block in build.gradle.kts has drifted from KettlePluginCoordinates.GRADLE_PLUGIN_ID",
        )
        val properties = Properties().also { p -> descriptor!!.openStream().use { p.load(it) } }
        assertEquals("dev.kettle.gradle.KettleGradlePlugin", properties.getProperty("implementation-class"))
    }

    @Test
    fun `applying the plugin without the Kotlin plugin present registers nothing and does not throw`() {
        val project = ProjectBuilder.builder().build()
        val tasksBefore = project.tasks.names.toSet()
        project.pluginManager.apply(KettleGradlePlugin::class.java)
        assertTrue(project.plugins.hasPlugin(KettleGradlePlugin::class.java))
        assertEquals(
            tasksBefore,
            project.tasks.names.toSet(),
            "all wiring must be per-compilation; apply() must not register tasks",
        )
    }
}
