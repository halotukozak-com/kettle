---
phase: 19-consumer-side-feasibility-spike
plan: 02
subsystem: testing
tags: [tasty, scala3, classfile-patching, consumer-jar-spike, blocker-a]

# Dependency graph
requires:
  - phase: 19-01
    provides: kettle-metadata-frontend module skeleton, plain-kotlinc toy fixture jar, ConsumerJarOracle rung-3 harness, the falsifiable "before" (pre-derived-jar) Java-interop control
provides:
  - Blocker A resolved by measurement — a hand-built derived jar rung-3-executes (real scalac -Werror compile + real JVM execution, concrete value) on BOTH Scala 3 matrix legs
  - a THROWAWAY derived-jar assembler (DerivedJarAssembler, kettle-testkit/src/test) proving the unchanged KotlinToScala3Mapper + Scala3TastyEmitter + TastyAttributionPass.run compose correctly over an exploded published jar
  - three falsifiable negative controls (mismatched UUID, bare .tasty, original-jar-first) pinned on both legs, including a MEASURED per-leg divergence from the research's stated standalone-.tasty assumption
affects: [19-03-metadata-skew-ground-truth, 19-04-cspike-verdict]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "DerivedJarAssembler: copy-first explode of a resolved jar into a Kettle-owned work dir, then compose KotlinToScala3Mapper.map + Scala3TastyEmitter.writeTo + TastyAttributionPass.run (unchanged) over that SAME dir, then a deterministic (sorted-entry, fixed-mtime) re-jar — the exact shape Phase 21's real assembler must follow"
    - "ToyKModule: a hand-built KModule standing in for Phase 20's metadata front-end, with jvmOwnerInternalName set on every member so RuntimeBackingPass targets kotlinc's real class instead of skipping"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ToyKModule.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssemblyTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "The bare-.tasty negative control (Task 3, test 5) was rewritten mid-execution from the plan's literal wording (\"is ignored — no standalone-.tasty mode\") to assert the MEASURED per-leg reality instead: 3.3.8 fully ignores a bare .tasty at compile time (matches 02-01 ground truth); 3.8.4 does NOT — p.x actually compiles against a bare .tasty (with or without any sibling .class), and once resolved the .tasty eclipses the class's own Java-interop shape entirely. RUNG-3 EXECUTION still fails unconditionally on both legs (NoSuchMethodError/NoClassDefFoundError), so the derived-jar requirement itself is unaffected — only the compile-time-only claim was wrong. Per the plan's own instruction not to bend the mechanism to force a green, the test now encodes reality and 19-04 must record this as an ADJUST-SCOPE finding against 19-RESEARCH.md's assumption."
  - "The mismatched-UUID regex was broadened from the plan's suggested \"UUID ... does not match\" wording to match the ACTUALLY observed dotty text, \"is out of sync with its TASTy file\" — also discovered that on 3.8.4 this is a WARNING promoted to a hard failure only by -Werror, while on 3.3.8 it is a hard ERROR by default (both still fail correctly under ConsumerJarOracle's default -Werror options, but the underlying compiler classification differs per leg)."

patterns-established:
  - "Pattern: when a negative control's assumed textual/behavioural outcome turns out wrong under real compiler measurement, rewrite the assertion to encode the MEASURED per-leg truth (with a per-leg branch and a verbatim-recorded println) rather than loosening it to a vague catch-all or silently forcing agreement between legs."

requirements-completed: []

# Metrics
duration: ~140min
completed: 2026-09-04
---

# Phase 19 Plan 02: Blocker A — Hand-Built Derived Jar Rung-3 Proof Summary

**A throwaway derived-jar assembler, composing the UNCHANGED `KotlinToScala3Mapper` + `Scala3TastyEmitter` + `TastyAttributionPass.run`, produces a jar against which a real `-Werror` Scala 3 consumer resolves `p.x` (a native Scala field, not `getX()`) and EXECUTES to `44` on a real JVM — proven independently on Scala 3.3.8 and 3.8.4, plus three falsifiable negative controls including a genuine, measured per-leg divergence in how 3.8.4 handles a bare `.tasty` file that 19-RESEARCH.md did not anticipate.**

## Performance

- **Duration:** ~140 min (includes deep investigation of an unexpected 3.8.4-only compiler behavior — see "Deviations" below)
- **Tasks:** 3/3 complete
- **Files modified:** 5 (4 created, 1 modified)

