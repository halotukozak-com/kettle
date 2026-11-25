package halotukozak.kettle.testkit

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * `kettle-testkit:test` itself depends on `project(":kettle-runtime")`, which puts `kettle-runtime`'s own
 * derived `kotlin-stdlib-derived.jar` on this module's own test classpath alongside the real published
 * `kotlin-stdlib` jar. [ConsumerJarOracle.kotlinStdlibJar] must still resolve the real one.
 */
class ConsumerJarOracleKotlinStdlibJarTest {
    private fun sha256(path: Path): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))
        return digest.toHexString()
    }

    private fun classpathEntries(): List<Path> = System
        .getProperty("java.class.path")
        .orEmpty()
        .split(File.pathSeparator)
        .filter { it.isNotBlank() }
        .map { Path.of(it) }

    private val realStdlibShape = Regex("^kotlin-stdlib-[0-9]+\\.[0-9]+\\.[0-9]+(-[A-Za-z0-9.]+)?\\.jar$")

    @Test
    fun `the test classpath also carries kettle-runtime's derived stdlib jar`() {
        val stdlibEntries = classpathEntries().filter { it.fileName.toString().startsWith("kotlin-stdlib") }
        stdlibEntries.shouldExist { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
    }

    @Test
    fun `kotlinStdlibJar is the real published kotlin-stdlib jar by sha256, not the derived copy`() {
        val derivedEntry = classpathEntries().single { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
        val koinFiles = withClue(
            "kettle.koinCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.koinCoreJvm.files").shouldNotBeNull()
        }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }
        val reference = koinFiles.single { realStdlibShape.matches(it.fileName.toString()) }

        val resolved = ConsumerJarOracle.kotlinStdlibJar
        val resolvedHash = sha256(resolved)
        val referenceHash = sha256(reference)
        val derivedHash = sha256(derivedEntry)
        println("resolved: $resolved")
        println("reference: $reference")
        println("resolvedHash: $resolvedHash")
        println("referenceHash: $referenceHash")
        println("derivedHash: $derivedHash")

        resolved.fileName.toString() shouldMatch realStdlibShape
        withClue("expected ${resolved.fileName} to match the real stdlib jar ${reference.fileName} by sha256") {
            resolvedHash shouldEqual referenceHash
        }
        withClue("expected ${resolved.fileName} to differ from kotlin-stdlib-derived.jar by sha256") {
            resolvedHash shouldNotEqual derivedHash
        }
    }
}
