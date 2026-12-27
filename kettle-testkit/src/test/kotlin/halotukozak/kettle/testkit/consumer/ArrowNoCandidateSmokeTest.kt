package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceSmoke
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Packages of real Arrow jars that have nothing the smoke can call, pinned by name with the reason read from the
 * derived output: an annotation-only facade, a facade whose only members are reified functions, derived as inline methods the smoke does not call, and a
 * package whose only class is an interface.
 */
class ArrowNoCandidateSmokeTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private fun noCandidates(artifact: String, tmp: Path): Map<String, String> {
        val files = System
            .getProperty("kettle.arrowCensus.$artifact.files")
            .shouldNotBeNull()
            .split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { Path.of(it) }
        val jar = files.single { it.fileName.toString().startsWith("$artifact-jvm-") }
        val classpath = files - jar + listOf(kettleRuntimeJar)
        val derived = DerivedJarAssembler
            .assemble(jar, classpath, tmp.resolve("work"), tmp.resolve("$artifact-derived.jar"))
            .jar
        return DerivedSurfaceSmoke.survey(derived, classpath).noCandidateReasons
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `arrow-platform has no callable member in its annotation-only test package`(
        @TempDir tmp: Path,
    ) {
        val reasons = noCandidates("arrow-platform", tmp)

        reasons.keys shouldContainExactly ["arrow.platform.test"]
        reasons.getValue("arrow.platform.test") shouldContain "no-public-callable-member"
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `arrow-raise-ktor-server-resources has only reified members, derived as inline methods, in its single package`(
        @TempDir tmp: Path,
    ) {
        val reasons = noCandidates("arrow-raise-ktor-server-resources", tmp)

        reasons.keys shouldContainExactly ["arrow.raise.ktor.server.resources"]
        reasons.getValue("arrow.raise.ktor.server.resources") shouldContain "inline-function"
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `arrow-raise-ktor-server routing package holds only an interface`(
        @TempDir tmp: Path,
    ) {
        val reasons = noCandidates("arrow-raise-ktor-server", tmp)

        reasons.keys shouldContainExactly ["arrow.raise.ktor.server.routing"]
        reasons.getValue("arrow.raise.ktor.server.routing") shouldContain "interface-or-trait-only"
    }
}
