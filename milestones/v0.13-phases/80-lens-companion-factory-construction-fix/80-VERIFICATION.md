---
phase: 80-lens-companion-factory-construction-fix
verified: 2026-10-11T22:00:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 80: Lens Companion-Factory Construction Fix Verification Report

**Phase Goal:** `org.http4k.lens.Path.of(...)`'s companion-factory construction resolves against its real
derived classfile backing instead of throwing `NoSuchMethodError`, closing the one still-open Lens-API
construction gap v0.6 Phase 41 found and left honestly Pending.

**Verified:** 2026-10-11T22:00:00Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (Success Criteria from ROADMAP.md)

| # | Truth | Status | Evidence |
|---|---|---|---|
| SC1 | A real Scala 3 consumer constructs `org.http4k.lens.Path.of(...)` against the real derived http4k jar and succeeds at real JVM execution — no `NoSuchMethodError` | ✓ VERIFIED | Independently re-ran `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*"` — `` `the derived http4k Path facade really extends BiDiPathLensSpec and Path of executes on a real JVM` `` PASSED, on both the default (3.9.0) and `-PscalaTestVersion=3.3.8` Gradle-property legs (both full test runs re-executed, not reused from cache; `--rerun` used where state could have been stale) |
| SC2 | Root cause confirmed by real measurement, not assumed | ✓ VERIFIED | 80-01-SUMMARY.md's live measurement (`Path$ superName: java/lang/Object`, real `NoSuchMethodError` thrown) matches 80-RESEARCH.md's prediction; 80-GATE-EVIDENCE.md's SC2 section states the measured mechanism (same `getterSourcedSuperInit` family as QUERYFACADE-01, new case: `BiDiPathLensSpec`'s `LensSet` ctor param has zero accessible getter/bridge candidates) — independently plausible given the diff in `ModuleFacadeRuntimeBacking.kt`/`ClassFileEditor.kt` actually inspected below |
| SC3 | Permanent regression test reproduces the original `NoSuchMethodError` (RED before) and proves it fixed (GREEN after), on both Scala 3 matrix legs | ✓ VERIFIED | `Http4kConsumerProofTest.kt` exists, is committed (`03d079df`), RED-then-GREEN history confirmed via commit sequence (`03d079df` RED → `0e96d46c` GREEN); independently re-ran and confirmed GREEN on both the 3.9.0 default and the explicit `-PscalaTestVersion=3.3.8` leg at the kettle-testkit Gradle level (a genuine separate-version mechanism, confirmed by reading `kettle-testkit/build.gradle.kts`'s `scalaOracle` dependency wiring) |
| SC4 | consumer-showcase's disclosed PARTIAL for the Lens API is revisited: fixed parts reflected, permanent boundary (`Body.auto()`) stated plainly | ✓ VERIFIED | `Main.scala`'s `EventApi` now has a real `idLens = org.http4k.lens.Path.of(...)` constructed at object-init time and extracts `/events/{id}` through `idLens.extract(req)` (read directly); `verify.sh` has a `check "path lens proof: path/id"` line; README.md's Lens section states Path "fixed in v0.13 Phase 80 (PATHOF-01)" and states `Body.auto()` plainly as the one remaining permanent reified-generics boundary |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` | permanent RED→GREEN Path.of acceptance test | ✓ VERIFIED | Exists, committed, target test PASSED on independent re-run (both legs) |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` | `SuperCtorArg.HostPrivateField` mechanism | ✓ VERIFIED | `ClassFileEditorTest`'s `"a module class can source a super-constructor argument from a real private field with no getter(Path)"` and `"a HostPrivateField with a primitive descriptor is refused"` both PASSED on independent re-run |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` | fourth per-parameter precedence tier wired into `getterSourcedSuperInit` | ✓ VERIFIED | `ModuleFacadeRuntimeBackingTest`'s `PRIVATEFIELD`/`PRECEDENCE`/`DECLINE` tests (6 total covering the new tier and its precedence/decline guards) all PASSED on independent re-run |
| `examples/consumer-showcase/src/main/scala/Main.scala` | real, constructed, extracting `Path` lens | ✓ VERIFIED | `idLens` val present, wired into the `/events/{id}` route via `idLens.extract(req)` |
| `examples/consumer-showcase/verify.sh` | asserts the Path lens proof fragment | ✓ VERIFIED | `check "path lens proof: path/id"` present; independent re-run of both `./verify.sh` and `SCALA_VERSION=3.9.0 ./verify.sh` both printed the fragment and exited 0 with "verify.sh: all expected fragments present" |
| `.planning/phases/80-lens-companion-factory-construction-fix/80-GATE-EVIDENCE.md` | SC1-SC4 verdicts, full gate | ✓ VERIFIED | Exists, `PHASE80-GATE: PASS` line present, disclosed caveats stated honestly |
| `.planning/REQUIREMENTS.md` PATHOF-01 row | ticked Complete | ✓ VERIFIED | `[x]` Complete in both the requirement body and the traceability table |
| `docs/FEATURE_PARITY.md` | no stale "still open"/`NoSuchMethodError` Path claim | ✓ VERIFIED | `grep -i -E "still open|NoSuchMethodError|no committed regression test"` returns zero matches |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `ClassFileEditor.SuperCtorArg.HostPrivateField` | `ModuleFacadeRuntimeBacking.getterSourcedSuperInit` | fourth candidate tier wired per-parameter, below real getter/bridge | WIRED | `0e96d46c`'s diff adds `SuperCtorArgCandidate.PrivateField`, a `visitField` override, and explicit three-way precedence logic; confirmed by passing `PRECEDENCE` test ("a real access$get bridge still wins over a reflective private-field read") |
| `Main.scala`'s `idLens` | `org.http4k.lens.Path.of(...)` companion factory | real derived jar classfile | WIRED | Measured end-to-end: `verify.sh` prints `path lens proof: path/id` and `GET /events/1 -> 200`, both from a real forked JVM execution against the real derived jar |
| `Http4kConsumerProofTest` | `ModuleFacadeRuntimeBacking` fix | real derivation pipeline, not a mock | WIRED | Test derives the real `http4k-core-6.58.0.0.jar` via `derive(tmp)` and asserts on the real classfile's `super_class` and real JVM execution outcome — not a stub |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| PATHOF-01 | 80-03 | `Path.of(...)` companion-factory construction no longer throws `NoSuchMethodError` | ✓ SATISFIED | All SC1-SC4 verified above; REQUIREMENTS.md ticked `[x]` Complete |

No orphaned requirements found for Phase 80 in REQUIREMENTS.md.

### Anti-Patterns Found

None found in the files touched by this phase's commits. `HostPrivateField`'s implementation has no
try/catch swallowing (explicitly documented and confirmed as a deliberate "fail loudly" design choice, not
a stub-hiding pattern). No TODO/FIXME/placeholder markers in the diffed files
(`ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt`, `Http4kConsumerProofTest.kt`, `Main.scala`).

### Independent Verification Performed (beyond reading summaries)

1. `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*"` — BUILD SUCCESSFUL, all 14 tests
   PASSED including the target Path test, on the default (3.9.0) leg.
2. Same test re-run with `-PscalaTestVersion=3.3.8` (a genuine separate-version Gradle mechanism, confirmed
   by reading `kettle-testkit/build.gradle.kts`'s `scalaOracle` dependency construction, not sbt's `++`
   cross-build) — BUILD SUCCESSFUL, same test PASSED.
3. `./gradlew :kettle-tasty-emitter:test --rerun` — BUILD SUCCESSFUL, all tests PASSED, including
   `ValueClassMemberBridgeRuntimeBackingTest`, `ValueClassRuntimeBackingSpecTest`, `StdlibSymbolsTest`, and
   (separately re-run and grepped) the specific `ClassFileEditorTest`/`ModuleFacadeRuntimeBackingTest`
   `PRIVATEFIELD`/`PRECEDENCE`/`DECLINE` tests for the HostPrivateField tier.
4. `examples/consumer-showcase/verify.sh` (3.3.8, no env var) — real end-to-end run (gradlew publish, sbt
   publish, sbt run), printed `path lens proof: path/id`, `GET /events/1 -> 200`, and
   `verify.sh: all expected fragments present`, exit 0.
5. `SCALA_VERSION=3.9.0 ./verify.sh` — same fragments present, exit 0. **Caveat found** (see below).
6. `git log --oneline -15` plus explicit `git show --stat` on all 8 named commits — all present, each
   touches only the file(s) its summary claims.
7. `grep -i -E "still open|NoSuchMethodError|no committed regression test" docs/FEATURE_PARITY.md` — zero
   matches.
8. `.planning/REQUIREMENTS.md` — PATHOF-01 is `[x]` Complete in both the requirement body and the
   traceability table.
9. Read `Main.scala` and `README.md` directly (not just summaries) — confirmed the real `idLens` wiring and
   the README's honest SC5 narrative (Path fixed, `Body.auto()` stated as a permanent boundary).

### Minor Caveat (non-blocking, not a Phase 80 gap)

`SCALA_VERSION=3.9.0 ./verify.sh` prints `Falling back consumer-showcase to listed 3.3.8 instead of
unlisted 3.9.0` — because `examples/consumer-showcase/build.sbt` has never declared `crossScalaVersions`
(confirmed via `git log` on `build.sbt`: unchanged since Phase 34, long before Phase 80), sbt's `++3.9.0`
silently falls back to the pinned 3.3.8 every time, for every phase that has ever used this script. This
means `80-GATE-EVIDENCE.md`'s SC4 claim of having run the showcase "on both Scala matrix legs" is not
literally true at the sbt layer — both invocations actually execute 3.3.8. This is a **pre-existing
limitation of the example's build config, unrelated to and not introduced by Phase 80** (it predates Phase
80 by many phases), and it does not affect SC1/SC2/SC3, which were independently confirmed to genuinely
exercise both Scala legs at the `kettle-testkit` Gradle-property level (`kettleScalaLatestVersion=3.9.0`
default vs. explicit `-PscalaTestVersion=3.3.8`, a real separate oracle-classpath mechanism). Worth a
follow-up ticket to add `crossScalaVersions` to the showcase's `build.sbt` or to stop claiming a
dual-leg showcase run, but it does not block Phase 80's own goal achievement and is not a PATHOF-01 defect.