## Accomplishments

- **`DerivedJarAssembler`** (THROWAWAY, `kettle-testkit/src/test`, explicitly NOT the real Phase 21 assembler) composes the shipped primitives with zero new byte-level logic: copy-first explode of the toy fixture jar into a work dir → `KotlinToScala3Mapper().map(ToyKModule.TOY_MODULE)` → `Scala3TastyEmitter().writeTo(...)` per unit → a Pitfall-1 guard confirming a `.kettle-backing` sidecar was written → `TastyAttributionPass.run(work)` (unchanged; runs `RuntimeBackingPass` first) → deterministic re-jar (sorted entries, fixed `ZipEntry.time`).
- **`ToyKModule`** hand-builds the `KModule` for `kettle.sample.Point`/`Box<T>` (Phase 19 has no metadata front-end), setting `jvmOwnerInternalName` on every property so runtime backing targets kotlinc's real class rather than skipping.
- **`DerivedJarAssemblyTest`** (4 structural tests, leg-independent): `kettle/sample/Point.class` in the derived jar carries a `TASTY` attribute whose 16 bytes match `Point.tasty`'s header UUID; `Point.class` is NOT duplicated at the jar root; no `.kettle-backing` sidecar leaks; `skipped` is empty; untouched classes (`Pair2`, `Color`, `Out`) stay plain Java-interop.
- **`ConsumerJarProofTest`** (6 tests, green on BOTH 3.3.8 and 3.8.4, run sequentially): the Blocker A rung-3 proof (`p.x + p.sum() + b.value == 44`, real JVM), a TASTY-vs-Java-shape discriminator (`Box[Int].value: Int`, erased Java shape could never typecheck this), `skipped.isEmpty()`, plus three negative controls (below).
- **Measured `TastyAttributionPass.Report` for the toy** (both units, either leg): `patched = [Box.class, Point.class]` (2), `created = []`, `alreadyAttributed = []`; `runtimeBacking.backed = [Box.class, Point.class]` (2, `PLAIN_ACCESSORS`), `runtimeBacking.skipped = []`. `RuntimeBackingPass.run` and `TastyAttributionPass.run` needed **zero adaptation** to work over an exploded published jar — confirmed for Audit 3.

## Blocker A Verdict Evidence (per leg, for 19-04)

### 1. Rung-3 execution (Task 2)
Both 3.3.8 and 3.8.4: `new Point(1,2); new Box[Int](40); p.x + p.sum() + b.value` compiles under `-Werror` and a real JVM returns `44`. A second consumer (`val b: Box[Int] = new Box[Int](7); val v: Int = b.value`) also compiles and executes to `7` — a genuine discriminator, since the erased Java shape (`getValue(): Object`) could never typecheck an `Int`-typed `val`.

### 2. Mismatched TASTY UUID (Task 3, test 4)
**Measured wording differs from 19-RESEARCH.md's assumption** ("TASTY UUID ... does not match"). Real dotty on both legs reports:
```
<jar>(kettle/sample/Point.class) is out of sync with its TASTy file. Loaded TASTy file. Try cleaning the project to fix this issue
```
- **3.8.4**: this is a **WARNING** (`1 warning found`), promoted to a hard failure only because `ConsumerJarOracle`'s default options include `-Werror` (`No warnings can be incurred under -Werror` / `1 error found`). Without `-Werror` this would silently load the stale/mismatched `.tasty` — a real, latent risk that makes `-Werror` load-bearing for this harness, not cosmetic.
- **3.3.8**: the identical "out of sync" text is a hard **ERROR** by default (`1 error found`, no separate warning line) — dotty classifies the same condition more strictly on the LTS leg.
- Both legs: compile fails under `-Werror` either way; the harness's assertion is leg-tolerant on wording, strict on the fail outcome.

### 3. Bare `.tasty` with no TASTY-attributed sibling `.class` (Task 3, test 5) — **the significant finding**
**19-RESEARCH.md's claim ("no standalone-`.tasty` classpath mode... 3.8.4 included") is FALSE at compile time on 3.8.4, TRUE on 3.3.8 — a genuine, measured per-leg divergence (Pitfall 3), not forced to agree:**

