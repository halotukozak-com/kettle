# Phase 34 Wave-0 Spike: http4k Routing-DSL Risk (34-RESEARCH.md Pitfall 2 / Open Question 1)

**Purpose:** Resolve, by real measurement (not assumption), whether `org.http4k.routing.RoutingHttpHandler`
(the type `bind`/`routes` produce) hits the same A1/`APPLIEDtpt`-162 tag-confusion family that already
crashes on `org.http4k.core.Wildcard`, `okhttp3.Handshake`, and `okhttp3.MediaType` — BEFORE committing to
an `EventApi` implementation shape in 34-02.

**Method:** A real, throwaway, compile-only probe (`RoutingDslSpike.kt`, created and deleted within this
task) drove the REAL production `dev.kettle.consumer.DerivedJarAssembler` over the REAL, unmodified,
Maven-Central-resolved `org.http4k:http4k-core:6.58.0.0` jar (via the already-configured `http4kProbe`,
`kettle.http4kJvm.files`), then compiled the exact snippet from 34-RESEARCH.md's Pitfall 2 against the
derived jar via `ConsumerJarOracle.compileAgainst` — never `.compile(...)` alone; the point is measuring
scalac's own error output, not merely whether the derivation step throws.

## Exact source compiled (verbatim, 34-RESEARCH.md Pitfall 2 / this plan's `<interfaces>` block)

```scala
package kettle.consumer.http4k.spike

import org.http4k.core.{Request, Response, Status, Method}
import org.http4k.routing.{bind, routes}

object RoutingSpike {
  def run(): String = {
    val h = routes("/health" bind Method.GET to { _: Request => Response(Status.OK) })
    h(Request(Method.GET, "/health")).status.code.toString
  }
}
```

## Command run

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.scratch.RoutingDslSpike" --rerun-tasks -i \
  2>&1 | tee /tmp/34-01-routing-spike.txt
```

Result: `BUILD SUCCESSFUL` (the JUnit test itself has no assertions — it only prints the compile result; a
throwaway spike, not a hard-asserted regression guard). The interesting signal is the printed compiler
output.

## Actual observed compiler output (verbatim, from the captured stdout)

```
=== ROUTING DSL SPIKE RESULT ===
success=false errorCount=4
-- Error: /var/folders/.../RoutingSpike.scala:8:61
8 |    val h = routes("/health" bind Method.GET to { _: Request => Response(Status.OK) })
  |                                                             ^
  |parentheses are required around the parameter of a lambda
  |This construct can be rewritten automatically under -rewrite -source 3.0-migration.
-- Error: /var/folders/.../RoutingSpike.scala:4:7
4 |import org.http4k.routing.{bind, routes}
  |       ^
  |Could not read definition method bind in .../http4k-core-derived.jar(org/http4k/routing/Bind$package.tasty). Caused by the following exception:
  |dotty.tools.dotc.core.UnpicklingError: Could not read definition class RoutingHttpHandler in .../http4k-core-derived.jar(org/http4k/routing/RoutingHttpHandler.tasty). Caused by the following exception:
  |scala.MatchError: 162 (of class java.lang.Integer)
  |
  |Run with -Ydebug-unpickling to see full stack trace.
-- [E006] Not Found Error: /var/folders/.../RoutingSpike.scala:8:12
8 |    val h = routes("/health" bind Method.GET to { _: Request => Response(Status.OK) })
  |            ^^^^^^
  |            Not found: routes
-- [E008] Not Found Error: /var/folders/.../RoutingSpike.scala:8:29
8 |    val h = routes("/health" bind Method.GET to { _: Request => Response(Status.OK) })
  |                   ^^^^^^^^^^^^^^
  |                   value bind is not a member of String
4 errors found
```

## Analysis

The decisive error is the second one: `import org.http4k.routing.{bind, routes}` itself fails to resolve,
because `dotc` cannot read `org/http4k/routing/RoutingHttpHandler.tasty` at all — the read throws
`dotty.tools.dotc.core.UnpicklingError`, root-caused by `scala.MatchError: 162 (of class java.lang.Integer)`.
This is the EXACT literal signature (`scala.MatchError: 162`) already measured for `org.http4k.core.Wildcard`
(31-02's `Http4kWildcardProbe`, `Http4kConsumerProofTest.kt` lines 270-276), `okhttp3.Handshake`
(30-02, `.planning/phases/30-corrupted-classfile-root-cause-fix/evidence/30-02-okhttp-builder-probe-scala-3.8.4.txt`),
and `okhttp3.MediaType` (32-02, `RequestBodyConsumerProofTest.kt` methods 5/6). `RoutingHttpHandler`'s own
class-parent shape (`extends RoutingHandler<Response, Filter, RoutingHttpHandler>`, per 34-RESEARCH.md's
`javap` measurement) is a fourth, independent emission site for the same A1/`APPLIEDtpt` pickler defect —
exactly what 34-RESEARCH.md's Open Question 1 flagged as the structural risk, now confirmed by direct
compile-time measurement, not inference.

The three other errors (lambda-parentheses syntax, `routes`/`bind` not found) are downstream CONSEQUENCES of
the import failing to resolve `bind`/`routes` at all — once the `import` itself cannot bind names because the
type it names cannot be read, everything referencing those names in the same file cascades into "not found."
They are not independent findings and do not change the verdict.

This is NOT a Phase-34 regression and NOT a new (sixth) v1.4 gap — it is the SAME pre-existing,
already-routed A1/`APPLIEDtpt`-162 tag-confusion family in `kettle-tasty-emitter`'s pickler, now confirmed to
also block the ordinarily-idiomatic `org.http4k.routing.{bind, routes}` DSL, not just the typed-`Lens` API
CONTEXT.md's residual-constraints list already names. Fixing the pickler's tag-selection logic is
`kettle-tasty-emitter/src/main` work, out of this phase's frozen boundary (34-CONTEXT.md: "no `src/main`
changes are expected in ANY Kettle module this phase") — routed to v1.5 alongside the Lens/MediaType/Handshake
findings already tracked in `.planning/research/post-v1.4-candidates.md` Thread 1 / `unsupported-construct-triage.md`'s
bucket-A "APPLIEDtpt family".

## VERDICT

VERDICT: RED -- org.http4k.routing.RoutingHttpHandler hits the same A1/APPLIEDtpt-162 family as
Wildcard/Handshake/MediaType; EventApi (34-02) falls back to a hand-rolled Request/Response/Method
dispatcher (no functional loss, mirrors the existing JDK segments-match structure).

This resolves 34-RESEARCH.md's Open Question 1 / Pitfall 2 by real measurement, not assumption: the
`scala.MatchError: 162` signature is present, verbatim, in the captured compiler output above, reading
`org/http4k/routing/RoutingHttpHandler.tasty` — the same tag-confusion family already confirmed for
`Wildcard`/`Handshake`/`MediaType`. 34-02's `EventApi` MUST dispatch over bare
`org.http4k.core.{Request, Response, Method, Status}` (all independently measured with SIMPLE,
non-parameterized class-parent shapes per 34-RESEARCH.md's own `javap` inspection, and therefore lower-risk)
via manual `request.uri.path`/`request.method` pattern matching, mirroring the existing v1.3 JDK-based
`segments match { ... }` structure — not `org.http4k.routing.{bind, routes}`.

## Cleanup

The throwaway probe (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/scratch/RoutingDslSpike.kt`)
was deleted immediately after this verdict was recorded — it is not a committed regression guard, per
34-CONTEXT.md's "No new kettle-testkit consumer-proof test is needed here" instruction and this plan's own
constraint.
