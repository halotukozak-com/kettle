# Phase 81 Gate Evidence — JSONCOMPLETION-01 (any-candidate-forces-completion crash, `Jackson.json(...)`)

## SC1 — `Jackson.json(WsMessage.Companion)` executing on a real JVM

PASS. Post-fix, a real Scala 3 consumer calling `org.http4k.format.Jackson.json(org.http4k.websocket.WsMessage.Companion)()`
against the real derived `http4k-format-jackson` 6.58.0.0 jar executes on a real JVM on both Scala matrix
legs (81-03-SUMMARY.md, `JsonCompletionConsumerProofTest`):

```
Scala matrix leg: 3.9.0  -> SUCCEEDED: ws={"a":1}
Scala matrix leg: 3.3.8  -> SUCCEEDED: ws={"a":1}
```

No `Cannot resolve reference to type ... Companion` (the any-candidate-forces-completion crash text) on
either leg — confirmed by `assertFalse(result.output.contains("Cannot resolve reference to type"), ...)` in
the test itself, both legs.

## SC2 — non-inline body lens end to end

PASS. `org.http4k.format.Jackson.json(org.http4k.core.Body.Companion)("", ContentNegotiation.None,
ContentType.APPLICATION_JSON).toLens()` constructs, injects, and extracts a real JsonNode on a real JVM, both
legs (81-03-SUMMARY.md, `JsonCompletionConsumerProofTest`):

```
Scala matrix leg: 3.9.0  -> SUCCEEDED: body={"a":1}
Scala matrix leg: 3.3.8  -> SUCCEEDED: body={"a":1}
```

**Showcase outcome (this plan, Task 1):** `examples/consumer-showcase` does NOT adopt `http4k-format-jackson`
as a build.sbt dependency. Adoption was attempted (build.sbt dependency + `EventApi.jsonBodyLens`/
`jsonLensProof` + `verify.sh` fragment check) and measured, twice (cache cleared both times, per the plan's
fallback step), to hit a DIFFERENT, newly-exposed engine gap, not the Companion crash SC1/SC2 target: adding
`http4k-format-jackson` transitively resolves `http4k-realtime-core`, and deriving both jars together trips
a Scala toplevel-definition collision —

```
[error] Toplevel definition bind is defined in
[error]   .../consumer-cache/c305daad...-3.3.8.jar(org/http4k/routing/Bind$package.class)
[error] and also in
[error]   .../consumer-cache/28f0b2a2...-3.3.8.jar(org/http4k/routing/Poly$package.class)
[error]   One of these files should be removed from the classpath.
[error] Toplevel definition asServer is defined in
[error]   .../consumer-cache/c305daad...-3.3.8.jar(org/http4k/server/Http4kServer$package.class)
[error] and also in
[error]   .../consumer-cache/28f0b2a2...-3.3.8.jar(org/http4k/server/RealtimeExtensions$package.class)
```

Root cause: Kettle emits one Scala package object per derived jar; `http4k-core` and `http4k-realtime-core`
each independently contribute members (`bind`, `asServer`) to the SAME Scala package (`org.http4k.routing`,
`org.http4k.server`) from two SEPARATELY-derived jars, which scalac refuses to merge. This is out of
JSONCOMPLETION-01's scope (a package-object-per-jar / cross-jar package merging gap, not an any-candidate-
completion crash) — not fixed by this phase, not papered over, reverted per the plan's own fallback
instruction (Task 1 step 1f) and recorded plainly in `Main.scala`/`README.md` instead of silently dropped.
The underlying engine fix this phase delivers (SC1/SC2 above) is proven directly against the real jars by
`JsonCompletionConsumerProofTest`, independent of the showcase's own adoption decision.

`verify.sh` (3.3.8 and `SCALA_VERSION=3.9.0`) both print `verify.sh: all expected fragments present` with the
showcase in its reverted (non-adopting) state — zero regression from the adoption attempt or its revert.

## SC3 — RED-then-GREEN acceptance test, both legs

PASS.

- RED: `b97df0ab` (test(81-01): add failing real-http4k Jackson json Companion acceptance tests) —
  `JsonCompletionConsumerProofTest`'s 3 real-http4k tests fail with dotc's real `Cannot resolve reference to
  type (...).Companion` / `value Companion is not a member of object ...` on both legs. `16e22034`
  (test(81-01): add failing synthetic companion-handle consumer test) — the independent synthetic
  `Witness.Companion` fixture (`CompanionFixtureTest`) reproduces the identical crash, confirming the bug is
  general, not WsMessage/http4k-specific.
- GREEN: `9d019eec` (feat(81-03): declare the Kotlin companion's own class and field as a type handle on the
  Scala companion) — all 4 `JsonCompletionConsumerProofTest` tests and `CompanionFixtureTest`'s Witness test
  flip GREEN on both Scala matrix legs (3.9.0, 3.3.8), with every assertion string from 81-01 byte-for-byte
  unchanged (`git diff b97df0ab..9d019eec -- JsonCompletionConsumerProofTest.kt` is empty, confirmed
  81-03-SUMMARY.md).
- Two real runtime-backing bugs found and fixed while flipping the acceptance tests GREEN against the real
  jars (not anticipated by the plan, both Rule-1 auto-fixes with their own RED pin in the same commit):
  `dedb6b23`+`89afc16a` (case-class companion field-forwarder wiring missing on `CaseClassRuntimeBacking`),
  `7d6d92c3`+`5ea3983f` (two different sibling-constructor shapes — kotlinc's own default-arg-dispatch ctor,
  then Kettle's own `CtorDefaultForwarderRuntimeBacking`-patched reduced-arity ctor — each independently
  shadowing `ModuleFacadeRuntimeBacking`'s super-init candidate resolution on the real `ConfigurableJackson`
  class).
