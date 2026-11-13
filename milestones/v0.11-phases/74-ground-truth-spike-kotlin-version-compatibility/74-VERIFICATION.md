---
phase: 74-ground-truth-spike-kotlin-version-compatibility
verified: 2026-10-08T00:00:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 74: Ground-Truth Spike -- Kotlin Version Compatibility Verification Report

**Phase Goal:** Measure, via real `./gradlew` compiles and kctfork-driven differential tests — NOT reasoned
from docs — whether `kettle-compiler-plugin`'s `src/main` actually compiles and runs correctly against real
Kotlin `1.9.25`/`2.0.21` compiler coordinates, whether kctfork `0.4.1`/`0.6.0` actually drive
`KettlePluginRegistrar` correctly, and whether the rest of the module graph compiles cleanly under Kotlin
Gradle Plugin `1.9.25`/`2.0.21` — producing a GO/NO-GO/ADJUST-SCOPE verdict that scopes Phase 76's actual work.

**Verified:** 2026-10-08
**Status:** passed
**Re-verification:** No -- initial verification

## Goal Achievement

### Observable Truths (ROADMAP Phase 74 Success Criteria, used as must-haves per Option B)

| # | Truth (ROADMAP SC) | Status | Evidence |
|---|---|---|---|
| 1 | SC1: Real `./gradlew :kettle-compiler-plugin:compileKotlin -PkotlinVersion={1.9.25,2.0.21}` result recorded, compiles cleanly or fails with located/diagnosed error | VERIFIED | `evidence/74-02-module-graph-lockstep.txt` lines 293-296 (`KSPIKE01-LITERAL-*-OUTCOME: COMPILE-FAILED` + exact `e:` file:line errors) plus `evidence/74-01-compiler-api-compile.txt` lines 361-386 (API-isolated companion measurement, 55/73 classified `e:` errors with exact symbols/files) |
| 2 | SC2: At least one differential test runs through kctfork 0.4.1 (1.9.x leg) and 0.6.0 (2.0.21 leg), pass/fail recorded per line, including whether forcing 0.4.1's bundled 1.9.23-\>1.9.25 works cleanly | VERIFIED | `evidence/74-03-kctfork-drive.txt` lines 247-272+ (`## Machine-readable` block: L0/L1/L2/L3/CTL rows, `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`) |
| 3 | SC3: Full module graph compile status recorded per module under KGP 1.9.25/2.0.21 | VERIFIED | `evidence/74-02-module-graph-lockstep.txt` 72-cell `KSPIKE03-G9-*` census (12 modules x {MAIN,TEST} x {2.4.0,2.0.21,1.9.25}), quoted verbatim and spot-checked against VERDICT.md |
| 4 | SC4: Existing IR-shape-sensitive tests run for real against 1.9.x vs 2.0.x/2.4.x, any K1/K2 divergence documented | VERIFIED | `evidence/74-04-ir-shape-divergence.txt` lines 154, 269-282 (`KSPIKE04-K1-K2-DIVERGENCE: observed`, full-suite 601/550/536 test counts, divergence summary quoted verbatim in VERDICT.md) |
| 5 | SC5: Written GO/NO-GO/ADJUST-SCOPE verdict document exists, naming Phase 76's actual required scope | VERIFIED | `74-VERDICT.md` present, 460 lines, renders one section per SC1-5, ends with `KSPIKE-VERDICT: NO-GO`, `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling` |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `evidence/kspike-force.init.gradle` | Re-runnable measurement-only Gradle init script | VERIFIED | Exists, 1190 bytes, referenced by 74-01/74-02/74-03 |
| `evidence/74-01-compiler-api-compile.txt` | API-isolated compile transcript + machine-readable block | VERIFIED | 35267 bytes, contains `## Machine-readable` with 26 KSPIKE01-* lines, quotes match VERDICT.md verbatim |
| `evidence/74-01-compat-{1.9.25,2.0.21}.patch` | javap-verified compat patches | VERIFIED | Both present (11848, 7092 bytes); diffstats quoted in evidence match VERDICT.md (2 files/16 lines, 3 files/18 lines) |
| `evidence/74-02-module-graph-lockstep.txt` | Literal SC1 command + full module-graph census | VERIFIED | 22539 bytes, contains 72-cell `KSPIKE03-G9-*` census + `KSPIKE01-LITERAL-*` keys, spot-checked verbatim |
| `evidence/74-02-scratch-build-edits.patch` | Scratch Gradle-downgrade device (declared unneeded) | VERIFIED (trivial) | 26 bytes -- consistent with VERDICT.md's own disclosure `KSPIKE03-SCRATCH-NEEDED: no` (device built but never needed) |
| `evidence/74-03-harness-{0.4.1,0.6.0}.patch` | kctfork test-harness patches | VERIFIED | Both present (1327, 26 bytes) |
| `evidence/74-03-kctfork-drive.txt` | kctfork differential transcript + machine-readable block | VERIFIED | 25940 bytes, `## Machine-readable` block with L0/L1/L2/L3/CTL rows, matches VERDICT.md quotes verbatim |
| `evidence/74-04-KspikeIrShapeDumpTest.kt.txt` | Version-neutral IR declaration-origin dump probe | VERIFIED | 5156 bytes |
| `evidence/74-04-irdump-{1.9.x,2.0.21,2.4.0}.txt` | Per-version IR dumps | VERIFIED | All three present |
| `evidence/74-04-ir-shape-divergence.txt` | IR-shape test + full-suite census | VERIFIED | 24960 bytes, `## Machine-readable` block, divergence summary matches VERDICT.md verbatim |
| `74-VERDICT.md` | Written GO/NO-GO/ADJUST-SCOPE verdict | VERIFIED | 460 lines, present, substantive (not a stub), covers all 5 SCs + Phase 76 scope + new findings + explicit disclaimers |