### Human Verification Required

None. All success criteria were independently, programmatically re-verified against real test runs and
real file contents, not just SUMMARY claims.

### Gaps Summary

No gaps found. All four ROADMAP success criteria for Phase 80 (PATHOF-01) are genuinely achieved:

- The real root cause was measured, not assumed, and matches the stated mechanism.
- The fix (`HostPrivateField` fourth super-ctor-arg tier) is real, non-trivial, committed, and independently
  re-tested as passing — not a stub.
- The permanent acceptance test exists, has a genuine RED-then-GREEN commit history, and independently
  re-passes on both genuine Scala-version legs at the Gradle/testkit layer.
- consumer-showcase's Lens-API PARTIAL disclosure is genuinely revisited: the Path lens is really
  constructed and really used in a real route, `verify.sh` asserts it, and the README states both the fix
  and the one remaining permanent boundary (`Body.auto()`) plainly and accurately.
- Bookkeeping (REQUIREMENTS.md, ROADMAP.md, FEATURE_PARITY.md) is consistent and leaves no stale claims.

The one caveat found (consumer-showcase's sbt script never genuinely switches to 3.9.0) is a disclosed,
pre-existing, out-of-scope limitation that does not undermine Phase 80's own goal achievement, since the
genuine dual-leg proof lives at the `kettle-testkit` Gradle layer, which was independently confirmed to
really vary the Scala oracle version.

---
*Verified: 2026-10-11T22:00:00Z*
*Verifier: Claude (gsd-verifier)*