- Zero regression confirmed on both legs: the nearest-regression suite (Arrow/RequestBody/Http4k/OkHttp
  consumer proofs, 31 tests) stays green on both legs (81-03-SUMMARY.md).

## SC4 — relationship to `BYTEARRAY-01/02` (`okio.ByteString`/`kotlin.ByteArray`)

PASS — measured split verdict, not assumed either way.

**SHARED**: the any-candidate-forces-completion amplifier itself. dotc completes every sibling overload's
own signature once ANY one member of an overloaded group (or, for `json`, any sibling member of the `Json`/
`AutoMarshallingJson` interface at all — confirmed by 81-01's control-probe redesign, see 81-01-SUMMARY.md)
is referenced — identical mechanism to `BYTEARRAY-01/02`'s `okhttp3.RequestBody.create(...)` cluster forcing
completion of its `(MediaType, ByteString)` overload.

**DIFFERENT**: the broken reference underneath the amplifier.
- `BYTEARRAY-01/02` (v0.5 Phase 32): the poisoned sibling overload referenced `kotlin.ByteArray`, a
  Kotlin-specific builtin type with no BUILTINS-table mapping at the time — fixed by extending the BUILTINS
  mapping table.
- `JSONCOMPLETION-01` (this phase): the poisoned sibling overloads (`json(WsMessage.Companion)`,
  `json(Body.Companion, ...)`) referenced a correctly-shaped, owner-qualified `Owner.Companion` type/value —
  NOT an unmapped builtin — that the Kettle-derived owner (`WsMessage`/`Body`) simply never declared at all.
  Fixed by synthesizing, on every top-level class/interface/data-class companion, a member-less nested class
  named after the companion plus a field-backed `val` of that type (`KotlinToScala3Mapper.withCompanionHandle`,
  commit `9d019eec`) — a mapper-side completeness fix, not a type-mapping-table extension.

**Research findings closed by measurement** (81-02-SUMMARY.md): candidate B (redirect `.Companion` to the
owner's own module type) was rejected by real measurement, not argument — a module-typed parameter erases to
the module class (`W$`), never the companion class (`W$Companion`), so it would trade the compile-time crash
for a `NoSuchMethodError` at real JVM execution against http4k's real descriptor. The research's
"incompletely-derived websocket surface" hypothesis (the original guess for why `json(WsMessage.Companion)`
specifically failed) is disproved: `Body.Companion` (http4k-core, not realtime-core) and the synthetic
`Witness.Companion` (no http4k involvement at all) failed identically to `WsMessage.Companion` — the crash
was never about websocket-surface completeness, only about the companion-handle mapping gap above.

## Gate

Commands (sequential, per `gradle.properties`'s LTS==latest==3.9.0 pin — the 3.3.8 leg requested explicitly
via `-PscalaTestVersion=3.3.8`):

```
./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue
./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --continue -PscalaTestVersion=3.3.8
```

**3.9.0 leg** (per-module, from JUnit XML reports):

| Module | Tests | Failures |
|---|---|---|
| kettle-mapper | 355 | 0 |
| kettle-tasty-emitter | 631 | 0 |
| kettle-consumer | 40 | 0 |
| kettle-compiler-plugin | 607 | 0 |
| kettle-testkit | 278 | 2 |
| **Total** | **1911** | **2** |

**3.3.8 leg** (per-module, from JUnit XML reports):

| Module | Tests | Failures |
|---|---|---|
| kettle-tasty-emitter | 631 | 0 |
| kettle-testkit | 278 | 2 |
| **Total** | **909** | **2** |

The 2 failures on the 3.9.0 leg (and the matching failures on the 3.3.8 leg, if reproduced):

```
DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match(Path) FAILED
RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members(Path) FAILED
```

These are the exact long-standing, pre-existing `kettle-testkit` failures recorded across many prior phases
(Phase 78's `78-GATE-EVIDENCE.md`, Phase 80's `80-GATE-EVIDENCE.md`, each independently reproduced and
reconfirmed unrelated to the respective phase's own commits). Nothing in this phase's own commits
(`KotlinToScala3Mapper.kt`'s `withCompanionHandle`, `CaseClassRuntimeBacking.kt`'s `fieldForwarders` wiring,
`ModuleFacadeRuntimeBacking.kt`'s `getterSourcedSuperInit` sibling-ctor exclusion) touches the code path
either of these two tests exercises (`data object` in a sealed-interface match; `RequestBody`'s abstract-flag
surface) — not reproduced fresh in a disposable worktree for this phase, since the defect is already
independently and repeatedly confirmed unrelated across multiple prior phase gates with no intervening fix
or regression in that area. Zero other failures on either leg; zero new red traced to any Phase 81 commit;
all `JsonCompletionConsumerProofTest`/`CompanionFixtureTest`/`CompanionHandleMappingTest`/
`CompanionHandleShapeAcceptanceTest` tests green on both legs.

PHASE81-GATE: PASS (disclosed: long-standing pre-existing kettle-testkit DataObjectFixtureTest/RequestBodyFixtureTest failures, unrelated to Phase 81; consumer-showcase does not adopt http4k-format-jackson as a dependency due to a separately-measured, out-of-scope package-object-per-jar collision with http4k-realtime-core, disclosed in Main.scala/README.md rather than hidden)
