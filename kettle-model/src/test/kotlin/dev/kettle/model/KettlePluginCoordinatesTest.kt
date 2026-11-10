package dev.kettle.model

import org.junit.jupiter.api.Assertions.assertEquals
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test

class KettlePluginCoordinatesTest {
    @Test
    fun `coordinates are the exact strings the Gradle plugin and the compiler plugin both hardcode`() {
        assertEquals("dev.kettle.kettle-compiler-plugin", KettlePluginCoordinates.PLUGIN_ID)
        assertEquals("dev.kettle", KettlePluginCoordinates.GROUP_ID)
        assertEquals("kettle-compiler-plugin", KettlePluginCoordinates.ARTIFACT_ID)
        assertEquals("kettle-tasty-emitter", KettlePluginCoordinates.EMITTER_ARTIFACT_ID)
        assertEquals("dev.kettle", KettlePluginCoordinates.GRADLE_PLUGIN_ID)
        assertEquals("outputDir", KettlePluginCoordinates.OUTPUT_DIR_OPTION)
    }

    @Test
    fun `the compiler plugin id lives under the Gradle plugin id namespace`() {
        KettlePluginCoordinates.PLUGIN_ID shouldStartWith KettlePluginCoordinates.GRADLE_PLUGIN_ID + "."
    }
}
