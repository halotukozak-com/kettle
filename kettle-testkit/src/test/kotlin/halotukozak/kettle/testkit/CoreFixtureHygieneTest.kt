package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the core-surface fixture jar (`kettle.core.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built jar that structurally carries every construct the classifier resolver, extractor,
 * and differential tests depend on it having.
 */
class CoreFixtureHygieneTest {
    private val coreFixtureJarPath: Path by lazy {
        val raw = withClue("kettle.coreFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.coreFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    @Test
    fun `the core fixture jar exists and contains no dev-kettle entry`() {
        System.getProperty("kettle.coreFixture.jar").shouldNotBeNull()
        coreFixtureJarPath.shouldExist()
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
        }
    }

    @Test
    fun `no class in the core fixture jar was produced by Kettle`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            val classEntries = names.filter { it.endsWith(".class") }
            classEntries.shouldNotBeEmpty()
            for (entryName in classEntries) {
                val bytes = zip.getBytes(entryName).shouldNotBeNull()
                val text = bytes.toString(StandardCharsets.ISO_8859_1)
                text shouldBeFreeOfKettleMarkers entryName
            }
        }
    }

    @Test
    fun `the four locked rung-3 constructs are structurally present`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names shouldContain "kettle/core/Point.class"
            names shouldContain "kettle/core/Crate.class"
            names shouldContain "kettle/core/Sink.class"
            names shouldContain "kettle/core/Registry.class"
            names shouldContain $$"kettle/core/Widget$Companion.class"
        }
    }

    @Test
    fun `the multifile facade shape is real, not simulated`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val names = zip.names
            names shouldContain "kettle/core/Utils.class"
            val partNames = names.filter { Regex("""^kettle/core/Utils__.+\.class$""").matches(it) }
            partNames shouldHaveSize 2
        }
    }

    @Test
    fun `Greeter is an interface and EnglishGreeter is not`() {
        ZipFile(coreFixtureJarPath.toFile()).use { zip ->
            val greeterBytes = withClue("Greeter.class not found in jar") {
                zip.getBytes("kettle/core/Greeter.class").shouldNotBeNull()
            }
            val greeterAccess = ClassReader(greeterBytes).access
            (greeterAccess and Opcodes.ACC_INTERFACE) shouldNotEqual 0

            val implBytes = withClue("EnglishGreeter.class not found in jar") {
                zip.getBytes("kettle/core/EnglishGreeter.class").shouldNotBeNull()
            }
            val implAccess = ClassReader(implBytes).access
            (implAccess and Opcodes.ACC_INTERFACE) shouldEqual 0
        }
    }
}
