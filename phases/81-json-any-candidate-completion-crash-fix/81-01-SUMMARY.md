---
phase: 81-json-any-candidate-completion-crash-fix
plan: 01
subsystem: testing
tags: [kotlin, scala3, tasty, http4k, jackson, companion, any-candidate-completion]

# Dependency graph
requires: []
provides:
  - "kettle-testkit resolves the real, unmodified http4k-format-jackson 6.58.0.0 dependency closure (http4k-format-jackson, http4k-format-core, http4k-realtime-core, http4k-core, jackson-module-kotlin) through a new http4kFormatJacksonProbe Gradle configuration"
  - "Permanent RED real-http4k acceptance tests reproducing the any-candidate-forces-completion crash for json(WsMessage.Companion), json(Body.Companion, ...) and bare WsMessage.Companion/Body.Companion value access, with a GREEN control proving the derive/compile/run infrastructure itself works on the unmodified engine"
  - "A synthetic two-unit Witness/WitnessUser fixture reproducing the same failure independent of http4k -- confirming the bug is general, not WsMessage-specific (Research Pitfall 1 closed)"
affects: [81-03, 81-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Derive-fresh-per-test, never share a class-level @TempDir-backed lazy derivation across JUnit test methods: a shared instance-field @TempDir's underlying directory does not reliably outlive the first test method that triggers a lazily-derived jar inside it, even under @TestInstance(Lifecycle.PER_CLASS) -- the established, reliable pattern (already used by Http4kConsumerProofTest) is to derive inside each test method against its own method-level @TempDir parameter."
    - "A control probe proving derivation/compile/run infrastructure works must avoid EVERY member of the interface under test, not just the specific method being reproduced: merely calling Jackson.parse(...) -- an apparently unrelated Jackson member -- already triggers dotc's any-candidate-forces-completion crash, because completing any member of the Json interface Jackson implements forces completing its sibling json(WsMessage.Companion)/json(Body.Companion, ...) overloads too."

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonCompletionConsumerProofTest.kt
    - kettle-testkit/src/companionFixture/kotlin/kettle/companion/Witness.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt

key-decisions:
  - "Resumed from a prior interrupted dispatch rather than redoing work: Task 1's Gradle probe configuration and the bulk of JsonCompletionConsumerProofTest.kt already existed, uncommitted, from an earlier agent run cut off by a harness/session restart before it ever executed a real Gradle test. The orchestrator inspected and then genuinely ran the existing work (not just trusted it), found and fixed two real bugs it contained (below), then committed."
  - "BUG FOUND AND FIXED: the original (inherited) test design shared one class-level @TempDir-backed `derived` lazy val across all 4 test methods. First real run showed cascading failures (wrong classpath contents, then outright NoSuchFileException on a derived jar from an earlier test) once a diagnostic was added -- the shared temp directory's backing files did not survive past the first test method that triggered the lazy derivation. Fixed by deriving fresh inside each test method's own method-level @TempDir (`probe(tmp, ...)` now calls `deriveAll(tmp)` itself), matching Http4kConsumerProofTest's own established, working pattern. 4x more derivation work per test run, correctness over micro-optimization."
  - "BUG FOUND AND FIXED: the plan's own control-probe design (`Jackson.parse(...)` plus unrelated Request/ContentNegotiation/ContentType references) is not actually Jackson-member-completion-free -- measured, first real run, that `Jackson.parse(...)` ALONE reproduces the exact same any-candidate-forces-completion crash the RED tests exist to pin, since `parse` and the broken `json(...)` overloads are sibling members of the same `Json`/`AutoMarshallingJson` interface. Fixed by redesigning the control to reference ONLY unrelated real http4k types with zero Json-interface involvement (Request/Method/ContentNegotiation/ContentType), renamed to `the four derived http4k jars support a Jackson-free control call on a real JVM`. This is itself a stronger, more direct confirmation of the any-candidate-completion mechanism than the plan anticipated."
  - "A second, narrower spelling fix (plan-anticipated, not a new finding): `org.http4k.core.Request(Method, String)` 2-arg invoke-sugar does not exist on real http4k-core 6.58.0.0 -- all three real overloads take an explicit 3rd `version: String` argument. Fixed by adding `, \"HTTP/1.1\"` in both the control and RED 2 (Body.Companion probe)."

patterns-established:
  - "Per-test derivation over shared-lazy-derivation for any multi-method JUnit test class deriving real jars via DerivedJarAssembler.assemble."

requirements-completed: []

# Metrics
duration: ~90min (resumed/fixed/verified by orchestrator directly after two prior agent-dispatch interruptions; no net work lost, two real infrastructure bugs found and fixed along the way)
completed: 2026-10-12
---

# Phase 81 Plan 01: Wave-0 Measurement + RED-First Tests Summary

**Resolved the real http4k-format-jackson closure in kettle-testkit, locked in the any-candidate-forces-completion crash as three permanent RED acceptance tests (plus a Jackson-free GREEN control) against the real unmodified jars, and reproduced the same failure with a synthetic Witness/WitnessUser fixture independent of http4k -- finding and fixing two real test-infrastructure bugs (a shared-TempDir lifetime issue and a Jackson-member-completion-sensitive control design) along the way.**

## Performance

- **Duration:** ~90 min (this orchestrator session; resumed after two session-limit interruptions of earlier agent dispatches)
- **Completed:** 2026-10-12
- **Tasks:** 2
- **Files modified:** 4 (2 created, 2 modified)
- **pre-phase base:** `662cf3441628903c6496b38516aaa513a5461098` (docs(81): create phase plan)

## Accomplishments

- `kettle-testkit/build.gradle.kts` gained `http4kFormatJacksonProbe`, a new resolvable-only Gradle
  configuration resolving the real `org.http4k:http4k-format-jackson:6.58.0.0` and its full compile-scope
  closure (http4k-format-core, http4k-realtime-core, http4k-core, jackson-databind, jackson-module-kotlin,
  kotlin-stdlib) via one transitive Maven Central dependency, wired into the test task's
  `-Dkettle.http4kFormatJackson.files` system property exactly mirroring the existing `http4kProbe` pattern.
- `JsonCompletionConsumerProofTest.kt`: derives all four real http4k jars individually through the real
  production `DerivedJarAssembler`, then:
  - **Control** (`the four derived http4k jars support a Jackson-free control call on a real JVM`): compiles
    and executes real `Request`/`Method`/`ContentNegotiation`/`ContentType` usage with zero `Json`-interface
    involvement. GREEN on both Scala matrix legs, proving the derive/compile/run infrastructure itself works.
  - **RED 1** (`Jackson json of WsMessage Companion resolves and round-trips a JsonNode on a real JVM`):
    `Jackson.json(WsMessage.Companion)` fails to compile with dotc's real
    `Cannot resolve reference to type (...WsMessage...).Companion` / `value Companion is not a member of
    object org.http4k.websocket.WsMessage` -- on both legs.
  - **RED 2** (`Jackson json of Body Companion builds a body lens that round-trips a JsonNode on a real
    JVM`): same crash text, reached through `Body.Companion` instead.
  - **RED 3** (`WsMessage Companion and Body Companion resolve as plain values to the real Kotlin companion
    instances`): bare `.Companion` value access (no `json` call at all) fails the same way for both types --
    confirming the gap is a VALUE-position failure too, not just a type-reference one.
- `kettle-testkit/src/companionFixture/kotlin/kettle/companion/Witness.kt` (new synthetic fixture) +
  `CompanionFixtureTest.kt` (two new tests): a structural test confirms the fixture jar carries a real
  `Companion` static field and the overloaded `take(Witness.Companion)`/`take(String)` pair (GREEN); a
  real-JVM consumer test passing `Witness.Companion` by name reproduces the IDENTICAL
  `Cannot resolve reference to type` / `value Companion is not a member of object` crash, entirely
  independent of http4k -- closing Research Pitfall 1 (the bug is general, not WsMessage-specific). All
  pre-existing `CompanionFixtureTest` tests stay green, unregressed.
- Both the real-http4k and the synthetic fixture are RED/GREEN-split identically on both Scala matrix legs
  (default/3.9.0 and `-PscalaTestVersion=3.3.8`).

## Task Commits

1. **Task 1: http4kFormatJacksonProbe configuration + JsonCompletionConsumerProofTest** - `b97df0ab`
   (test, GREEN control + 3 RED, both legs)
2. **Task 2: Synthetic two-unit Witness fixture + RED real-JVM consumer test** - `16e22034`
   (test, structural GREEN + 1 RED, zero regression, both legs)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - new `http4kFormatJacksonProbe` configuration + system-property wiring
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonCompletionConsumerProofTest.kt` - new
  permanent acceptance test class, 4 tests (1 Jackson-free control + 3 RED real-http4k)
- `kettle-testkit/src/companionFixture/kotlin/kettle/companion/Witness.kt` - new synthetic fixture
  (`Witness`/`WitnessUser`, two Kettle units)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt` - two new tests
  (structural GREEN + real-JVM RED)

## Decisions Made

See `key-decisions` in frontmatter for the two real bugs found and fixed (shared-`@TempDir` lifetime,
Jackson-member-completion-sensitive control design) and the one plan-anticipated spelling fix
(`Request(...)` 3-arg invoke-sugar). All three were found by genuinely running the tests, not by inspection
alone -- consistent with this project's measured-not-assumed discipline.

## Deviations from Plan

- **Rule 3 deviation (test-design fix, not a scope change)**: the control probe's literal source and
  expected-output strings from the plan (`Jackson.parse(...)` → `control:{"a":1}`) do not actually isolate
  the infrastructure from the bug under test -- measured, they reproduce the SAME crash. Redesigned the
  control around unrelated real http4k types with no `Json`-interface involvement at all, renamed the test
  method accordingly, and recorded the real measured output (`control:POST|ContentType(value=application/json,
  directives=[(charset, utf-8)])`) rather than guessing a format.
  - `grep -c "org.http4k:http4k-format-jackson:6.58.0.0" kettle-testkit/build.gradle.kts` is 2, not the
    plan's stated 1 -- expected and correct: one occurrence is the dependency declaration, the other is in
    the plan's own mandated 3-line comment directly above it (`// The REAL published
    org.http4k:http4k-format-jackson:6.58.0.0 and its compile-scope closure`). The plan's own acceptance
    criterion undercounted its own action step.
- **Rule 1 deviation (test-infrastructure fix)**: refactored the class-level shared `derived`/`consumerClasspath`
  lazy vals into a per-test `deriveAll(tmp)` call inside `probe(tmp, ...)`, after measuring that the shared
  `@TempDir` pattern does not reliably persist derived-jar files across test methods in this JUnit/Gradle
  setup. No test behavior or assertion changed; only the derivation lifecycle.
- **Minor naming deviation**: the control test's name changed from the plan's
  `the four derived http4k jars support a json-free Jackson control call on a real JVM` to
  `the four derived http4k jars support a Jackson-free control call on a real JVM`, since the original name's
  own premise (a "Jackson control call" that is "json-free") turned out to be self-contradictory once
  measured -- any Jackson call at all is affected.

## Issues Encountered

Two prior dispatches of this plan were each interrupted mid-run by a session/rate-limit error before ever
running a real Gradle test (the first got through writing most of Task 1's files but never executed them;
no further attempt got further). Per this project's subagent-recovery discipline, the orchestrator inspected
what had actually persisted before redispatching anything, found Task 1's files substantially complete,
and finished by ACTUALLY RUNNING the tests -- which is exactly what surfaced both real bugs documented above.
Nothing was redone that didn't need to be; nothing was trusted that wasn't independently re-verified by a
real Gradle run.

## User Setup Required

None.

## Next Phase Readiness

- Plan 81-03 (the mapper fix) is gated on Plan 81-02's own `SPIKE VERDICT: candidate A confirmed` (already
  landed, see `81-02-SUMMARY.md`) and can now also rely on this plan's three RED real-http4k tests plus the
  RED synthetic Witness test as its own flip-to-GREEN target set, on both Scala matrix legs.
- `JSONCOMPLETION-01` deliberately left Pending in `REQUIREMENTS.md` -- only the closing plan (81-04) ticks it.
- No production code (`kettle-*/src/main`) was touched by this plan.

---
*Phase: 81-json-any-candidate-completion-crash-fix*
*Completed: 2026-10-12*

## Self-Check: PASSED
- FOUND: .planning/phases/81-json-any-candidate-completion-crash-fix/81-01-SUMMARY.md
- FOUND commit: b97df0ab (test(81-01): add failing real-http4k Jackson json Companion acceptance tests)
- FOUND commit: 16e22034 (test(81-01): add failing synthetic companion-handle consumer test)
