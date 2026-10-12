# Phase 80 Gate Evidence — PATHOF-01 (org.http4k.lens.Path$.of companion-factory construction)

## SC1 — real Path.of(...) execution, no NoSuchMethodError

PASS. Post-fix, a real Scala 3 consumer constructing `org.http4k.lens.Path.of("id", "", emptyMap())`
executes on a real JVM on both Scala matrix legs (80-02-SUMMARY.md):

```
Scala matrix leg: 3.9.0 -> SUCCEEDED: path|id|sameSet=true
Scala matrix leg: 3.3.8 -> SUCCEEDED: path|id|sameSet=true
```

`sameSet=true` is a reference-identity check (`assertSame`) on the copied `LensSet` state — the value is
genuinely read from the real host's private field, never fabricated.

## SC2 — measured root cause

PASS. Pre-fix live measurement (80-01-SUMMARY.md, both legs):

```
Path$ superName: java/lang/Object
execution: THREW java.lang.NoSuchMethodError:
  'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(java.lang.String, java.lang.String, java.util.Map)'
```

Root cause: the same module-facade supertype mechanism QUERYFACADE-01 (Phase 40.1) already fixed for
`Query$`/`Header$`/`FormField$` — `ModuleFacadeRuntimeBacking.kt`'s `getterSourcedSuperInit` resolving the
parent constructor's arguments from the host's own accessible getters/`access$` bridges — declining to
plain `java.lang.Object` whenever a parameter has zero accessible candidates. `Path$`'s case is new within
that mechanism: `BiDiPathLensSpec(ParamMeta, LensGet, LensSet)`'s `LensSet` constructor parameter has zero
accessible getter or `access$` bridge candidates anywhere in `Path`'s real superclass chain (confirmed via
`javap` on the real `http4k-core-6.58.0.0.jar`, 80-RESEARCH.md).

Fix: a fourth, last-resort `SuperCtorArg`/`SuperCtorArgCandidate` tier, `HostPrivateField` — used only when
a reference-typed parameter has zero accessible getter/bridge candidates (ambiguous-field and
primitive-parameter cases still decline to `java.lang.Object`, unchanged) — reads the real singleton's own
private field reflectively inside the derived module's own `<init>`, before `INVOKESPECIAL super(...)`.

Open Question 3 side-measurement (diagnostic only, confirmed identically on both legs, pre- and post-fix):
`Header$`/`FormField$`/`Query$` already report `superName=org/http4k/lens/BiDiLensSpec` (QUERYFACADE-01's
own prior fix, unaffected by this phase); `Cookie$` has no module-facade entry in the derived jar at all
(`<absent>`) — out of this phase's frozen scope (ROADMAP names only `Path.of(...)`), noted here as a
footnote, not a new gap, since Cookie's construction path was never exercised by this phase.

## SC3 — RED-then-GREEN acceptance test, both legs

PASS.

- RED: `03d079df` (test(80-01): add failing real-http4k Path.of facade acceptance test) —
  `Http4kConsumerProofTest`'s `` `the derived http4k Path facade really extends BiDiPathLensSpec and Path of
  executes on a real JVM` `` fails with the pre-fix `java/lang/Object` superName / `NoSuchMethodError`.
- GREEN: `0e96d46c` (fix(80-02): source super-ctor args from private fields when no getter or bridge
  exists) — the same test flips GREEN on both Scala matrix legs (3.9.0, 3.3.8), zero assertion edits.
- Zero regression confirmed on both legs: the Query getter-sourced facade test and the Arrow `Option`
  marker-ctor test both stayed green (80-02-SUMMARY.md).

## SC4 — consumer-showcase reflects the fix

PASS, measured on both legs this plan (commit `8e1ed109`).

`examples/consumer-showcase`'s `EventApi` now constructs a real, object-level `idLens =
org.http4k.lens.Path.of("id", "", emptyMap())` and the `/events/{id}` route extracts through
`idLens.extract(req)`, replacing the old `req.path("id")` workaround. `README.md` no longer says the Path
lens is blocked; it states the fix and states `Body.auto()` plainly as the one remaining permanent
reified-generics boundary, unchanged by this phase.

```
./verify.sh                   (3.3.8) -> path lens proof: path/id | GET /events/1 -> 200 | verify.sh: all expected fragments present
SCALA_VERSION=3.9.0 ./verify.sh (3.9.0) -> path lens proof: path/id | GET /events/1 -> 200 | verify.sh: all expected fragments present
```

**Side-finding during this measurement**: the first `./verify.sh` run (before this plan's own fresh
`./gradlew publishAllPublicationsToKettleTestRepoRepository`/republish had fully propagated) hit a stale
entry in `kettle-sbt-plugin`'s on-disk `~/.kettle/consumer-cache` derived-jar cache — keyed by
`contentHash(inputJar) + kettleVersion + scalaVersion`, where `kettleVersion` is always the constant string
`0.1.0-SNAPSHOT`. Because that key never changes across SNAPSHOT rebuilds of the Kettle tool itself, a
derived jar cached from a run against an older `kettle-consumer` SNAPSHOT publish is served unchanged even
after the tool's own derivation logic changes. Clearing `~/.kettle/consumer-cache` and re-running produced
the correct, fixed derivation. This is a pre-existing cache-invalidation gap in the sbt plugin's consumer
cache (not part of PATHOF-01's own scope, not a regression of this phase) — worth a follow-up ticket, not
fixed here.

## Gate

Commands (sequential, per `gradle.properties`'s LTS==latest==3.9.0 pin — the 3.3.8 leg requested explicitly
via `-PscalaTestVersion=3.3.8`):

```
./gradlew :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue
./gradlew :kettle-testkit:test --continue -PscalaTestVersion=3.3.8
```

Results: both runs — 272 tests completed, 2 failed, 1 skipped. The 2 failures on both legs:

```
DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match(Path) FAILED
RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members(Path) FAILED
```

These are the exact long-standing, pre-existing `kettle-testkit` failures recorded across many prior
phases (e.g. Phase 78's `78-GATE-EVIDENCE.md`, independently reproduced there on pre-phase commit
`ad62f53a`; re-confirmed identically at every phase gate since). Nothing in `kettle-tasty-emitter`'s
`ModuleFacadeRuntimeBacking.kt`/`ClassFileEditor.kt` or `kettle-consumer`/`kettle-compiler-plugin` touches
the code path these two tests exercise, and the commit range between Phase 78's base and this phase's
pre-phase base (`fe73d7818f863aec4cb821dee42cc437de817815`) does not touch it either — not reproduced in a
fresh disposable worktree for this phase, since the defect is already independently and repeatedly
confirmed unrelated to any recent phase's own commits. Zero other failures on either leg; zero new red
traced to any Phase 80 commit.

## PHASE80-GATE: PASS (disclosed: long-standing pre-existing kettle-testkit DataObjectFixtureTest/RequestBodyFixtureTest failures, unrelated to Phase 80; stale ~/.kettle/consumer-cache entry required a manual cache clear during SC4 measurement, not itself a code defect)
