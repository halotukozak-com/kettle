---
phase: 82-arrow-package-facade-overload-matching-fix
verified: 2026-10-13T23:11:00Z
status: passed
score: 7/7 independent checks verified
---

# Phase 82: Arrow Package-Facade Overload-Matching Fix — Independent Verification Report

**Phase Goal:** A Kotlin package-facade member whose signature accepts (or default-argument-bridges to) a
`kotlin.jvm.functions.FunctionN` parameter resolves its real runtime-backing overload correctly, instead of
hitting the overload-disambiguation limit.
**Verified:** 2026-10-13
**Status:** PASSED — all 7 independently re-run/re-checked items confirm the SUMMARY/GATE-EVIDENCE claims.
**Method:** Fresh `--rerun` test execution on both Scala legs, direct source-code line inspection, fresh
`git diff --stat` across the phase's full commit range, and direct `git show HEAD:...` reads of the
documentation files. No reliance on SUMMARY/GATE-EVIDENCE text alone.

## 1. Fresh test re-run, both legs, with real assertion strings

All three target test classes were re-run fresh (`--rerun`, `~/.kettle/consumer-cache` cleared before each
Arrow run) on both the default (3.9.0) and `-PscalaTestVersion=3.3.8` legs.

| Test | 3.9.0 | 3.3.8 |
|---|---|---|
| `RuntimeBackingSpecTest` | 74 tests, 0 failures, 0 errors | 74 tests, 0 failures, 0 errors |
| `DefaultArgumentAcceptanceTest` | 15 tests, 0 failures, 0 errors | 15 tests, 0 failures, 0 errors |
| `ArrowConsumerProofTest` | 10 tests, 0 failures, 0 errors | 10 tests, 0 failures, 0 errors |

Real-Arrow skip-list count confirmed on both legs (verbatim log line):
```
ALL runtime-backing skips deriving real arrow-core-jvm (11)
```
And the targeted per-method check printed by the test itself, on both legs:
```
[ArrowConsumerProofTest] MemoizedDeepRecursiveFunction skips on Scala 3.9.0: []
[ArrowConsumerProofTest] MemoizedDeepRecursiveFunction skips on Scala 3.3.8: []
```
11 entries (down from the pre-fix 12), `MemoizedDeepRecursiveFunction$default` confirmed absent from the
list on both legs — matches the claim exactly. JUnit XML timestamps confirm these were genuinely fresh runs
(e.g. `RuntimeBackingSpecTest`'s timestamp advanced from `23:05:59` on the 3.9.0 run to `23:08:15` on the
3.3.8 rerun, despite it being a pure-JVM unit test with no Scala-leg dependency — i.e. `--rerun` genuinely
forced re-execution, not a cached report).

**VERIFIED.**

