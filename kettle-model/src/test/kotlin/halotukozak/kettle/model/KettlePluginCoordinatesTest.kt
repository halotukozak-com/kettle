package halotukozak.kettle.model

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test

class KettlePluginCoordinatesTest {
    @Test
    fun `coordinates are the exact strings the Gradle plugin and the compiler plugin both hardcode`() {
        KettlePluginCoordinates.PLUGIN_ID shouldBe "com.halotukozak.kettle.kettle-compiler-plugin"
        KettlePluginCoordinates.GROUP_ID shouldBe "com.halotukozak"
        KettlePluginCoordinates.ARTIFACT_ID shouldBe "kettle-compiler-plugin"
        KettlePluginCoordinates.EMITTER_ARTIFACT_ID shouldBe "kettle-tasty-emitter"
        KettlePluginCoordinates.GRADLE_PLUGIN_ID shouldBe "com.halotukozak.kettle"
        KettlePluginCoordinates.OUTPUT_DIR_OPTION shouldBe "outputDir"
    }

    @Test
    fun `the compiler plugin id lives under the Gradle plugin id namespace`() {
        KettlePluginCoordinates.PLUGIN_ID shouldStartWith KettlePluginCoordinates.GRADLE_PLUGIN_ID + "."
    }
}
