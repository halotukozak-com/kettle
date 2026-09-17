# Phase 39 Gate Evidence — Default-Parameter Bridge Exposure

**Measured:** 2026-09-16 · **Requirement:** DEFAULTBRIDGE-01
**Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Scala 3 matrix: default leg (resolved 3.9.0) +
LTS floor 3.3.8
**Execution discipline:** every Gradle invocation this phase's own plans ran was run strictly sequentially,
never concurrently against this checkout (39-02/39-03's own evidence)

This is Phase 39's designated closing-plan gate (39-04), backing all four of ROADMAP.md "### Phase 39"'s
success criteria and the ONE requirement tick of this phase, **DEFAULTBRIDGE-01**. Every quoted line below
comes from a committed file under `.planning/phases/39-default-parameter-bridge-exposure/evidence/`, never a
SUMMARY's paraphrase, EXCEPT where explicitly marked as a plan-scope-change deferral (see "Blanket Gate" below).

---

## Blanket Gate — DEFERRED, not run this plan

**This section intentionally departs from Phase 36/37/38's own precedent** of recording a fresh, full,
both-matrix-leg blanket-gate sweep at closing time. Per explicit user direction given mid-execution of this
plan's own prior attempt (2026-09-16, Polish: "skipnijmy te testy. zrobimy full rerun na koniec milestone" —
"let's skip these tests, we'll do a full rerun at the end of the milestone"), this closing plan does NOT run
Task 1's originally-specified six-command, both-matrix-leg `--rerun-tasks` sweep. That prior attempt was
already mid-flight through the default leg's own module-scoped commands when interrupted; it was killed
cleanly (no orphaned Gradle daemons/processes), and its one side effect — six evidence files elsewhere in
this repo regenerated with non-deterministic temp-dir paths by the already-known `kettle.companionEvidence.dir`/
`kettle.dataObjectEvidence.dir`-class stale-property bug (first logged 37-03, recurring through Phase 38's own
`deferred-items.md`) — was reverted via `git checkout --` before this plan resumed. The working tree was
confirmed clean (`git status --porcelain` empty) at both the start and the end of this plan's own execution.

**What IS verified, cited by name, standing in for the deferred sweep:**

1. **`InnerClassDifferentialTest`'s own full regression suite** — commit `504c9b4d` ("fix(metadata-frontend):
   skip out-of-scope classes instead of extracting them") fixed an unrelated, pre-existing
   metadata-frontend bug (value classes leaking into the extracted `KModule` tree) that this session
   independently confirmed via a full `:kettle-compiler-plugin:test --rerun-tasks` run: **452 tests, BUILD
   SUCCESSFUL, 0 failures.** This is NOT a DEFAULTBRIDGE-01 proof — it is cited here only to establish that
   the module `kettle-compiler-plugin` (one of the six blanket-gate's own module-scoped commands) is
   currently green as of this session, independent of anything this phase's own two fix commits touch.
2. **Plan 39-01's own task-level evidence** (`evidence/39-01-golden-byte-movement.txt`) — `kettle-tasty-emitter`
   full suite, BEFORE 461 tests/0 failures/5 skipped → AFTER 465 tests/0 failures/5 skipped, `UNEXPECTED: 0`.
3. **Plan 39-02's own task-level evidence** (`evidence/39-02-golden-byte-movement.txt`) — `kettle-mapper` full
   suite AFTER the gate relaxation: 246 tests/0 failures/0 errors/0 skipped (DELTA from the RED baseline:
   exactly the one new positive-case test flips RED→GREEN); `kettle-tasty-emitter`
   (465 tests)/`kettle-compiler-plugin` (452 tests)/`kettle-consumer` (37 tests) all confirmed UNCHANGED,
   `UNEXPECTED: 0`.
4. **Plan 39-02's own rung-3 proof, both matrix legs** (`evidence/39-02-defaultbridge-rung3-scala-3.9.0.txt`,
   `-3.3.8.txt`) — the synthetic `defaultBridgeFixture` mechanism proof, real derive → real compile → real JVM
   execution, both legs identical: `p:z` / `a!`.
5. **Plan 39-03's own rung-3 proof, both matrix legs** (`evidence/39-03-kotlinxdatetime-rung3-scala-3.9.0.txt`,
   `-3.3.8.txt`) — the real `kotlinx-datetime-jvm:0.8.0` proof, both legs identical: `result.success = true`,
   both `OverloadMarker`/`youShallNotPass` markers ABSENT, real execution `2024-01-01T00:00:00Z` /
   `2024-01-01T12:00:00Z`.

