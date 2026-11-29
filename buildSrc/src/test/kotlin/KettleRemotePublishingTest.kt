import kotlin.test.Test
import kotlin.test.assertEquals

class KettleRemotePublishingTest {
    private val credentials = mapOf("mavenCentralUsername" to "user", "mavenCentralPassword" to "token")

    @Test
    fun `an upload may run when the release version, the flag and every credential are present`() {
        val blockers = remoteUploadBlockers(releaseVersion = "1.0.0", remoteFlag = "true", credentials)
        assertEquals(emptyList<String>(), blockers)
    }

    @Test
    fun `a missing release version blocks the upload`() {
        val blockers = remoteUploadBlockers(releaseVersion = null, remoteFlag = "true", credentials)
        assertEquals(listOf("-PreleaseVersion"), blockers)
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
            listOf("-Pkettle.publish.remote=true", "mavenCentralUsername", "mavenCentralPassword"),
            remoteUploadBlockers(
                releaseVersion = "1.0.0",
                remoteFlag = null,
                credentials = mapOf("mavenCentralUsername" to null, "mavenCentralPassword" to " "),
            ),
        )
    }

    @Test
    fun `the skip message names every missing guard`() {
        assertEquals(
            "Remote upload skipped, missing: -Pkettle.publish.remote=true, mavenCentralPassword",
            remoteUploadSkipMessage(listOf("-Pkettle.publish.remote=true", "mavenCentralPassword")),
        )
    }
}
