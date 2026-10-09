---
phase: 76-compiler-plugin-multi-version-support
verified: 2026-10-09T06:10:04Z
status: passed
score: 7/7 must-haves verified
---

# Phase 76: Compiler-Plugin Multi-Version Support Verification Report

**Phase Goal:** Make the compiler-plugin (IR) path actually compile and pass its acceptance/differential
suite against all three target Kotlin lines — or an honestly disclosed partial subset.
**Verified:** 2026-10-09T06:10:04Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `./gradlew :kettle-compiler-plugin:test/testKt19/testKt20` genuinely compile and pass (not cached) | ✓ VERIFIED | Fresh `--rerun-tasks --continue` invocation (not relying on UP-TO-DATE), `BUILD SUCCESSFUL in 13m 52s`, independently re-parsed JUnit XML: `test` 601/0 failures/0 errors, `testKt19` 514/0/0, `testKt20` 528/0/0 — exact match to all SUMMARY/GATE-EVIDENCE claims |
| 2 | `gradle/libs.versions.toml`'s kctfork entries are genuinely matrix-indexed per line (KPLUG-01) | ✓ VERIFIED | `kctfork = "0.14.0"`, `kctfork-core-kt19 = {...version="0.4.1"}`, `kctfork-core-kt20 = {...version="0.6.0"}` present; prior gate evidence's dependency-resolution proof shows each configuration (`testKt19RuntimeClasspath`/`testKt20RuntimeClasspath`/`testRuntimeClasspath`) resolving its own distinct pairing |
| 3 | Compat seam (`compatKt24`/`compatPre22`/`compatKt19`/`compatKt20`) genuinely compiles against all three lines with zero literal Kotlin version strings in build.gradle.kts (KPLUG-02) | ✓ VERIFIED | `grep -nE "1\.9\.25\|2\.0\.21\|2\.4\.20" kettle-compiler-plugin/build.gradle.kts` → empty; `grep -rnE "IrParameterKind\|MESSAGE_COLLECTOR_KEY\|JvmStandardClassIds\|..." src/main/kotlin` → only one unrelated hit (`KettleCommandLineProcessor.pluginId`, a `CommandLineProcessor` override, not `CompilerPluginRegistrar` — confirmed by reading the file); compatKt24/IrCompat.kt and compatPre22/IrCompat.kt both define the full matching set of `kettle*` functions with the expected per-line bodies |
| 4 | Exclusion ledgers are real, wired into the build, and categories are honest (not decorative) | ✓ VERIFIED | kt19.txt/kt20.txt contain 29/28 entries each with 3 `\|`-separated fields and a real category; spot-checked row-vs-test-count arithmetic (`ArrowEitherAcceptanceTest` etc. each have multiple `@Test` methods, summing correctly to the claimed 57 CONSTRUCT-ABSENT / 17+3 K1-BEHAVIOURAL test counts); independently-run XML confirms the 2 API-ABSENT files (ContextParameterIrProbeTest/ExtensionReceiverIrProbeTest) are genuinely absent from testKt19/testKt20's result directories while present and passing on the default leg |
| 5 | All 6 plans' requirement IDs cross-reference REQUIREMENTS.md correctly; KPLUG-01/02/03 Validated, KOTVER-03(b)/05(b) upgraded | ✓ VERIFIED | Plans 76-01..76-06 collectively declare KPLUG-01/02/03 plus inherited KOTVER-03/05; REQUIREMENTS.md ticks all five `[x]` with delivered-citations naming concrete commits/artifacts, traceability table rows all `Validated`, no orphaned requirements found |
| 6 | ROADMAP.md and STATE.md hand-edited correctly, no corruption/truncation | ✓ VERIFIED | STATE.md is 4239 lines (matches commit message's claimed 4218→4239 growth, confirmed via `wc -l` and `git show --stat`); ROADMAP.md Phase 76 section ticked `[x]` with all 6 plan lines present and delivered-notes; milestone checklist line reads `- [x] Phase 76: ... — CLOSED 2026-10-09` |
| 7 | Stale skills genuinely corrected on disk (`.claude/` gitignored) | ✓ VERIFIED | All 5 SKILL.md files read directly from disk: `kettle-kctfork-version-pairing` (0.14.0/2.4.20 current, no `blanket-gate.sh`), `kettle-kotlin-version-matrix-cartesian` (corrected input-side model), `kettle-compiler-plugin-kotlin-api-migration` (zero `fqName.hasAnnotation` occurrences, correct ClassId-overload fix documented), `kettle-compiler-version-testing-stdlib-ceiling` (Implemented section present) |

**Score:** 7/7 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle/libs.versions.toml` | kctfork-core-kt19/-kt20 aliases | ✓ VERIFIED | Both present, frozen at 0.4.1/0.6.0, `kctfork = "0.14.0"` unchanged |
| `kettle-compiler-plugin/build.gradle.kts` | per-line source sets/tasks, zero version literals | ✓ VERIFIED | `mainKt19`/`mainKt20`/`testKt19`/`testKt20`/`testAllKotlinLines` all present; version keys read via `findProperty`, zero `1.9.25`/`2.0.21`/`2.4.20` literals |
| `src/compatKt24/.../IrCompat.kt` | current-line unified-parameter adapter | ✓ VERIFIED | `IrParameterKind`-discriminated implementation present |
| `src/compatPre22/.../IrCompat.kt` | pre-2.2 adapter | ✓ VERIFIED | `contextReceiverParametersCount`-based implementation present, matching function signatures |
| `src/compatKt19`/`compatKt20` MessageCollectorCompat.kt | per-line message-collector access | ✓ VERIFIED | Present in all four compat dirs, as listed by `ls` |
| `kotlin-line-exclusions/kt19.txt`/`kt20.txt` | honest disclosure ledgers | ✓ VERIFIED | Real, parseable 3-field entries, categories spot-check correctly against actual fixture source (e.g. Arrow's `ExperimentalExtendedContracts`, `context(...)` syntax) |
| `76-GATE-EVIDENCE.md` | SC1/SC2/SC3 evidence | ✓ VERIFIED | Present, all required headings, counts match this verification's independent fresh re-run |
| `deferred-items.md` | hand-offs (CI placement, production artifact) | ✓ VERIFIED | Present, names Phase 77/KGATE-01/02 and the unassigned production-artifact decision |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `IrModuleExtractor.kt` | compat seam (`kettle*` functions) | call-site swap | ✓ WIRED | grep for version-specific symbols in `src/main/kotlin` returns only the one confirmed-unrelated `CommandLineProcessor.pluginId` hit |
| `kettle-compiler-plugin/build.gradle.kts` | `kotlin-line-exclusions/*.txt` | ledger reader → `excludeTestsMatching`/srcDir excludes | ✓ WIRED | Fresh re-run proves the ledger is load-bearing: testKt19/testKt20 run exactly 514/528 of the shared 588-test pool, matching `588 − (excluded counts)` arithmetic, and the two API-ABSENT files are genuinely absent from those lines' JUnit result directories |
| REQUIREMENTS.md KPLUG-03 entry | `76-GATE-EVIDENCE.md` + ledgers | delivered-note citation | ✓ WIRED | REQUIREMENTS.md's KPLUG-03 line cites exact disclosed-subset counts that match the independently re-run numbers |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|-------------|-----------------|--------------|--------|----------|
| KPLUG-01 | 76-03 | kctfork becomes matrix-indexed per Kotlin line | ✓ SATISFIED | Catalog aliases + 3 independent classpath resolutions confirmed in gate evidence |
| KPLUG-02 | 76-01, 76-02, 76-03, 76-05, 76-06 | Per-Kotlin-major compat seam for IR-extraction logic | ✓ SATISFIED | Compat seam files exist, version-neutrality grep clean, 3 main compile tasks green |
| KPLUG-03 | 76-01, 76-04, 76-05, 76-06 | Suite runs/passes on all 3 lines or disclosed partial subset | ✓ SATISFIED | Fresh re-run: 601/514/528, 0 failures, disclosed ledgers accounting for every non-run test |
| KOTVER-03(b) | 76-06 (inherited from Phase 75) | Per-line compiler-plugin test mechanism, zero hardcode | ✓ SATISFIED | `test`/`testKt19`/`testKt20`/`testAllKotlinLines` distinct task names, zero literals |
| KOTVER-05(b) | 76-06 (inherited from Phase 75) | No `-PkotlinVersion`, no `blanket-gate.sh` for per-line tests | ✓ SATISFIED | Confirmed by build.gradle.kts content; no `-PkotlinVersion` references in the per-line wiring |

No orphaned requirements found — every requirement ID declared by any plan's frontmatter is accounted for in REQUIREMENTS.md, and vice versa.

### Anti-Patterns Found

None found. No TODO/FIXME/placeholder markers, no empty-body handlers, and the one grep false-positive
(`override val pluginId` on `KettleCommandLineProcessor`) was manually confirmed to be an unrelated,
out-of-scope `CommandLineProcessor` override, not a leaked version-specific `CompilerPluginRegistrar` symbol.

### Human Verification Required

None. All claims in this phase are mechanically verifiable (compile/test exit codes, grep-based structural
checks, JUnit XML counts) and were independently re-confirmed from a genuinely fresh (non-cached,
`--rerun-tasks`) Gradle invocation rather than trusting cached UP-TO-DATE results or the SUMMARY.md's own
prose claims.

### Gaps Summary

No gaps. Every must-have item in the verification brief was independently re-checked against the actual
codebase and a fresh build, and all matched the phase's own claimed state:

- Fresh (not cached) `./gradlew :kettle-compiler-plugin:test :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --rerun-tasks --continue` → `BUILD SUCCESSFUL`, independently re-parsed JUnit totals 601/0, 514/0, 528/0 — exact match to SUMMARY/GATE-EVIDENCE.
- `gradle/libs.versions.toml` kctfork aliases are genuinely matrix-indexed (0.4.1/0.6.0/0.14.0), not decorative.
- The compat seam is genuinely version-neutral in shared `src/main/kotlin` (one confirmed false-positive grep hit, manually verified unrelated); zero Kotlin version literals in `build.gradle.kts`.
- Exclusion ledgers are real, parseable, wired into the build (fresh run proves 514/528-of-588 math), and category labels spot-check against real Kotlin-version language-feature facts (`ExperimentalExtendedContracts`/`context(...)` genuinely introduced in Kotlin 2.2).
- REQUIREMENTS.md, ROADMAP.md and STATE.md bookkeeping is accurate, hand-edited, and not corrupted (STATE.md additive 4218→4239 lines, confirmed via `wc -l` and the Phase-76-closing commit's diff stat).
- The five Phase-74-excluded test files' per-line fate (RUN-PASS vs. API-ABSENT with named covering classes) was independently re-confirmed from the fresh run's own JUnit XML, matching the gate-evidence table exactly.
- The stale project skills were genuinely corrected on disk (checked directly, since `.claude/` is gitignored and not visible in git history).

---

_Verified: 2026-10-09T06:10:04Z_
_Verifier: Claude (gsd-verifier)_