**What is explicitly NOT claimed here:** a fresh six-command, both-matrix-leg, root-`check`-inclusive
blanket-gate sweep run AT THIS PLAN'S OWN CLOSING TIME, the way Phase 36/37/38 each recorded one. No such
sweep ran this session for this plan. **DEFERRED to a milestone-end (v1.5) full rerun that will cover Phases
39, 40, and 41 together**, per the explicit user direction cited above — logged as its own named item in
`deferred-items.md`. This deferral is a scope decision made BY the user mid-session, not a shortfall this
plan is hiding: the four items above (all independently green, all committed evidence, none of them this
plan's own fabrication) are what this closing plan relies on instead, and every one is named and cited, not
merely asserted.

---

## SC1 — a Scala caller invokes `atStartOfDayIn`/`toInstant` without constructing `OverloadMarker`

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A Scala caller invokes `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/
`toInstant` without constructing the Kotlin-internal, name-mangled `OverloadMarker` sentinel."

From `evidence/39-03-kotlinxdatetime-rung3-scala-3.9.0.txt` and `-3.3.8.txt`, the real, compiled-and-executed
Scala 3 consumer source, identical on both legs:

```
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant

object DefaultBridgeConsumer {
  def zoned(): String = {
    val date = kotlinx.datetime.LocalDate(2024, 1, 1)
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    date.atStartOfDayIn(zone).toString
  }
  def instant(): String = {
    val dt = kotlinx.datetime.LocalDateTime(2024, 1, 1, 12, 0, 0, 0)
    val zone = kotlinx.datetime.TimeZone.of("UTC")
    dt.toInstant(zone).toString
  }
}
```

Zero `OverloadMarker` construction anywhere in this source — both calls supply only the real receiver plus
the one real, user-facing `zone` argument. `result.success = true`, `result.errorCount = 0` on both legs.

---

## SC2 — Kettle recognizes the `$default`/`OverloadMarker` bridge convention

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Kettle recognizes the `$default`/`OverloadMarker` bridge convention and
exposes either a real default value or a synthesized no-marker overload."

**The mechanism, from `39-01-SUMMARY.md`/`39-02-SUMMARY.md`, confirmed still present verbatim this session**
(`evidence/39-04-frozen-boundary.txt`'s own "Commit-level attribution" section): `KotlinToScala3Mapper.kt`'s
default-overload-synthesis gate (`KotlinToScala3Mapper.kt:1307`) —

```
if (receiverParam == null || jvmOwnerIsStatic) {
```

— now admits a top-level/file-facade extension function with a trailing default parameter (the exact shape
every real `kotlinx-datetime` `$default`/`OverloadMarker` bridge has), synthesizing a real, reduced-arity,
no-marker Scala-callable overload. The emitter half (`RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt`'s
new `DefaultReceiverSource.LOAD_LEADING_PARAM` case, `RuntimeBackingSpec.kt:841,957,1151,1177,1316,1361`;
`DefaultForwarderRuntimeBacking.kt:161,177`, all confirmed present by a fresh `grep -n` this session, not
merely cited from the summaries) correctly threads the extension receiver from local slot 1 into the
synthesized forwarder's bytecode, instead of mis-loading `this`/`GETSTATIC`.

**The synthetic-fixture rung-3 proof** (`evidence/39-02-defaultbridge-rung3-scala-3.9.0.txt`/`-3.3.8.txt`):
`Zone("z").describe("p")` (the reduced-arity, no-marker call) returns `"p:z"` on both legs, `derived .tasty
entries: [Marker.tasty, Zone.tasty, Zones$package.tasty]` (the marker type derives, unused by the reduced-arity
caller), `skipped (0): []`.

---

## SC3 — confirmed against real `kotlinx-datetime-jvm`, real derive → compile → JVM execution, both matrix legs

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Confirmed against real `org.jetbrains.kotlinx:kotlinx-datetime-jvm`, real
derive → real scalac compile → real JVM execution, both Scala 3 matrix legs."

From `evidence/39-03-kotlinxdatetime-rung3-scala-3.9.0.txt` (default leg, resolved 3.9.0) and
`evidence/39-03-kotlinxdatetime-rung3-scala-3.3.8.txt` (LTS floor) — real, unmodified
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` (resolved jar path recorded in both files, identical
SHA-bearing Gradle cache path on both legs), real derive (`report: patched=56 created=0 alreadyAttributed=22
runtimeBacking.backed=94 runtimeBacking.skipped=6`, identical on both legs), real `-Werror`-clean compile
(`result.success = true`, `result.errorCount = 0`), real JVM execution:

```
execution outcome (zoned) = Success(2024-01-01T00:00:00Z)
execution outcome (instant) = Success(2024-01-01T12:00:00Z)
```

identical on BOTH legs. Anti-vacuity markers, both legs:

```
MARKER: "OverloadMarker" in compiler output -> ABSENT
MARKER: "youShallNotPass" in compiler output -> ABSENT
```

---

## SC4 — no regression to functions already correctly deriving default arguments via v1.1 DEFARG-01/02/03

## Verdict: PASS

**ROADMAP criterion (verbatim):** "No regression to functions already correctly deriving default arguments
via the existing v1.1 DEFARG-01/02/03 mechanism."

From `evidence/39-02-golden-byte-movement.txt` — the `kettle-mapper` full-suite audit around this plan's own
gate-relaxation commit (`bdd27331`):

```
AFTER (this task, full :kettle-mapper:test run, no --rerun-tasks):
  classes=22 tests=246 failures=0 errors=0 skipped=0

DELTA: exactly 1 test flips FAILING -> PASSING (Task 1's own new test). Every other of the 245
pre-existing kettle-mapper tests -- including DefaultArgumentMappingTest's own
"abstract members, extension functions and contextual functions still get no overload at all"
(the class-member-extension-function exclusion regression guard, SC4) -- stays green, assertion
unchanged.
```

The class/object/companion-member extension-function exclusion (`jvmOwnerIsStatic == false` at every
non-top-level `mapFunction` call site) stays deliberately refused — the gate's relaxation is additive
(`|| jvmOwnerIsStatic`), never a replacement of the pre-existing `receiverParam == null` condition, so every
DEFARG-01/02/03-mechanism call site that does NOT involve an extension-function receiver is byte-for-byte
unaffected. `kettle-tasty-emitter` (465 tests), `kettle-compiler-plugin` (452 tests), and `kettle-consumer`
(37 tests) are all confirmed UNCHANGED before/after this plan's own two fix commits, `UNEXPECTED: 0` across
the whole audit.

---

## Frozen Boundary

From `evidence/39-04-frozen-boundary.txt` (anchor `4c7d161b`, Phase 38's own closing-docs commit, immediately
preceding plan 39-01's own first commit):

```
Commit-level attribution: exactly TWO commits carry DEFAULTBRIDGE-01's own semantic fix logic --

  bbbc0e7c  feat(39-01): generalize DefaultForwarder to a LOAD_LEADING_PARAM receiver
            kettle-tasty-emitter/.../classfile/DefaultForwarderRuntimeBacking.kt
            kettle-tasty-emitter/.../classfile/OperatorAliasRuntimeBacking.kt
            kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt

  bdd27331  feat(39-02): relax default-overload gate to receiverParam == null || jvmOwnerIsStatic
            kettle-mapper/.../dev/kettle/mapper/KotlinToScala3Mapper.kt
```

**FOUR `src/main` files carry DEFAULTBRIDGE-01's own semantic logic — one more than the plan's own three-file
`<interfaces>`-block expectation.** The three EXPECTED files (`KotlinToScala3Mapper.kt`, `RuntimeBackingSpec.kt`,
`DefaultForwarderRuntimeBacking.kt`) are all present and PLAN-AUTHORIZED (the emitter-side two by plan 39-01,
per 39-RESEARCH.md's own root-cause finding that the fix needs receiver-threading generalization in the
emitter, not just the mapper gate). The fourth, `OperatorAliasRuntimeBacking.kt`, is 39-01's own documented
Rule-3 blocking-issue auto-fix — an exhaustiveness-only `error()` branch forced by the Kotlin compiler once
the shared `DefaultReceiverSource` enum grew `LOAD_LEADING_PARAM` as a new case; an `OperatorAlias` can never
actually carry this receiver source in practice (22-02's own `extensionOperatorAliasForwarders` routes
extension operators through the ordinary `Forwarder` shape instead). Named explicitly here rather than
silently folded into "the three" or omitted, per this project's own "name explicitly, never silently fold in"
convention (39-02-SUMMARY.md, 39-03-SUMMARY.md).

**This phase's own literal `git diff --name-only` proof of a narrow three/four-file `src/main` boundary is
NOT reproducible from raw diff output alone** — a large, independent, user-authorized repo-wide cleanup
initiative (ktlint reformatting, a new `kettle-util` shared module, GSD-process-comment stripping,
if/else-to-when control-flow refactors, and two small real unrelated bugfixes) landed roughly 70 additional
commits touching `src/main` files across EVERY `kettle-*` module during this phase's own execution window
(2026-09-14 through 2026-09-16), already disclosed at the time by both `39-02-SUMMARY.md` ("Issues
Encountered") and `39-03-SUMMARY.md` ("Pre-existing, out-of-plan-scope observation"). This closing plan
re-confirms the finding still holds and extends the commit-level attribution to cover the FULL window
end-to-end (full detail: `evidence/39-04-frozen-boundary.txt`'s own "Commit-level attribution" section) —
the two DEFAULTBRIDGE-01 commits above are the ONLY ones, of roughly 75 total, that touch the actual gate
line or the actual `LOAD_LEADING_PARAM` wiring, confirmed both by commit-message/diff-stat inspection AND by
a fresh `grep -n` re-confirmation that both are still present verbatim in the current `HEAD` state.

**Negative proofs** (`evidence/39-04-frozen-boundary.txt`): `kettle-model/src/main`,
`kettle-metadata-frontend/src/main`, and `kettle-compiler-plugin/src/main` (ROADMAP's own three "conditional,
if needed" modules) each DID change during this window, but hand-inspection (per-commit `git show --stat`,
plus a direct diff read of `IrModuleExtractor.kt` and `Scala3TreePickler.kt`) confirms NONE of those changes
are DEFAULTBRIDGE-01 logic — all are the same concurrent style/refactor wave, or (`MetadataMemberExtractor.kt`
only) the unrelated `504c9b4d` `InnerClassDifferentialTest` fix. `Scala3TreePickler.kt` itself has a large,
non-empty diff (575 insertions/747 deletions) but is confirmed FORMATTING-ONLY by hand-inspection (every hunk
is a multi-line-to-single-line collapse, a trailing-comma change, or doc-comment rewording — zero symbol
renames, zero new/removed functions, zero changed control flow). ROADMAP Phase 39's own two conditional
frozen-boundary clauses ("if the bridge needs a new IR shape" / "if `$default`/`OverloadMarker` detection
needs consumer-path metadata extraction") both resolved to NO, exactly as `39-RESEARCH.md` predicted.

`git status --porcelain -- '*/src/main/*'` is EMPTY, confirmed both at this plan's own start and at this
task's own execution point.

---

## Scope Held

What this phase DELIBERATELY did NOT do, per its own frozen-boundary and requirement-scope discipline:

- **The class/object/companion-member extension-function-with-default-parameter shape stays refused**
  (`jvmOwnerIsStatic == false` at every non-top-level `mapFunction` call site) — a real, narrower gap than
  DEFAULTBRIDGE-01's own literal scope (which names only `atStartOfDayIn`/`toInstant`, both top-level/
  static-owner shapes), confirmed unchanged by `DefaultArgumentMappingTest`'s own pre-existing exclusion
  test. No regression (it already didn't work before this phase). No requirement ID; not previously tracked
  anywhere. Routed to Phase 41/future — see `deferred-items.md`.
- **The `invoke$default`/`jvmMethodName` bonus fix stays unfixed** — `DefaultForwarderRuntimeBacking.verify`/
  `emitBody` still hardcode `"${forwarder.name}\$default"` as the target `$default` method name (never
  `def.jvmMethodName`), so `Response$Companion`/`Request$Companion`'s own residual `invoke$default(...)`
  skips (38-05-SUMMARY.md finding) are NOT fixed by this phase — a deliberate PLANNER DECISION (39-RESEARCH.md
  Pitfall 5 / Open Question 1) made during plan 39-02's own planning, to avoid unnecessary
  `Http4kConsumerProofTest.kt` cross-phase coupling while Phase 38 was still closing. Still has no dedicated
  requirement ID. Routed to Phase 41/future — see `deferred-items.md`.
- **The full blanket gate (both matrix legs, all six commands, `--rerun-tasks`) was NOT re-run at this plan's
  own closing time** — deferred to a milestone-end v1.5 full rerun covering Phases 39/40/41 together, per
  explicit user direction. See "Blanket Gate" section above and `deferred-items.md`'s own third entry.
- **`kotlinx-datetime`'s own remaining 6 skip entries stay unfixed** (`evidence/39-03-kotlinxdatetime-
  rung3-scala-3.9.0.txt`'s own `skipped (6)` list — `LocalDateRange`/`YearMonthRange` field-shape gaps,
  three `atDate` overload-resolution mismatches, and one genuinely-nonexistent `optional$default` abstract
  member) — all confirmed PRE-EXISTING and OUT OF Phase 33/39 SCOPE by their own markers in that same
  evidence file, none of them DEFAULTBRIDGE-01-shaped (none mention `OverloadMarker`/`youShallNotPass`).
- **A dedicated `localDateTimeToInstant` exercise was NOT added** — 39-RESEARCH.md's own Open Question 3
  cheap-widening suggestion, deliberately out of this plan's own Task 1 literal scope (39-03-SUMMARY.md's own
  key-decision), named explicitly rather than silently skipped since the fix mechanism is general and the two
  exercised targets (`atStartOfDayIn`/`toInstant`) already prove it.
