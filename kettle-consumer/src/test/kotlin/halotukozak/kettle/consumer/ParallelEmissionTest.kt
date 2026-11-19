package halotukozak.kettle.consumer

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.sha256
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pins the parallel per-unit emission: units really are emitted concurrently, and nothing observable
 * (the derived jar, the skip list, the report) depends on the worker count or on completion order.
 */
class ParallelEmissionTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        withClue("kettle.dataEnumSealedFixture.jar is not set") {
            System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private class Outcome(
        val jarSha: String,
        val skipped: List<String>,
        val reportText: String
    )

    @IgnorableReturnValue
    private fun derive(
        plainJar: Path,
        tmp: Path,
        workers: Int,
        beforeEmission: (Scala3SourceUnit) -> Unit = {},
    ): Outcome {
        val result = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp.resolve("work-$workers"),
            outJar = tmp.resolve("derived-$workers.jar"),
            specsFor = { RuntimeBackingSpec.allFor(it) },
            emissionWorkers = workers,
            beforeEmission = beforeEmission,
        )
        val reportText = result.report.toString().replace(tmp.resolve("work-$workers").toString(), "WORK")
        return Outcome(sha256(Files.readAllBytes(result.jar)), result.skipped, reportText)
    }

    @Test
    fun `with several workers at least two units are inside emission at the same time`(
        @TempDir tmp: Path,
    ) {
        val active = AtomicInteger()
        val maxActive = AtomicInteger()
        val twoArrived = CountDownLatch(2)

        derive(dataEnumSealedFixtureJar, tmp, workers = 4) {
            val now = active.incrementAndGet()
            maxActive.accumulateAndGet(now, ::maxOf)
            twoArrived.countDown()
            twoArrived.await(300, TimeUnit.MILLISECONDS)
            active.decrementAndGet()
        }

        withClue({ "observed concurrency ${maxActive.get()}" }) {
            maxActive.get() shouldBeGreaterThanOrEqualTo 2
        }
    }

    @Test
    fun `fixture derivation is identical for 1, 2, 4 and 8 workers`(
        @TempDir tmp: Path,
    ) {
        val outcomes = [1, 2, 4, 8].map { derive(dataEnumSealedFixtureJar, tmp, it) }
        outcomes.map { it.jarSha }.toSet() shouldHaveSize 1
        outcomes.map { it.skipped }.toSet() shouldHaveSize 1
        outcomes.map { it.reportText }.toSet() shouldHaveSize 1
    }

    @Test
    fun `stdlib derivation is identical for 1, 2, 4 and 8 workers`(
        @TempDir tmp: Path,
    ) {
        val outcomes = [1, 2, 4, 8].map { derive(kotlinStdlibJar, tmp, it) }
        withClue({ "jar digests ${outcomes.map { it.jarSha }}" }) {
            outcomes.map { it.jarSha }.toSet() shouldHaveSize 1
        }
        outcomes.map { it.skipped }.toSet() shouldHaveSize 1
        outcomes.map { it.reportText }.toSet() shouldHaveSize 1
    }

    @Test
    fun `a failing middle unit gives the same single skip entry for every worker count`(
        @TempDir tmp: Path,
    ) {
        val names = mutableListOf<String>()
        derive(dataEnumSealedFixtureJar, tmp, workers = 1) { names += it.rootName.toString() }
        val victim = names[names.size / 2]

        val skips = [1, 2, 4, 8].map { workers ->
            derive(dataEnumSealedFixtureJar, tmp, workers) {
                if (it.rootName.toString() == victim) throw IllegalArgumentException("injected failure")
            }.skipped
        }

        skips.toSet() shouldHaveSize 1
        skips.first().filter { it.contains("emission failed") } shouldHaveSize 1
        skips.first().first { it.contains("emission failed") } shouldContain victim
    }

    private class InjectedError : Error("injected error")

    @Test
    fun `an Error from one unit's emission escapes assemble`(
        @TempDir tmp: Path,
    ) {
        for (workers in [1, 4]) {
            shouldThrow<InjectedError> {
                derive(dataEnumSealedFixtureJar, tmp, workers) { throw InjectedError() }
            }
            tmp.resolve("derived-$workers.jar").shouldNotExist()
        }
    }

    @Test
    fun `a throwing spec function still escapes assemble with its own type and message`(
        @TempDir tmp: Path,
    ) {
        val thrown = shouldThrow<IllegalStateException> {
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = [kotlinStdlibJar],
                workRoot = tmp.resolve("work"),
                outJar = tmp.resolve("derived.jar"),
                specsFor = { error("spec computation failed") },
                emissionWorkers = 4,
            )
        }
        thrown.message.orEmpty() shouldContain "spec computation failed"
        tmp.resolve("derived.jar").shouldNotExist()
    }
}
