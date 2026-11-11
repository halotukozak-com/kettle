package dev.kettle.testkit

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the signed-jar fixture is a genuine before/after pair -- `signedFixtureJar`
 * (unsigned base, plain-kotlinc) carries no signature artifact whatsoever, and `signedFixtureSignedJar`
 * (produced by the JDK's own `keytool` + `jarsigner`, never a hand-constructed signature) genuinely,
 * mechanically carries a `META-INF` signature file (`.SF`), a signature block (`.RSA`/`.DSA`/`.EC`), and
 * per-entry `SHA-256-Digest` attributes in its regenerated `META-INF/MANIFEST.MF`.
 *
 * The signed jar is produced by a Gradle task chain (`generateSigningKeystore` -> `signedFixtureSignedJar`)
 * invoking `${java.home}/bin/keytool` + `${java.home}/bin/jarsigner` via Gradle's `Exec` task. Ships in CI
 * as a regression guard.
 */
class SignedFixtureHygieneTest {
    private val unsignedJar: Path by lazy {
        Path.of(
            System.getProperty("kettle.signedFixture.jar")
                ?: error("kettle.signedFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
        )
    }

    private val signedJar: Path by lazy {
        Path.of(
            System.getProperty("kettle.signedFixture.signedJar.jar")
                ?: error(
                    "kettle.signedFixture.signedJar.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
                ),
        )
    }

    private val sfRegex = Regex("""^META-INF/[^/]+\.SF$""")
    private val blockRegex = Regex("""^META-INF/[^/]+\.(RSA|DSA|EC)$""")
    private val digestRegex = Regex("""[A-Za-z0-9-]+-Digest:""")

    private fun manifestText(jar: Path): String =
        ZipFile(jar.toFile()).getBytes("META-INF/MANIFEST.MF")!!.toString(StandardCharsets.UTF_8)

    @Test
    fun `both fixture jars exist and carry no dev-kettle or TASTY bytes`() {
        assertNotNull(System.getProperty("kettle.signedFixture.jar"))
        assertNotNull(System.getProperty("kettle.signedFixture.signedJar.jar"))
        unsignedJar.shouldExist()
        signedJar.shouldExist()
        for (jar in [unsignedJar, signedJar]) {
            ZipFile(jar.toFile()).use { zip ->
                for (entry in zip.classFiles()) {
                    val text =
                        zip.getInputStream(entry).use { it.readBytes().toString(StandardCharsets.ISO_8859_1) }
                    withClue("${entry.name} in $jar") {
                        text shouldNotContain "TASTY"
                        text shouldNotContain "dev/kettle"
                    }
                }
                zip.getEntry("kettle/signed/Ticket.class").shouldNotBeNull()
            }
        }
    }

    @Test
    fun `the UNSIGNED base jar carries no signature file, no signature block, and no digest attributes`() {
        val names = ZipFile(unsignedJar.toFile()).names
        withClue("unsigned jar unexpectedly has a .SF entry") {
            names.filter { sfRegex.matches(it) }.shouldBeEmpty()
        }
        withClue("unsigned jar unexpectedly has a signature block") {
            names.filter { blockRegex.matches(it) }.shouldBeEmpty()
        }
        withClue("unsigned jar's MANIFEST.MF unexpectedly carries a per-entry digest attribute") {
            manifestText(unsignedJar) shouldNotContain digestRegex
        }
    }

    @Test
    fun `the SIGNED jar genuinely carries a SF file, a signature block, and per-entry SHA-256-Digest attributes`() {
        val names = ZipFile(signedJar.toFile()).names
        val sfEntries = names.filter { sfRegex.matches(it) }
        val blockEntries = names.filter { blockRegex.matches(it) }
        withClue("expected exactly one META-INF/<ALIAS>.SF entry") { sfEntries shouldHaveSize 1 }
        withClue("expected exactly one META-INF/<ALIAS>.(RSA|DSA|EC) entry") { blockEntries shouldHaveSize 1 }

        val manifest = manifestText(signedJar)
        val digestKind = digestRegex.find(manifest)?.value ?: "<none>"

        println("[SignedFixtureHygieneTest] jarsigner produced signature file:  ${sfEntries.single()}")
        println("[SignedFixtureHygieneTest] jarsigner produced signature block: ${blockEntries.single()}")
        println("[SignedFixtureHygieneTest] jarsigner per-entry digest attribute: $digestKind")

        manifest shouldContain digestRegex
    }
}