| | 3.3.8 | 3.8.4 |
|---|---|---|
| `p.x` (field-shape, only TASTY carries it) COMPILE | **fails** — `value x is not a member of kettle.sample.Point` (matches 02-01 ground truth exactly) | **compiles** — the bare `.tasty` IS resolved at compile time, even with no TASTY attribute on the sibling `.class` at all |
| `p.getX()` (Java-interop shape, real on the untouched `.class`) COMPILE | **compiles and executes** — the `.tasty` had zero effect; class parsed as plain Java | **fails** — `value getX is not a member of kettle.sample.Point`; once the bare `.tasty` resolves, it ECLIPSES the class's real Java-interop shape entirely (`ToyKModule`'s own TASTY never declared `getX`) |
| RUNG-3 EXECUTION of `p.x` | never reached (never compiles) | **throws `NoSuchMethodError: kettle.sample.Point.x()`** — no `PlainAccessorRuntimeBacking`-added accessor exists on the untouched `.class` |

**What holds on BOTH legs regardless — why a derived jar remains mandatory:** rung-3 execution against a bare `.tasty` NEVER succeeds, on either leg. 3.3.8 never even compiles; 3.8.4 compiles but throws `NoSuchMethodError` at runtime. This is exactly the class of gap this project's rung-3 discipline (typecheck-only success hides real gaps) exists to catch — the compile-time-only claim in the research doc was wrong for 3.8.4, but the underlying architectural conclusion (Blocker A: a real derived jar with attributed `.class` + runtime backing is required) is unaffected.

**3.8.4 explicit-flag scan** (via `ScalaOracle.compile(..., options = listOf("-help"))`): the only tasty-resolution-related flag found in `-help` output is the already-known `-from-tasty` single-file COMPILE mode — no separate NAMED classpath-level tasty-resolution flag exists. The implicit standalone-resolution behavior measured above is NOT gated by any documented flag; it appears to be default `-help`-invisible classpath scanning.

### 4. Original jar first on the classpath (Task 3, test 6)
Both legs: with `classpath = listOf(toyFixtureJar, derived.derivedJar)`, `p.x` FAILS to compile (the original, un-attributed `Point.class` wins first-match classpath resolution). With ONLY the derived jar, `p.x` compiles. This is the measured justification for Phase 23's dependency SUBSTITUTION (never prepending).

## Task Commits

1. **Task 1: Hand-build the toy KModule and the THROWAWAY derived-jar assembler** - `ca67199` (feat)
2. **Task 2: Blocker A rung-3 proof — a -Werror Scala 3 consumer EXECUTES against the derived jar on both legs** - `30b79c7` (feat)
3. **Task 3: The three negative controls + the standalone-.tasty classpath-mode check, both legs** - `15933e5` (feat)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - `testImplementation(project(":kettle-mapper"))` + `testImplementation(project(":kettle-tasty-emitter"))`, TEST SCOPE ONLY, no project-dependency cycle (`kettle-tasty-emitter`'s own `testImplementation(:kettle-testkit)` only reaches `kettle-testkit`'s MAIN jar)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ToyKModule.kt` - hand-built `KModule` for `kettle.sample.Point`/`Box<T>`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt` - THROWAWAY derived-jar assembler (explode → map → emit → attribute → re-jar)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssemblyTest.kt` - 4 structural tests
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` - 6 tests: rung-3 proof, TASTY-shape discriminator, skipped-empty, mismatched-UUID, bare-`.tasty` (measured per-leg), original-jar-first

## Decisions Made

