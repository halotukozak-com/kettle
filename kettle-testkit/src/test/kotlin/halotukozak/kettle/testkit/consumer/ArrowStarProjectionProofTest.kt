package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Derives the pinned `arrow-core-jackson` and `arrow-core-jackson2` jars, whose Java signatures are full of
 * star-projected `ValueDeserializer<?>` / `ValueSerializer<?>` types, and checks that scalac no longer rejects a
 * member because a star-projected argument was dropped (missing type parameter, or an unapplied type inside an
 * inferred type). Other causes are not asserted.
 */
class ArrowStarProjectionProofTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private fun census(artifact: String): List<Path> = System
        .getProperty("kettle.arrowCensus.$artifact.files")
        .shouldNotBeNull()
        .split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map { Path.of(it) }

    private fun assertNoDroppedStar(artifact: String, tmp: Path) {
        val census = census(artifact)
        val jar = census.single { it.fileName.toString().startsWith("$artifact-") }
        val classpath = census - jar + listOf(kettleRuntimeJar)
        val derived = DerivedJarAssembler
            .assemble(jar, classpath, tmp.resolve("work"), tmp.resolve("$artifact-derived.jar"))
            .jar

        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        members.shouldNotBeEmpty()
        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        println("[ArrowStarProjectionProofTest] $artifact\n${report.summary()}")
        report.failed.forEach {
            println("[ArrowStarProjectionProofTest] FAILED ${it.member} [${it.cause}] ${it.detail}")
        }

        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
        report.failuresByCause shouldNotContainKey "E056 Syntax Error"
        report.failuresByCause shouldNotContainKey "E141 Type Error"
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `arrow-core-jackson keeps the arity of star-projected Java types`(
        @TempDir tmp: Path
    ) = assertNoDroppedStar("arrow-core-jackson", tmp)

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `arrow-core-jackson2 keeps the arity of star-projected Java types`(
        @TempDir tmp: Path
    ) = assertNoDroppedStar("arrow-core-jackson2", tmp)
}