## 2. Production code change matches the claim

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`,
`Companion.buildDefaultForwarder` (function spans lines 1458–1517; the mask-driven descriptor walk itself is
lines 1488–1501, current `HEAD`):

```kotlin
1488	                val totalCount = def.params.size + forward.droppedParams.size
1489	                require(Integer.bitCount(forward.mask) == forward.droppedParams.size && forward.mask ushr totalCount == 0) {
1490	                    "${def.name}: mask ${forward.mask} does not describe ${forward.droppedParams.size} dropped of $totalCount params"
1491	                }
1492	                var suppliedIdx = 0
1493	                var droppedIdx = 0
1494	                val fullParamDescriptors = (0 until totalCount).joinToString("") { i ->
1495	                    val type = if (forward.mask and (1 shl i) != 0) {
1496	                        forward.droppedParams[droppedIdx++].type
1497	                    } else {
1498	                        def.params[suppliedIdx++].type
1499	                    }
1500	                    JvmDescriptors.descriptorOf(type)
1501	                }
```

This is a genuine mask-driven, bit-by-bit walk over every original parameter position (`0 until
totalCount`), interleaving `def.params` (kept) and `forward.droppedParams` (dropped) in true original
declaration order — not the old "supplied-then-dropped" concatenation. Confirmed by direct read of the
current file; matches 82-03-SUMMARY.md's claimed fix verbatim (line numbers shifted slightly from the
SUMMARY's own un-numbered snippet due to the later 82-04 KDoc-only edit, but the logic is identical).

**VERIFIED.**

## 3. REQUIREMENTS.md — ARROWFACADE-01

```
- [x] **ARROWFACADE-01**: A Kotlin package-facade member whose signature accepts (or default-argument-
  bridges to) a `kotlin.jvm.functions.FunctionN` parameter resolves its real runtime-backing overload.
  Confirmed root cause: the synthesized default-argument overload's `$default` descriptor listed a
  non-trailing dropped parameter last instead of at its declaration position, so the real host method was
  never found (Arrow's `MemoizedDeepRecursiveFunction`); fixed in Phase 82. The other Arrow skips once
  grouped here (`Comparison.sort` vararg bound erasure, `kotlin.Result` and `Nothing` erasure in the `Raise`
  DSL) are distinct causes, recorded in docs/FEATURE_PARITY.md.
```
Checkbox is `[x]`; description names the confirmed root cause (non-trailing `$default` descriptor ordering),
not the old 4-symptom umbrella. Traceability table: `| ARROWFACADE-01 | Phase 82 | Complete |`.

**VERIFIED.**

## 4. ROADMAP.md — Phase 82 SC1 wording corrected

Current SC1 text (Phase 82 section):
```
1. Real published Arrow's `MemoizedDeepRecursiveFunction` (a package-facade member whose defaulted,
   non-trailing `cache` parameter precedes a `kotlin.jvm.functions.Function3` parameter) is callable
   through its reduced-arity default-argument overload end-to-end from a real Scala 3 consumer against
   the real derived Arrow jar, at real JVM execution. The other Arrow skips the original wording grouped
   here (`Comparison$package$.sort`'s vararg bound erasure, `kotlin.Result` and `kotlin.Nothing` erasure
   in the `Raise` DSL) are measured-distinct causes recorded in docs/FEATURE_PARITY.md's Known gaps, and
   `Either$package$.NicheAPI`/`RedundantAPI` are not members of the pinned jar at all — none are part of
   this phase.
```
Names only `MemoizedDeepRecursiveFunction` as in-scope, explicitly carves out the other three original
symptoms as measured-distinct and out of scope. Matches the claim.

**VERIFIED.**

## 5. No regression — ArrowTransformAcceptanceTest (Gradle SC2 path), default leg

Independently re-run fresh (`~/.kettle/consumer-cache` cleared, `--rerun --info`): `BUILD SUCCESSFUL`, JUnit
XML `tests="1" failures="0" errors="0"`. Real execution output, byte-identical to the value recorded in
82-GATE-EVIDENCE.md/82-03-SUMMARY.md:
```
[ArrowTransformAcceptanceTest] executed ArrowTransformConsumer.run() on Scala 3.9.0 => Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both scores provided, summing,7);1;99
```

**VERIFIED.**

## 6. docs/FEATURE_PARITY.md at HEAD — new Arrow 3-way split + sbt/Mill probe finding

`git show HEAD:docs/FEATURE_PARITY.md`'s "Known gaps and limitations found along the way" section contains,
verbatim, four separate bullets (checked directly, ignoring the working tree's own unrelated pending
`@JvmStatic`/`Kind<F,A>` edits which are confirmed present only in the working tree, not at `HEAD`):

- Bounded vararg element type erased to `Object` (`Comparison.kt`'s `sort` family) — not yet fixed.
- `kotlin.Result` in a direct return/receiver position (parts of Arrow's `Raise` DSL) — not yet fixed.
- `Nothing` erased to `java.lang.Void` instead of `scala.runtime.Nothing$` (parts of the `Raise` DSL) — not
  yet fixed.
- sbt/Mill delivery-path validation blocked by a pre-existing `kotlin-stdlib` jar-identity probe mismatch
  (sha256 `2226de46...` vs `ccb14ff8...`), disclosed as a separate, new, unrelated finding.

No trace of the old single umbrella "Arrow package-facade overload-matching limitation" / `NicheAPI`/
`RedundantAPI` wording remains anywhere in the `HEAD` version of the file (grepped, zero hits).

**VERIFIED.**

## 7. Out-of-scope gaps genuinely untouched by Phase 82's production code

```
git diff --stat c0a5f056^..6052479c -- '*/src/main/*'
 .../kotlin/dev/kettle/model/scala3/Scala3Tree.kt   |  4 ++--
 .../kettle/emitter/classfile/RuntimeBackingSpec.kt | 27 ++++++++++++++++------