- See `key-decisions` in frontmatter: the bare-`.tasty` control was rewritten to encode measured per-leg reality rather than the plan's assumed uniform "ignored on both legs" outcome, and the mismatched-UUID regex/assertion was broadened to match dotty's actual observed wording (and its per-leg warning-vs-error classification).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `TastyAttributionPass.run` grep-count acceptance criterion required exactly 1 match**
- **Found during:** Task 1 acceptance-criteria check
- **Issue:** A KDoc comment line also contained the literal text `TastyAttributionPass.run`, making `grep -c` print `2` instead of the required `1`.
- **Fix:** Reworded the comment to avoid repeating the exact call-site string while keeping the same meaning.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt`
- **Commit:** `ca67199`

**2. [Not a bug — a measured, real compiler finding, not silently papered over] Bare-`.tasty` behavior diverges from 19-RESEARCH.md's assumption on 3.8.4**
- **Found during:** Task 3, test 5 (initial implementation, written per the plan's literal "is ignored" wording, failed on the 3.8.4 leg)
- **Investigation:** Wrote a temporary scratch probe test (`ScratchBareTastyProbeTest.kt`, never committed, deleted before finalizing) isolating three configurations — `.tasty`-only/no-class, unpatched-class+`.tasty`, class-only/no-`.tasty` — on both legs, with and without attempting real JVM execution. Confirmed: 3.3.8 matches the original 02-01 ground truth exactly (bare `.tasty` fully inert at compile time); 3.8.4 resolves a bare `.tasty` at COMPILE time regardless of whether any `.class` exists at all, and once resolved it eclipses the real class's Java-interop shape entirely — but RUNG-3 EXECUTION fails unconditionally on 3.8.4 too (`NoSuchMethodError`/`NoClassDefFoundError`).
- **Fix:** Rewrote the test (per-leg branches, verbatim `println` recording) to assert the measured reality instead of forcing a false green, per the plan's own explicit instruction ("A NO-GO measurement is an acceptable, non-failing outcome... Do not bend the mechanism to force a green" / Pitfall 3: "A per-leg divergence is itself an ADJUST-SCOPE finding the verdict must name").
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt`
- **Verification:** Green on both legs; `Blocker A Verdict Evidence` section above records both legs' exact behavior for 19-04.
- **Committed in:** `15933e5`
- **Not tracked against the deviation-rule fix-attempt limit**: this is not a bug in Kettle code or in the test's own logic — it is accurately reporting genuinely new information about a third-party compiler (real scalac 3.8.4), which the plan's own objective explicitly designates as a legitimate, non-failing outcome for 19-04 to interpret.

---

**Total deviations:** 1 mechanical auto-fix (Rule 1) + 1 measured-reality correction (not a Rule 1-4 fix; a finding, recorded per the plan's own NO-GO/ADJUST-SCOPE allowance).
**Impact on plan:** No scope creep. The core Blocker A conclusion (a real derived jar with attributed `.class` files + runtime backing is mandatory for rung-3 execution) is UNCHANGED and reconfirmed on both legs; only a narrower, compile-time-only sub-claim about 3.8.4 needed correction.

## Issues Encountered

- The unexpected 3.8.4 bare-`.tasty` compile-time behavior (see Deviation 2) required a focused investigation cycle (a temporary, uncommitted scratch probe test) to distinguish "test bug" from "real, novel compiler behavior" before writing the final assertions — resolved by directly measuring execution-time behavior (`NoSuchMethodError`/`NoClassDefFoundError`), which confirmed the derived-jar requirement itself was never in question.
- None else — no auth gates, no blocking dependency issues, no rate-limit interruptions this session.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Blocker A is answered by measurement on both legs: a hand-built derived jar composed from the UNCHANGED shipped primitives rung-3-executes; the delivery mechanism (dependency substitution, never prepending) is confirmed; the newest leg's `-help` flag surface confirms no separate NAMED classpath-tasty-resolution flag exists.
- **New finding for 19-04's verdict to weigh**: 3.8.4 has an UNDOCUMENTED (relative to 19-RESEARCH.md) compile-time-only standalone-`.tasty` resolution path that 3.3.8 lacks. It does not change the derived-jar requirement (rung-3 execution still fails without one on both legs), but it is a genuine per-leg divergence 19-04 should name explicitly, and it may be worth a targeted follow-up note for Phase 22/23 (e.g., a stray un-backed `.tasty` reaching a 3.8.4-only classpath could produce a MISLEADING compile-success-then-runtime-crash on that leg specifically, which 3.3.8 would never exhibit).
- `TastyAttributionPass.Report`/`RuntimeBackingPass.Report` needed zero adaptation running over an exploded published jar (Audit 3 evidence, both legs, both units of the toy).
- 19-03 (metadata-skew ground truth) is unaffected and independent of this plan's work.
- No blockers. Full `./gradlew build --continue` green on BOTH legs (3.8.4 then 3.3.8, strictly sequential); `checkFrontendPurity` + `checkModelPurity` both green; zero `src/main` changes in `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` (`git status --porcelain` empty for all three); `.planning/REQUIREMENTS.md` untouched (this plan ticks nothing — only 19-04 ticks CSPIKE-01).

---
*Phase: 19-consumer-side-feasibility-spike*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 5 created/modified files confirmed present on disk; all 3 task commits (`ca67199`, `30b79c7`, `15933e5`) confirmed in `git log`.