All 11 declared artifacts across the 5 plans' frontmatter exist and are substantive. (Note: `gsd-tools.cjs verify artifacts` errored with "No must_haves.artifacts found in frontmatter" on all 5 plans -- this is a parser limitation with this phase's multi-line quoted YAML strings, not a content gap; artifacts were verified directly via `ls`/`grep`/`Read` against the frontmatter's declared paths instead.)

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `evidence/kspike-force.init.gradle` | `:kettle-compiler-plugin` compileClasspath/testCompileClasspath/testRuntimeClasspath | `resolutionStrategy.eachDependency useVersion` | WIRED | Confirmed pattern used across 74-01/74-02/74-03's measurements (consistent coordinate-forcing results across all three plans) |
| `evidence/74-01-compiler-api-compile.txt` | `evidence/74-01-compat-*.patch` | `KSPIKE01-COMPAT-*-DIFFSTAT` lines | WIRED | Diffstat lines present and match actual patch file sizes |
| `evidence/74-03-kctfork-drive.txt` | `evidence/74-03-harness-*.patch` | per-leg harness patch application | WIRED | L1/L2 (0.4.1) and L3 (0.6.0) rows present with harness patches referenced |
| `74-VERDICT.md` | all four evidence files (74-01, 74-02, 74-03, 74-04) | quoted `## Machine-readable` blocks with source file named | WIRED | Spot-checked a sample of quoted keys (KSPIKE01-BASELINE/API-*, KSPIKE01-LITERAL-*, KSPIKE03-G9-2.4.0-OUTCOME, KSPIKE03-GRADLE9-BLOCKS-*, KSPIKE02-L1/L2-*, KSPIKE04-1.9-LEG, KSPIKE04-FULLSUITE-*, KSPIKE04-K1-K2-DIVERGENCE/DIVERGENCE-SUMMARY) against the evidence files directly -- all match verbatim, no fabricated or altered quotes found |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|---|---|---|---|---|
| KSPIKE-01 | 74-01, 74-02 | Measure whether `kettle-compiler-plugin`'s `src/main` compiles against real Kotlin 1.9.25/2.0.21 compiler coordinates | SATISFIED | REQUIREMENTS.md row ticked `[x]`, outcome note "FAILS on both (55/73 real e: errors)... KSPIKE01-SINGLE-SOURCE-VIABLE: no" -- matches evidence exactly, not overstated |
| KSPIKE-02 | 74-03 | Measure whether kctfork 0.4.1/0.6.0 actually drive `KettlePluginRegistrar` correctly | SATISFIED | REQUIREMENTS.md row ticked `[x]`, outcome note accurately distinguishes "pairings resolve as documented, free of kctfork-API-uncleanliness" from "every real differential test still FAILs end to end" due to classpath ceiling -- matches evidence, correctly nuanced (not conflating kctfork defect with classpath issue) |
| KSPIKE-03 | 74-02 | Measure whether rest of module graph compiles cleanly under KGP 1.9.25/2.0.21 | SATISFIED | REQUIREMENTS.md row ticked `[x]`, outcome note "NO, 3 independent real breaks found... Gradle itself does NOT block KGP application" -- matches 72-cell census and `KSPIKE03-GRADLE9-BLOCKS-KGP-*: no` exactly |
| KSPIKE-04 | 74-04 | Measure whether K1/K2 IR-shape divergence is observable | SATISFIED | REQUIREMENTS.md row ticked `[x]`, outcome note quotes `KSPIKE04-K1-K2-DIVERGENCE: observed` plus the shared classpath-ceiling caveat -- matches evidence |
| KSPIKE-05 | 74-05 | Document GO/NO-GO/ADJUST-SCOPE verdict | SATISFIED | REQUIREMENTS.md row ticked `[x]`, outcome note quotes `KSPIKE-VERDICT: NO-GO` and `PHASE76-SCOPE` string verbatim matching `74-VERDICT.md`'s own final block |

