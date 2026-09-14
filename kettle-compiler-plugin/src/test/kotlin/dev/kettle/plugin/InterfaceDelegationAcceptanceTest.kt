package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * DELEG-01 (`.planning/REQUIREMENTS.md`): a Kotlin class using interface delegation
 * (`class Store : Repo by backing`) exposes `Repo`'s full surface to a Scala consumer and every delegated
 * member executes correctly. Rung-3 proof — real kotlinc → real Kettle plugin → real scalac → real JVM
 * execution, on both matrix legs, under `-Werror`.
 *
 * **Interface delegation required ZERO Kettle production code** — 12-01's measured verdict
 * (`12-DELEGATION-PROBE.md`, `delegation zero-code: yes`). kotlinc's `DELEGATED_MEMBER` forwarders
 * (`find` / `getCount` / `getCursor` / `setCursor` on `class Store : Repo by b`) are ordinary
 * `IrSimpleFunction`s / `IrProperty`s with real forwarding bodies carrying neither `ACC_SYNTHETIC` nor
 * `ACC_BRIDGE`; they pass `IrModuleExtractor.isEligibleMember()` unchanged, so Kettle sees them as it sees
 * any other member. The synthetic `$$delegate_0` field (holding the backing `Backing` instance) is an
 * `IrField`, dropped by the extractor's `else -> Unit` arm and absent from every emitted `.tasty` (raw
 * ASCII-byte scan, `InterfaceDelegationProbeTest`).
 *
 * "Full surface" (DELEG-01's literal text) is why a delegated method AND a delegated `val` AND a delegated
 * read/write `var` are all exercised, each forwarding to the backing instance and executing to its asserted
 * concrete value; plus `Store` used where a `Repo` is expected (ROADMAP Phase 12 Success Criterion 3).
 *
 * ### Generic-supertype delegation is DEFERRED (finding, 12-03)
 *
 * `12-DELEGATION-PROBE.md` measured `generic-supertype delegation: resolved` — but that verdict was
 * extraction-level only (`InterfaceDelegationProbeTest` checked the extracted `GStore.pick` return type is
 * `kotlin.Int`, and ASM forwarder descriptors; it never round-tripped the generic-supertype TASTY through
 * real scalac). This rung-3 test added `class GBacking : GRepo<Int>` / `class GStore : GRepo<Int> by b`
 * and found real scalac CANNOT read the emitted TASTY: `scala.MatchError: 162` (`APPLIEDtpt`) while
 * unpickling `GStore` / `GBacking` — Kettle's `Scala3TreePickler` emits an APPLIED *class-path mixin
 * parent* (`: GRepo<Int>`) inside-out (`IDENTtpt name APPLIEDtpt(...)` rather than the measured
 * `APPLIEDtpt(IDENTtpt name, args)`). This affects ANY `class X : SomeInterface<Concrete>`, not just
 * delegation — a latent pre-existing pickler gap, NOT introduced by Phase 12, exposed here for the first
 * time. Per `12-CONTEXT.md` ("if it needs real work, refuse the generic-supertype case") and the phase's
 * premise of not touching the risky pickler surface, the generic-supertype case is deferred out of Phase 12
 * (see `deferred-items.md`); DELEG-01's literal requirement — the monomorphic `class Store : Repo by
 * backing` exposing `Repo`'s full surface — is fully proven by the four tests below.
 *
 * The dual-channel assertion pair (`kettleWarnings.isEmpty()` AND `runtimeBacking.skipped.isEmpty()`) at
 * every fixture-emission site is the Phase 11 discipline (`11-01-PLAN.md`). Do not weaken an assertion,
 * drop `-Werror`, or replace `invokeObjectMethod` with a typecheck-only assertion — a red test is a
 * production finding to triage.
 */
class InterfaceDelegationAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            interface Repo {
                fun find(id: Int): String
                val count: Int
                var cursor: Int
            }

            class Backing : Repo {
                override fun find(id: Int): String = "row" + id
                override val count: Int = 3
                override var cursor: Int = 0
            }

            class Store(b: Backing) : Repo by b
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Delegation.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.delegation.$name",
            "run",
        )
    }

    @Test
    fun `a delegated method forwards to the backing instance`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "DelegatedMethod",
                //language=Scala
                """
                package kettle.consumer.delegation
                import kettle.sample.{Backing, Store}

                object DelegatedMethod:
                  def run: String = new Store(new Backing()).find(7)
                """.trimIndent(),
            )
        assertEquals(
            "row7",
            result,
            "expected the delegated find(7) to forward to Backing and return \"row7\"; got: $result",
        )
    }

    @Test
    fun `a delegated val forwards to the backing instance`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "DelegatedVal",
                //language=Scala
                """
                package kettle.consumer.delegation
                import kettle.sample.{Backing, Store}

                object DelegatedVal:
                  def run: Int = new Store(new Backing()).count
                """.trimIndent(),
            )
        assertEquals(3, result, "expected the delegated `val count` to forward to Backing and return 3; got: $result")
    }

    @Test
    fun `a delegated var is both readable and writable through the forwarders`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "DelegatedVar",
                //language=Scala
                """
                package kettle.consumer.delegation
                import kettle.sample.{Backing, Store}

                object DelegatedVar:
                  def run: String =
                    val s = new Store(new Backing())
                    val before = s.cursor
                    s.cursor = 9
                    before.toString + "->" + s.cursor.toString
                """.trimIndent(),
            )
        assertEquals(
            "0->9",
            result,
            "expected the delegated `var cursor` setter to forward too, not just the getter; got: $result",
        )
    }

    @Test
    fun `a Store is usable where a Repo is expected`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "RepoTyped",
                //language=Scala
                """
                package kettle.consumer.delegation
                import kettle.sample.{Backing, Repo, Store}

                object RepoTyped:
                  def use(r: Repo): String = r.find(1) + ":" + r.count.toString
                  def run: String = use(new Store(new Backing()))
                """.trimIndent(),
            )
        assertEquals(
            "row1:3",
            result,
            "expected a Store to be accepted where a Repo is expected and execute through it; got: $result",
        )
    }
}
