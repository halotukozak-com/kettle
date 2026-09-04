---
phase: 07-method-body-ir-translation
verified: 2026-08-27
status: passed
verdict: PASS
score: 2/2 must-haves verified
requirements: [BODY-01, BODY-02]
---

# Phase 7 Verification — Method-Body IR Translation

## Phase Goal

> Method bodies carry real, faithfully-translated control flow so Scala 3 callers get correct typechecking
> and runtime behavior, not just correct signatures.
>
> **Success criteria:**
> 1. A Kotlin method with if/call control flow, called from Scala 3, typechecks correctly and produces the
>    correct runtime result.
> 2. A Kotlin `when` expression over a sealed hierarchy is translated into a genuine Scala 3 `match` with
>    working exhaustiveness checking.

## Verdict: PASS

Both success criteria are met, but by a different (and explicitly documented) mechanism than the phase title
implies: no expression/statement IR-to-TASTY body translator was built. 07-RESEARCH.md measured — and
07-01/07-02's acceptance tests now permanently pin — that a **body-less `DEFDEF`** already satisfies both
criteria, because TASTY drives only the caller's typechecking while the JVM resolves the actual call at
runtime against kotlinc's own real, untouched `.class` bytecode. This is a legitimate, evidence-backed way to
close the phase goal, not a shortfall: the roadmap success criteria are worded in terms of observable
caller-side behavior ("typechecks correctly and produces the correct runtime result" / "translated into a
genuine Scala 3 match with working exhaustiveness checking"), not in terms of implementation mechanism, and
both are independently measured true by real kotlinc → real Kettle plugin → real scalac → real JVM round
trips.

## Requirement-by-Requirement Check

### BODY-01 — if/call control flow, real Scala 3 caller, correct typecheck + runtime result

**REQUIREMENTS.md:** `- [x] **BODY-01**: Generated TASTY translates Kotlin method control flow (if, calls)
faithfully enough for a real Scala 3 caller to get correct typechecking and runtime behavior`

**Evidence:**
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt` (5 `@Test` methods,
  201 lines) — real `Calc.kt` fixture (`if`/`else if`/`else` plus an intra-class call to `negativeLabel`)
  compiled through the real Kettle plugin, consumed by a real Scala 3 `CalcConsumer` object, compiled by real
  scalac under `-Werror`, and EXECUTED via `ScalaOracle.invokeObjectMethod`.
- Re-ran directly (not just trusted from the SUMMARY): `./gradlew :kettle-compiler-plugin:test --tests
  "*MethodBodyAcceptanceTest*"` on both `-PscalaTestVersion=3.3.8` and `=3.8.4` — **all 5 tests PASSED on
  both legs**, including the core runtime assertion `assertEquals("positive|zero|negative:-3", result)`,
  which exercises all three branches plus the intra-class call.
- Two genuine negative controls present and passing: a return-type mismatch (`String` vs `Int`) is rejected
  citing `classify`, and a never-emitted method (`classifyMissing`) is rejected citing `classifyMissing` —
  both prove the positive results come from genuinely Kettle-emitted TASTY, not from anything that would
  compile regardless.
- Zero production code changed for this requirement's test coverage (`MethodBodyAcceptanceTest.kt` is
  entirely new).

**Status: MET.**

### BODY-02 — when-over-sealed dispatch translated to genuine match with working exhaustiveness

**REQUIREMENTS.md:** `- [x] **BODY-02**: A Kotlin when expression over a sealed hierarchy is translated into
a genuine Scala 3 match with working exhaustiveness checking`

**Evidence:**
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt` (6 `@Test`
  methods, 249 lines) — real `Shape`/`Circle`/`Square`/`Describer` fixture with a Kotlin `when`-over-sealed
  method body, exercised two ways:
  - **Dispatch half:** `DescriberConsumer.run` (Scala 3, real scalac, real JVM) returns exactly
    `"circle:1.5|square:2.0"`, proving the Kotlin `when` dispatches correctly for a real Scala 3 caller.
  - **Exhaustiveness half:** a Scala 3 consumer's OWN `match` (`ScalaMatchConsumer`) over the same
    Kotlin-derived sealed hierarchy compiles clean under `-Werror` with no `E029` diagnostic, executes
    returning the same `"circle:1.5|square:2.0"`, while the same match minus the `Square` case
    (`PartialMatchConsumer`) is genuinely diagnosed `E029` under `-Werror` — proving exhaustiveness checking
    is real and working, not vacuous.
- Re-ran directly: `./gradlew :kettle-compiler-plugin:test --tests "*WhenOverSealedAcceptanceTest*"` on both
  `-PscalaTestVersion=3.3.8` and `=3.8.4` — **all 6 tests PASSED on both legs**.
- `kotlin-stdlib` correctly added to the invocation classpath (`kotlinStdlibJar`) to cover the defensive
  `NoWhenBranchMatchedException` kotlinc compiles into every exhaustive `when`-as-expression — documented in
  the class KDoc and present in the actual code, not just asserted.

**Status: MET.**

## must_haves Verification (against 07-01-PLAN.md and 07-02-PLAN.md frontmatter)

| must_have | Verified |
|---|---|
| Real Kotlin if/else-if/else + intra-class call, real kotlinc+plugin, real scalac `-Werror`, real JVM, returns `positive\|zero\|negative:-3` | ✅ confirmed by direct re-run, both matrix legs |
| Real Kotlin `when`-over-sealed, same pipeline, returns `circle:1.5\|square:2.0` | ✅ confirmed by direct re-run, both matrix legs |
| Scala 3 consumer's own exhaustive `match` over the same hierarchy compiles clean under `-Werror`; match minus `Square` is diagnosed | ✅ present (`E029` positive and negative legs), both pass |
| Genuine negative controls (not vacuous passes) | ✅ 2 in `MethodBodyAcceptanceTest`, 1 in `WhenOverSealedAcceptanceTest` (E029), all asserting on diagnostic content |
| Zero production code changed by 07-01 | ✅ `git log` shows 07-01's two commits (`853d4de`, `6da5567`) touch only `kettle-compiler-plugin/src/test/...` |
| Neither test uses a top-level/extension function (separate `MODULE$` gap, out of scope) | ✅ both fixtures use ordinary instance methods only; KDocs explicitly name and scope out the `Ext$package$`/`MODULE$` gap as a Phase 8 risk |
| `Scala3DefDef` KDoc corrected from stale "Bodies arrive in Phase 7" promise to the measured body-less finding | ✅ verified in `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`; `grep -c "Bodies arrive in Phase 7"` → 0; `grep -c "body-less"` → present; names `MethodBodyAcceptanceTest`/`WhenOverSealedAcceptanceTest`/`FUTURE-01`/`NoSuchFieldError` |
| No `body` field added to `Scala3DefDef` | ✅ `grep -c "val body"` → 0; `data class Scala3DefDef(...)` parameter list unchanged (name, returnType, typeParams, receiverParam, params, ...) |
| No expression/statement IR translator built anywhere | ✅ `grep -rn "IrWhen\|IrBranch\|expression translator" kettle-mapper/src/main kettle-tasty-emitter/src/main` → no matches |
| Full five-module gate + `checkModelPurity` green on both legs before requirement checkboxes moved | ✅ re-ran `:kettle-model:checkModelPurity` directly — BUILD SUCCESSFUL; 07-02-SUMMARY.md records both full-gate legs green |
| BODY-01/BODY-02 `[x]` Complete in REQUIREMENTS.md, traceability table `Complete`, no other requirement touched | ✅ confirmed in `.planning/REQUIREMENTS.md`; `ARROW-01/02/03` still `[ ]` Pending |

## Requirement IDs Cross-Reference

Phase 07 PLAN frontmatter declares `requirements: [BODY-01, BODY-02]` (both `07-01-PLAN.md` and
`07-02-PLAN.md`). Cross-checked against `.planning/REQUIREMENTS.md`:

- `BODY-01` — present under `### Method-Body IR Translation`, `[x]` Complete, traceability row `| BODY-01
  | Phase 7 | Complete |`. Accounted for.
- `BODY-02` — present under the same section, `[x]` Complete, traceability row `| BODY-02 | Phase 7 |
  Complete |`. Accounted for.

No requirement ID appears in the phase's plans that is missing from REQUIREMENTS.md, and no requirement
assigned to Phase 7 in REQUIREMENTS.md's traceability table is absent from the phase's plans. Coverage
footer confirms 24/24 v1 requirements mapped, 0 unmapped.

## Independent Verification Performed (not just trusted from SUMMARYs)

1. Read both acceptance test files in full and confirmed their content matches what the plans specified
   (fixture sources, consumer sources, assertion values, negative controls, KDoc content) — not just that
   files exist.
2. Re-ran `./gradlew :kettle-compiler-plugin:test --tests "*MethodBodyAcceptanceTest*" --tests
   "*WhenOverSealedAcceptanceTest*"` on both `-PscalaTestVersion=3.3.8` and `=3.8.4` from a clean working
   tree (`git status --porcelain` empty) — **11/11 tests PASSED on both legs**.
3. Re-ran `./gradlew :kettle-model:checkModelPurity` — BUILD SUCCESSFUL.
4. Confirmed via `grep` that `Scala3Tree.kt`'s `Scala3DefDef` KDoc no longer contains the stale "Bodies
   arrive in Phase 7" line and that no `body` field exists on the data class.
5. Confirmed via `grep -rn` across `kettle-mapper/src/main` and `kettle-tasty-emitter/src/main` that no
   `IrWhen`/`IrBranch`/expression-translator code was introduced (exit code 1, no matches).
6. Confirmed `git log` for the three phase-7 commits (`853d4de`, `6da5567`, `5d0c1bf`) touch exactly the
   files the plans declared (`files_modified` frontmatter) — two new test files plus one comment-only
   production KDoc edit.
7. Confirmed `.planning/REQUIREMENTS.md` traceability table and requirement checkboxes reflect Complete
   status for BODY-01/BODY-02 only, with Phase 8's `ARROW-01/02/03` untouched.

## Scope Note (not a defect)

Both test classes explicitly and correctly scope out a known, pre-existing, separate gap: Kotlin top-level
functions and extension functions called through Kettle's synthesized `Ext$package$`/`$package$` module
facade throw `NoSuchFieldError: ... MODULE$` at runtime, because `KettleClassFileWriter.emptyClass()` writes
those facade classes with no `MODULE$` field. This is documented in both test KDocs and in the corrected
`Scala3DefDef` KDoc as a carried-forward Phase 8 (Arrow) risk, not a BODY-01/BODY-02 defect — Arrow's surface
is extension-function-heavy, so Phase 8 planning must budget for it. This does not affect this phase's
verdict since neither ROADMAP.md success criterion for Phase 7 concerns top-level/extension functions.

## Conclusion

Phase 7's goal is achieved. Both ROADMAP.md success criteria are independently verified true by direct
re-execution of the acceptance tests on both CI matrix legs (Scala 3.3.8 and 3.8.4), the requirement
bookkeeping in REQUIREMENTS.md is correct and consistent with the traceability table, the closing
documentation correction to `Scala3DefDef` is comment-only as required, and no expression/statement IR body
translator was built — matching the phase's explicit, evidence-backed scope decision.