No orphaned requirements: every KSPIKE-* ID in REQUIREMENTS.md's "Ground-Truth Spike (KSPIKE)" section (01-05) is claimed by exactly one or more plan's `requirements:` frontmatter field (KSPIKE-01: 74-01+74-02; KSPIKE-02: 74-03; KSPIKE-03: 74-02; KSPIKE-04: 74-04; KSPIKE-05: 74-05, which also lists all four as a bookkeeping cross-reference). REQUIREMENTS.md's tracker table (lines 71-75) also lists all five as `Validated` under `Phase 74`, consistent with the per-ID bullets above.

### Anti-Patterns Found

None applicable. This is a measurement-spike phase whose deliverables are evidence transcripts and a verdict
document, not application source code -- the standard stub-detection patterns (empty React handlers, stub API
routes, TODO/FIXME placeholders) do not apply to this artifact class. Scanned the verdict and evidence files
for `TODO|FIXME|XXX|HACK|PLACEHOLDER` markers as a sanity check:

```
$ grep -rn "TODO\|FIXME\|XXX\|HACK|PLACEHOLDER" 74-VERDICT.md evidence/*.txt
(no matches)
```

No blockers found.

### Scope Compliance

Verified directly via `git log --name-only --grep='docs(74'` (13 matching commits, broader than the verdict's
own self-reported count of 10 -- explainable as a self-referential snapshot the verdict took before its own
`6b08ff74`/`1cac6a02`/`2863feb6` closing commits existed, not a discrepancy in the underlying claim). All 28
unique files touched across all 13 commits fall under `.planning/` only (`.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md`, `.planning/STATE.md`, and files under
`.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/`). Zero `src/` files, zero Gradle build
files. `git worktree list` shows only this repo's root worktree and one unrelated pre-existing agent worktree
(`.claude/worktrees/agent-ad1b61cfc2f85af33`) -- no `kettle-kspike-74*` leftover worktrees. Scope compliance
confirmed independently of the verdict's own `SCOPE-*: 0` claims.

### Human Verification Required

None. This phase's deliverable is a measurement record and written verdict, fully checkable by reading the
evidence files and verdict document directly, which this verification did.

### Gaps Summary

No gaps found. All 5 ROADMAP success criteria are backed by real, spot-checked evidence (quoted
machine-readable keys in `74-VERDICT.md` match the underlying evidence files verbatim in every sample checked).
All 5 KSPIKE-01..05 requirements are ticked in REQUIREMENTS.md with outcome notes that accurately reflect what
was measured (notably, the phase delivered an honest NO-GO rather than a softened or inflated result, and
explicitly flags what it does NOT claim -- kctfork 0.14.0/Kotlin 2.4.20 untested, K2-on-1.9 untested, excluded
test files unmeasured). Scope compliance is clean: zero production source or build file changes across all 13
phase commits, zero leftover worktrees. No orphaned requirements. The phase achieved its goal: a real,
measured (not reasoned-from-docs) GO/NO-GO verdict that concretely scopes Phase 76's required work (three
items: kctfork matrix-indexing, per-Kotlin-major source variants, and a newly-discovered
`inheritClassPath`/stdlib-ceiling fix that neither ROADMAP's own anticipated branches covered).

---

_Verified: 2026-10-08_
_Verifier: Claude (gsd-verifier)_
