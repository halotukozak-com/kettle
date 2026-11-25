package halotukozak.kettle.consumer

import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The Compile and Runtime scopes of one sbt or Mill evaluation can both miss the cache for the same jar and
 * derive it at the same moment into different output files. Both results must be identical.
 */
class ConcurrentSameJarDerivationTest {
    private val fixtureJar: Path = Path.of(
        withClue("kettle.dataEnumSealedFixture.jar is not set") {
            System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    fun `two simultaneous derivations of one jar produce byte-identical jars and equal outcomes`(
        @TempDir tmp: Path,
    ) {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val results = ["compile", "runtime"].map { scope ->
                val work = Files.createDirectories(tmp.resolve(scope))
                pool.submit<DerivedJarAssembler.DerivedJar> {
                    start.await()
                    DerivedJarAssembler.assemble(
                        plainJar = fixtureJar,
                        classpath = [kotlinStdlibJar],
                        workRoot = work,
                        outJar = work.resolve("derived-$scope.jar"),
                    )
                }
            }
            start.countDown()
            val (compile, runtime) = results.map { it.get(120, TimeUnit.SECONDS) }

            Files.readAllBytes(compile.jar).toList() shouldEqual Files.readAllBytes(runtime.jar).toList()
            compile.skipped shouldEqual runtime.skipped
            compile.frontEndDiagnostics shouldEqual runtime.frontEndDiagnostics
            compile.mapperUnsupported shouldEqual runtime.mapperUnsupported
            val compilePatched = compile.patchedRelativeTo(tmp.resolve("compile"))
            compilePatched shouldEqual runtime.patchedRelativeTo(tmp.resolve("runtime"))
        } finally {
            pool.shutdownNow()
        }
    }

    private fun DerivedJarAssembler.DerivedJar.patchedRelativeTo(root: Path): List<String> =
        report.patched.map { root.relativize(it).toString().substringAfter('/') }.sorted()
}
