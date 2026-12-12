package halotukozak.kettle.model

import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test

class KettlePluginCoordinatesTest {
    @Test
    fun `coordinates are the exact strings the Gradle plugin and the compiler plugin both hardcode`() {
        KettlePluginCoordinates.PLUGIN_ID shouldEqual "com.halotukozak.kettle.kettle-compiler-plugin"
        KettlePluginCoordinates.GROUP_ID shouldEqual "com.halotukozak"
        KettlePluginCoordinates.ARTIFACT_ID shouldEqual "kettle-compiler-plugin"
        KettlePluginCoordinates.EMITTER_ARTIFACT_ID shouldEqual "kettle-tasty-emitter"
        KettlePluginCoordinates.GRADLE_PLUGIN_ID shouldEqual "com.halotukozak.kettle"
        KettlePluginCoordinates.OUTPUT_DIR_OPTION shouldEqual "outputDir"
        KettlePluginCoordinates.FEATURES_OPTION shouldEqual "features"
    }

    @Test
    fun `the compiler plugin id lives under the Gradle plugin id namespace`() {
        KettlePluginCoordinates.PLUGIN_ID shouldStartWith KettlePluginCoordinates.GRADLE_PLUGIN_ID + "."
    }
}
