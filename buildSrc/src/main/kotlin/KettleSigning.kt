import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.the
import org.gradle.kotlin.dsl.withType
import org.gradle.plugins.signing.Sign
import org.gradle.plugins.signing.SigningExtension

private const val KEY_PROPERTY = "signingInMemoryKey"
private const val PASSWORD_PROPERTY = "signingInMemoryKeyPassword"

/** The names of the signing properties that are absent or blank. */
fun missingSigningProperties(key: String?, password: String?): List<String> =
    listOf(KEY_PROPERTY to key, PASSWORD_PROPERTY to password)
        .filter { (_, value) -> value.isNullOrBlank() }
        .map { (name, _) -> name }

fun missingSigningMessage(missing: List<String>): String =
    "Signing a release needs ${missing.joinToString()} " +
        "(set ${missing.joinToString { "ORG_GRADLE_PROJECT_$it" }} in the environment)"

/**
 * Signs every publication of a release build with an armored key read from the environment.
 *
 * Snapshot builds do not apply the signing plugin at all, so a key left in the environment never signs them.
 * A release build without the key still configures, so tasks that do not sign keep working; the sign tasks
 * fail with a message naming the missing properties.
 */
fun Project.configureKettleSigning() {
    if (findTypedProperty<String>("releaseVersion") == null) return
    apply(plugin = "signing")
    val key = findTypedProperty<String>(KEY_PROPERTY)
    val password = findTypedProperty<String>(PASSWORD_PROPERTY)
    val missing = missingSigningProperties(key, password)
    configure<SigningExtension> {
        if (missing.isEmpty()) useInMemoryPgpKeys(key, password)
        sign(the<PublishingExtension>().publications)
    }
    if (missing.isNotEmpty()) {
        val message = missingSigningMessage(missing)
        tasks.withType<Sign>().configureEach {
            doFirst { throw GradleException(message) }
        }
    }
}
