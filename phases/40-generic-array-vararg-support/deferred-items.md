# Deferred Items -- Phase 40 (Generic-Array Vararg Support)

Residual, carried-forward findings logged per this project's own deviation-tracking convention rather than
silently absorbed into or expanded past this phase's own scope.

## The `routes`-overload Seq-descriptor collision leaves `T*` syntax unable to LINK (VARARG-01-owned)

**Found during:** plan 40-06's own Step 0 measurement (Task 1), against the REAL, unmodified
`http4k-core:6.58.0.0` jar -- the first time plan 40-05's overload-collision fallback was exercised against
a real-world trigger rather than a synthetic fixture.

**Issue:** real http4k's `org.http4k.routing.HttpKt` declares two same-named, same-return-typed vararg
overloads -- `routes(RoutingHttpHandler...)` (`([Lorg/http4k/routing/RoutingHttpHandler;)L...;`) and
`routes(Pair<Method, HttpHandler>...)` (`([Lkotlin/Pair;)L...;`) -- that both Seq-shape to the IDENTICAL
facade descriptor `(Lscala/collection/immutable/Seq;)Lorg/http4k/routing/RoutingHttpHandler;`. Plan 40-05's
`RuntimeBackingSpec.resolveVarargDescriptorCollisions` correctly detects this and reverts BOTH forwarders on
the derived `org/http4k/routing/Http$package$` module facade back to their real array descriptors (a
located diagnostic surfaces through `d.skipped`). What plan 40-05 did NOT anticipate: plan 40-04's mapper
marks each Kotlin `vararg` parameter `isVararg = true` from the SOURCE shape alone, entirely independent of
the emitter's LATER, downstream collision decision -- so the pickler still emits `scala.<repeated>[T]` in
TASTY for BOTH overloads regardless of the revert. A Scala 3 consumer's `T*` call therefore still COMPILES
(dotc trusts the `.tasty` signature, never the real classfile) and erases the call site to
`Lscala/collection/immutable/Seq;` exactly as `VERDICT: C` (40-01) measured -- but the facade's own REAL
bytecode `routes` method is array-shaped (the collision revert), so real JVM execution throws
`NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler org.http4k.routing.Http$package$.routes
(scala.collection.immutable.Seq)'`. Measured identically for both the `RoutingHttpHandler` and `Pair`
overloads, on both Scala 3 matrix legs. Full evidence:
`evidence/40-06-sc1-routes-vararg-scala-*.txt`, `evidence/40-06-sc2-routes-pair-vararg-scala-*.txt`.

**Why not fixed here:** plan 40-06's own scope is to MEASURE SC1/SC2 against real http4k, not to design a
new disambiguation mechanism -- a genuinely different, larger fix (the TASTY pickler would need to either
(a) learn about the collision BEFORE pickling, so it never marks a colliding overload `isVararg` in the
first place -- but the mapper does not have emission-time visibility into sibling overloads' facade
descriptors -- or (b) both overloads would need a real, distinct JVM name via `@targetName`-style
disambiguation, so they never collide once Seq-shaped). Either direction is a real architectural change
(Rule 4), not an auto-fixable bug/missing-functionality/blocking-issue (Rules 1-3) within this plan's own
task scope.

**Suggested follow-up (not actioned):** `@targetName`-based JVM-name disambiguation of same-erasure
repeated-parameter overloads -- give each collision-losing overload a distinct real JVM name at emission
time (mirroring the alternate-`@JvmName`-member mechanism COMPANION-02/38-04 already built), so a Scala
consumer can still reach BOTH overloads via `T*` syntax, just under two different real method names, or
investigate coordinating the collision decision earlier (mapper-time, not emitter-time) so a colliding
vararg parameter never pickles as `<repeated>[T]` in the first place and instead falls back to the
already-representable plain `Array[T]` shape (compiles, explicit-array-argument only, no `T*` sugar, but
LINKS). Route to a future v1.5/v2 phase; no requirement ID currently names it (VARARG-01's own PARTIAL
verdict, rendered by plan 40-06, is the tracking anchor until then).

## The `kettle.dataObjectEvidence.dir` stale-property hazard (pre-existing, first logged 37-03) -- worked
## around, not fixed, for this plan's own two new tests

**Found during:** plan 40-06's own Task 1, first test run -- `Http4kConsumerProofTest`'s own
`DataObjectEvidence.record(...)` calls (used by all of this file's PRE-EXISTING tests) write into
`.planning/phases/31-data-object-derivation/evidence/` (an ARCHIVED v1.4 path, gitignored, confirmed via
`git check-ignore`), not this phase's own `.planning/phases/40-generic-array-vararg-support/evidence/` --
the exact hazard `deferred-items.md` files for phases 37/38/39 already logged and left unfixed.

**Issue:** `kettle-testkit/build.gradle.kts`'s `tasks.test` still wires `kettle.dataObjectEvidence.dir` to
the pre-archival phase-31 path, unchanged since v1.4's own milestone archival moved that phase directory.

**Why not fixed here (for the shared property itself):** `Http4kConsumerProofTest`'s ~10 PRE-EXISTING tests
all call `DataObjectEvidence.record(...)`; repointing the shared Gradle property would silently move ALL of
their evidence output too -- out of scope for a two-test addition, and risks an unreviewed side effect this
plan's own frozen boundary does not cover.

**What WAS done:** this plan's own two new tests (`a Scala 3 consumer calls real http4k routes with real
Scala varargs syntax`, `... over Method-to-handler pairs ...`) use `VarargEvidence.record(...)` instead --
plan 40-05's own SEPARATE recorder, already correctly wired (via `kettle.varargEvidence.dir`) to THIS
phase's own `evidence/` directory. Both new tests' evidence lands at the plan-mandated path
(`evidence/40-06-sc1-routes-vararg-scala-*.txt`, `evidence/40-06-sc2-routes-pair-vararg-scala-*.txt`);
`DataObjectEvidence` itself is untouched, so every pre-existing test's evidence path is unaffected.

**Suggested follow-up (not actioned):** still open -- a future plan could point every one of these
`*Evidence.dir` Gradle properties at a build-output path copied into the committed `evidence/` directory
only by an explicit, deliberate step (per prior phases' own repeated recommendation).
