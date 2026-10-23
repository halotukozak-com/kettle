package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Drives the REAL `kettle-consumer` production [DerivedJarAssembler] (never a hand-built stand-in) over
 * the plain, un-Kettle'd `extContextFixture` jar. The round-trip proofs for the plain extension function,
 * the context-parameter function (both call styles), and the extension operator (both call styles) live
 * as `consumerFixtures/extctx-*` folders (see `ConsumerFixtureFactoryTest`); this class keeps only the
 * whole-fixture assembly check, which also carries the zero-runtime-backing-skip assertion the migrated
 * `Point.doubled()` test used to make on its own.
 *
 * **Two genuine measured findings, both real Scala 3 semantics rather than Kettle bugs, corrected at each
 * fixture's own call site rather than in any production code:**
 *  1. A real top-level Kotlin extension function/operator maps to a genuine Scala 3 top-level `extension`
 *     member (not a class member of the receiver) — like any Scala 3 extension method, dot-syntax
 *     (`point.doubled()`) needs the extension method itself in scope (`import kettle.extctx.doubled` /
 *     `import kettle.extctx.plus`), exactly as dotc's own "could be made available as an extension method"
 *     diagnostic suggests when the import is missing. This is standard Scala 3 extension-method resolution,
 *     not a representability gap — `CoreSurfaceProofTest.sum()` never exercised this path because that
 *     fixture's `sum()` is a genuine Kotlin class MEMBER, not an extension function.
 *  2. Kotlin context parameters map to a LEADING Scala 3 `using` clause (`KotlinToScala3Mapper`'s own
 *     comment) — the real emitted signature is `def weight(using logger: Logger)(x: Int): Int`. The
 *     EXPLICIT call-site form must therefore match clause order: `weight(using myLogger)(5)`, not
 *     `weight(5)(using myLogger)` (the latter fails: Scala eagerly tries to auto-fill the leading `using`
 *     clause via implicit search the moment it sees the first argument list).
 */
class ExtensionContextParamProofTest {
    private val extContextFixtureJar: Path = Path.of(
        System.getProperty("kettle.extContextFixture.jar")
            ?: error("kettle.extContextFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    @Test
    fun `the derived jar assembles from the real front-end with zero front-end diagnostics and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = extContextFixtureJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(
            d.frontEndDiagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean ext-context fixture, got: ${d.frontEndDiagnostics}",
        )
        assertTrue(
            d.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${d.skipped}",
        )

        println("[ExtensionContextParamProofTest] TastyAttributionPass.Report for the whole ext-context fixture:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  created=${d.report.created.map { it.fileName }}")
        println("  alreadyAttributed=${d.report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
    }
}
