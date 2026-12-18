package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * The published `respondOrRaise` of arrow-raise-ktor-server has two reified overloads. The one that only calls the
 * overload taking a `TypeInfo` derives; the one that wraps the body in `withError` is not a pure delegation and
 * stays refused.
 */
class ArrowRespondOrRaiseDerivationTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the plain respondOrRaise derives as a KType variant with its default bridge and the errorResponse one stays refused`(
        @TempDir tmp: Path,
    ) {
        val files = System
            .getProperty("kettle.arrowCensus.arrow-raise-ktor-server.files")
            .shouldNotBeNull()
            .split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { Path.of(it) }
        val jar = files.single { it.fileName.toString().startsWith("arrow-raise-ktor-server-jvm-") }
        val derived = DerivedJarAssembler
            .assemble(jar, files - jar + listOf(kettleRuntimeJar), tmp.resolve("work"), tmp.resolve("derived.jar"))

        val refused = derived.mapperUnsupported.filter { it.declarationName.toString().endsWith("respondOrRaise") }
        refused.size shouldBe 1
        refused.single().reason.toString() shouldContain "reified type parameter"
        derived.skipped.shouldBeEmpty()
        val facade = ZipFile(derived.jar.toFile()).use { zip ->
            zip
                .getInputStream(zip.getEntry("arrow/raise/ktor/server/response/RespondOrRaise\$package\$.class"))
                .readBytes()
        }
        String(facade, Charsets.ISO_8859_1) shouldContain "respondOrRaise\$default"
    }
}
