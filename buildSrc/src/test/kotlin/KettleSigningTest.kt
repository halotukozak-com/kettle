import kotlin.test.Test
import kotlin.test.assertEquals

class KettleSigningTest {
    @Test
    fun `nothing is missing when both the key and its password are set`() {
        assertEquals(emptyList<String>(), missingSigningProperties(key = "key", password = "secret"))
    }

    @Test
    fun `an absent key is reported by its property name`() {
        assertEquals(listOf("signingInMemoryKey"), missingSigningProperties(key = null, password = "secret"))
    }

    @Test
    fun `a blank value counts as missing`() {
        assertEquals(
            listOf("signingInMemoryKey", "signingInMemoryKeyPassword"),
            missingSigningProperties(key = " ", password = ""),
        )
    }

    @Test
    fun `the failure message names every missing property and where it is read from`() {
        assertEquals(
            "Signing a release needs signingInMemoryKeyPassword " +
                "(set ORG_GRADLE_PROJECT_signingInMemoryKeyPassword in the environment)",
            missingSigningMessage(listOf("signingInMemoryKeyPassword")),
        )
    }
}