```
Only two production files touched across the ENTIRE phase commit range (`c0a5f056` RED through `6052479c`
closing). `Scala3Tree.kt`'s 4-line diff is a pure KDoc-comment wording change on `Scala3DefaultForward.mask`
(no code), confirmed by direct `git diff` read. `RuntimeBackingSpec.kt`'s 27-line diff is entirely inside
`buildDefaultForwarder` (the mask-walk fix) plus its own KDoc. Nothing related to
`VarargOverloadDisambiguation`, `Comparison.sort`, `kotlin.Result` box-bridging, or `Nothing`/`Void` erasure
appears anywhere in the full 15-file changed-file list for the phase (`git diff --stat` over the same
range lists no file from those areas — confirmed by inspecting the complete stat output, 15 files total,
all either docs/planning bookkeeping or the two files above or test files).

**VERIFIED — the three documented "out of scope, not fixed" gaps are genuinely untouched by this phase.**

## Minor Discrepancy Found (non-blocking)

`deferred-items.md` (created by 82-03) documents ONLY `SbtPluginArrowValidationTest`'s probe-mismatch
failure in its heading and body text — it never mentions `MillPluginArrowValidationTest` by name, even
though 82-03-SUMMARY.md, 82-GATE-EVIDENCE.md, and `docs/FEATURE_PARITY.md` (correctly) all describe the
identical failure occurring on BOTH sbt and Mill. This is an internal documentation inconsistency within the
phase's own artifacts (the single most detailed deferred-item write-up undersells its own scope), not a gap
in the actual fix or in the user-facing `docs/FEATURE_PARITY.md` disclosure (which does correctly say
"sbt/Mill"). Does not affect the PASS verdict — flagging for awareness only.

## Overall Verdict

**PASS.** All 7 independently-verified items match the claims in 82-GATE-EVIDENCE.md and the four plan
SUMMARY.md files:
1. Fresh test re-runs confirm identical pass counts and the exact `11`/`[]` evidence strings on both Scala
   legs.
2. The production fix in `RuntimeBackingSpec.Companion.buildDefaultForwarder` is real, present, and does
   what is claimed (mask-driven original-order walk, lines 1488–1501).
3. `REQUIREMENTS.md` correctly ticks `ARROWFACADE-01` Complete with the corrected, confirmed-root-cause
   description.
4. `ROADMAP.md`'s Phase 82 SC1 wording is corrected to name only the in-scope symptom.
5. No regression on the Gradle SC2 delivery path (`ArrowTransformAcceptanceTest`), re-confirmed fresh.
6. `docs/FEATURE_PARITY.md` at `HEAD` correctly carries the 3-way Arrow split plus the new sbt/Mill probe
   disclosure, with the old umbrella bullet fully gone.
7. The three carved-out, out-of-scope gaps (vararg bound erasure, `kotlin.Result`, `Nothing`/`Void`) are
   genuinely untouched by any of this phase's production-code commits.

Phase 82 genuinely achieved its stated, corrected goal: Arrow's `MemoizedDeepRecursiveFunction` (and, by the
same shared fix point, any other non-trailing default-drop with a `FunctionN`-shaped parameter) now resolves
its real runtime-backing overload correctly, with the fix measured to generalize beyond Arrow (the 82-01
`MIXED_FIXTURE_SOURCE` non-Arrow fixture) and with zero regressions on the Gradle delivery path.

---
*Verified: 2026-10-13*
*Verifier: Claude (independent re-verification subagent)*
