import kotlin.test.Test
import kotlin.test.assertEquals

class KettleRemotePublishingTest {
    private val credentials = mapOf("centralPortalUsername" to "user", "centralPortalPassword" to "token")

    @Test
    fun `an upload may run when the release version, the flag and every credential are present`() {
        assertEquals(emptyList<String>(), remoteUploadBlockers(releaseVersion = "1.0.0", remoteFlag = "true", credentials))
    }

    @Test
    fun `a missing release version blocks the upload`() {
        assertEquals(listOf("-PreleaseVersion"), remoteUploadBlockers(releaseVersion = null, remoteFlag = "true", credentials))
    }

    @Test
    fun `only the literal value true enables the remote flag`() {
        assertEquals(
            listOf("-Pkettle.publish.remote=true"),
            remoteUploadBlockers(releaseVersion = "1.0.0", remoteFlag = "yes", credentials),
        )
    }

    @Test
    fun `absent and blank credentials are reported by name`() {
        assertEquals(
            listOf("-Pkettle.publish.remote=true", "centralPortalUsername", "centralPortalPassword"),
            remoteUploadBlockers(
                releaseVersion = "1.0.0",
                remoteFlag = null,
                credentials = mapOf("centralPortalUsername" to null, "centralPortalPassword" to " "),
            ),
        )
    }

    @Test
    fun `the skip message names every missing guard`() {
        assertEquals(
            "Remote upload skipped, missing: -Pkettle.publish.remote=true, centralPortalPassword",
            remoteUploadSkipMessage(listOf("-Pkettle.publish.remote=true", "centralPortalPassword")),
        )
    }
}
