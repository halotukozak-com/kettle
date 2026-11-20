package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Derives the pinned `arrow-functions` jar, whose `partiallyNEffect` helpers take suspend function types with
 * 22 parameters (23 including the continuation). Kotlin lowers a function type above arity 22 to the single
 * vararg `kotlin.jvm.functions.FunctionN`, so scalac must not be asked to resolve a numbered `Function23`.
 * Other causes are not asserted.
 */
class ArrowFunctionArityProofTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `arrow-functions has no member whose function type is above arity 22 and unresolved`(
        @TempDir tmp: Path
    ) {
        val probeFiles = System
            .getProperty("kettle.arrowCensus.arrow-functions.files")
            .shouldNotBeNull()
            .split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { Path.of(it) }
        val jar = probeFiles.single { it.fileName.toString().startsWith("arrow-functions-") }
        val classpath = probeFiles - jar + listOf(kettleRuntimeJar)
        val derived = DerivedJarAssembler
            .assemble(jar, classpath, tmp.resolve("work"), tmp.resolve("derived.jar"))
            .jar

        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        members.shouldNotBeEmpty()
        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        println("[ArrowFunctionArityProofTest]\n${report.summary()}")
        report.failed.forEach {
            println("[ArrowFunctionArityProofTest] FAILED ${it.member} [${it.cause}] ${it.detail}")
        }

        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
        report.ok.any { "partially22Effect" in it.member } shouldBe true
        report.failed.none { "Function23" in it.detail } shouldBe true
    }
}
